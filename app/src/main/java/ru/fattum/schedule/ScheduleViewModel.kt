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
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.Reminder
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.SubjectStats
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.subjectStats
import ru.fattum.schedule.data.AppDatabase
import ru.fattum.schedule.data.AttendanceRepository
import ru.fattum.schedule.data.BackupRepository
import ru.fattum.schedule.data.ExamRepository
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
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(application)
    private val attendance = AttendanceRepository(AppDatabase.get(application).dao())
    private val reminders = ReminderRepository(AppDatabase.get(application).dao(), ReminderScheduler(application))
    private val examRepository = ExamRepository(application)
    private val backup = BackupRepository(AppDatabase.get(application).dao(), ReminderScheduler(application))
    private val prefs = application.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UiState(defaultOffset = prefs.getInt("default_offset", 60)))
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
        dayItems(schedule, stored, date, LocalDateTime.now()).map { item ->
            DayEntry(
                item,
                saved.filter { it.number == item.number && it.teacher == item.teacher }
                    .sortedBy { it.triggerAt }
                    .map { Reminder(it.id, it.text, it.minutesBefore, it.triggerAt) },
            )
        }
    }

    val stats: StateFlow<List<SubjectStats>> = combine(attendance.observeAll(), tick) { all, _ ->
        subjectStats(all, LocalDateTime.now())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            repository.cached()?.let { cached ->
                attendance.freeze(cached, LocalDateTime.now())
                _state.update { it.copy(schedule = cached) }
            }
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
                }
                .onFailure { e ->
                    _state.update { it.copy(refreshing = false, error = e.message ?: "Не удалось обновить") }
                }
        }
    }

    fun setDefaultOffset(minutes: Int) {
        prefs.edit().putInt("default_offset", minutes).apply()
        _state.update { it.copy(defaultOffset = minutes) }
    }

    fun setDate(date: LocalDate) = _state.update { if (it.date == date) it else it.copy(date = date) }

    fun shiftDay(days: Long) = _state.update { it.copy(date = it.date.plusDays(days)) }

    fun goToday() = setDate(LocalDate.now())

    fun setStatus(item: DayItem, status: Attendance) {
        // Повторное нажатие на выбранное снимает отметку
        val new = if (item.status == status) Attendance.NONE else status
        viewModelScope.launch {
            attendance.setStatus(item, new)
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
