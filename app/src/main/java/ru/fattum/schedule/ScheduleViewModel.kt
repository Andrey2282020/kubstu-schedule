package ru.fattum.schedule

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayEntry
import ru.fattum.schedule.core.mergeEntries
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.Reminder
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.SemesterId
import ru.fattum.schedule.core.SubjectStats
import ru.fattum.schedule.core.statsBySemester
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.subjectStats
import ru.fattum.schedule.data.AppDatabase
import ru.fattum.schedule.data.AttendanceRepository
import ru.fattum.schedule.data.PREF_PROMPTS
import ru.fattum.schedule.data.cancelAttendancePrompt
import ru.fattum.schedule.data.scheduleNextAttendancePrompt
import ru.fattum.schedule.core.dayMarkTargets
import ru.fattum.schedule.core.promptNotificationId
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.first
import ru.fattum.schedule.data.BackupRepository
import ru.fattum.schedule.data.currentGroup
import ru.fattum.schedule.data.savedGroup
import ru.fattum.schedule.data.ExamRepository
import ru.fattum.schedule.data.friendlyError
import ru.fattum.schedule.data.groupExists
import ru.fattum.schedule.data.saveGroup
import ru.fattum.schedule.data.ReminderRepository
import ru.fattum.schedule.data.syncSchedule
import ru.fattum.schedule.data.ReminderScheduler
import ru.fattum.schedule.widget.refreshWidgets
import ru.fattum.schedule.data.ScheduleRepository

data class UiState(
    val schedule: Schedule? = null,
    val date: LocalDate = LocalDate.now(),
    val refreshing: Boolean = false,
    val error: String? = null,
    val defaultOffset: Int = 60,
    val exams: ExamList? = null,
    val promptsEnabled: Boolean = true,
    /** null до первого выбора группы. */
    val group: String? = null,
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(application)
    private val attendance = AttendanceRepository(AppDatabase.get(application).dao())
    private val reminders = ReminderRepository(AppDatabase.get(application).dao(), ReminderScheduler(application))
    private val examRepository = ExamRepository(application)
    private val backup = BackupRepository(AppDatabase.get(application).dao(), ReminderScheduler(application), currentGroup(application))
    private val prefs = application.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UiState(
        defaultOffset = prefs.getInt("default_offset", 60),
        promptsEnabled = prefs.getBoolean(PREF_PROMPTS, true),
        group = savedGroup(application),
    ))
    val state: StateFlow<UiState> = _state

    // Раз в минуту пересчитываем, какие пары уже начались
    private val tick = flow { while (true) { emit(Unit); delay(60_000) } }

    /** Пары на конкретную дату вместе с напоминаниями (для страниц пролистывания). */
    fun dayFlow(date: LocalDate): Flow<List<DayEntry>> = combine(
        _state.map { it.schedule }.distinctUntilChanged(),
        attendance.observeDay(date),
        reminders.observeDay(date),
        tick,
    ) { schedule, stored, saved, _ ->
        mergeEntries(dayItems(schedule, stored, date, LocalDateTime.now()).map { item ->
            DayEntry(
                item,
                saved.filter { it.number == item.number && it.teacher == item.teacher }
                    .sortedBy { it.triggerAt }
                    .map { Reminder(it.id, it.text, it.minutesBefore, it.triggerAt) },
            )
        })
    }

    /** Все сохранённые пары: для списка по предмету на экране статистики. */
    val lessons: StateFlow<List<StoredLesson>> =
        attendance.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Статистика по семестрам: новые первыми. */
    val semesterStats: StateFlow<List<Pair<SemesterId, List<SubjectStats>>>> = combine(attendance.observeAll(), tick) { all, _ ->
        statsBySemester(all, LocalDateTime.now())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            repository.cached()?.let { cached ->
                attendance.freeze(cached, LocalDateTime.now())
                _state.update { it.copy(schedule = cached) }
            }
            scheduleNextAttendancePrompt(getApplication())
            examRepository.cached()?.let { cached -> _state.update { it.copy(exams = cached) } }
            refresh()
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        // Экзамены грузятся отдельно: их сбой не мешает расписанию
        viewModelScope.launch {
            examRepository.refresh().onSuccess { fresh -> _state.update { it.copy(exams = fresh) } }
        }
        viewModelScope.launch {
            syncSchedule(getApplication())
                .onSuccess { fresh ->
                    _state.update { it.copy(schedule = fresh, refreshing = false, error = null) }
                    refreshWidgets(getApplication())
                    scheduleNextAttendancePrompt(getApplication())
                }
                .onFailure { e ->
                    _state.update { it.copy(refreshing = false, error = friendlyError(e)) }
                }
        }
    }

    fun setDefaultOffset(minutes: Int) {
        prefs.edit().putInt("default_offset", minutes).apply()
        _state.update { it.copy(defaultOffset = minutes) }
    }

    /** Проверяет, что у группы есть расписание, и сохраняет её. [onResult] получает текст ошибки или null при успехе. */
    fun changeGroup(input: String, onResult: (String?) -> Unit) {
        val group = input.trim().uppercase()
        if (group.isEmpty()) { onResult("Введите название группы"); return }
        viewModelScope.launch {
            groupExists(group).fold(
                onSuccess = { exists ->
                    if (exists) { saveGroup(getApplication(), group); onResult(null) }
                    else onResult("Для группы «$group» расписание не найдено. Проверьте название, например 25-КБ-ИБ4.")
                },
                onFailure = { onResult("Не удалось проверить группу: ${friendlyError(it)}") },
            )
        }
    }

    suspend fun loadGroups(): List<String> = ru.fattum.schedule.data.loadGroups(getApplication())

    fun setPromptsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_PROMPTS, enabled).apply()
        _state.update { it.copy(promptsEnabled = enabled) }
        viewModelScope.launch {
            if (enabled) scheduleNextAttendancePrompt(getApplication()) else cancelAttendancePrompt(getApplication())
        }
    }

    /** «Все были»: отмечает начавшиеся пары дня без отметки; в подгруппах только свою, если она ясна по истории. */
    fun markDayPresent(date: LocalDate, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val items = dayItems(_state.value.schedule, attendance.observeDay(date).first(), date, LocalDateTime.now())
            val plan = dayMarkTargets(items, attendance.observeAll().first())
            plan.targets.forEach { attendance.setStatus(it, Attendance.PRESENT) }
            if (plan.targets.isNotEmpty()) refreshWidgets(getApplication())
            onDone(
                when {
                    plan.targets.isEmpty() && plan.skipped == 0 -> "Нет начавшихся пар без отметки"
                    else -> "Отмечено «Был»: ${plan.targets.size}" +
                        if (plan.skipped > 0) ", пропущено ${plan.skipped} (не ясно, какая подгруппа)" else ""
                },
            )
        }
    }

    fun setDate(date: LocalDate) = _state.update { if (it.date == date) it else it.copy(date = date) }

    fun shiftDay(days: Long) = _state.update { it.copy(date = it.date.plusDays(days)) }

    fun goToday() = setDate(LocalDate.now())

    fun setStatus(item: DayItem, status: Attendance) {
        // Повторное нажатие на выбранное снимает отметку
        val new = if (item.status == status) Attendance.NONE else status
        viewModelScope.launch {
            attendance.setStatus(item, new)
            // Отметили сами: вопрос в уведомлении больше не нужен
            NotificationManagerCompat.from(getApplication<Application>()).cancel(promptNotificationId(item.date, item.number))
            refreshWidgets(getApplication())
        }
    }

    fun setNote(item: DayItem, note: String) = viewModelScope.launch { attendance.setNote(item, note) }

    fun addReminder(item: DayItem, text: String, minutesBefore: Int) {
        viewModelScope.launch { reminders.add(item, text, minutesBefore) }
    }

    fun deleteReminder(id: Long) = viewModelScope.launch { reminders.delete(id) }

    /** Записывает резервную копию в выбранный файл; [onDone] получает текст для пользователя. */
    fun exportBackup(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val message = runCatching {
                val text = backup.export()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!
                        .bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                }
            }.fold({ "Копия сохранена" }, { "Не удалось сохранить: ${it.message}" })
            onDone(message)
        }
    }

    fun importBackup(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val message = runCatching {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                backup.import(text).also { refreshWidgets(getApplication()) }.message
            }.getOrElse { "Не удалось загрузить: ${it.message}" }
            onDone(message)
        }
    }
}
