package ru.fattum.schedule

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.data.AppDatabase
import ru.fattum.schedule.data.AttendanceRepository
import ru.fattum.schedule.data.ScheduleRepository

data class UiState(
    val schedule: Schedule? = null,
    val date: LocalDate = LocalDate.now(),
    val refreshing: Boolean = false,
    val error: String? = null,
)

data class DayData(
    val items: List<DayItem> = emptyList(),
    val subjectNotes: Map<String, String> = emptyMap(),
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(application)
    private val attendance = AttendanceRepository(AppDatabase.get(application).dao())
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    // Раз в минуту пересчитываем, какие пары уже начались
    private val tick = flow { while (true) { emit(Unit); delay(60_000) } }

    @OptIn(ExperimentalCoroutinesApi::class)
    val day: StateFlow<DayData> = combine(
        _state.map { it.schedule }.distinctUntilChanged(),
        _state.map { it.date }.distinctUntilChanged(),
    ) { schedule, date -> schedule to date }
        .flatMapLatest { (schedule, date) ->
            combine(attendance.observeDay(date), attendance.observeSubjectNotes(), tick) { stored, notes, _ ->
                DayData(dayItems(schedule, stored, date, LocalDateTime.now()), notes)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DayData())

    init {
        viewModelScope.launch {
            repository.cached()?.let { cached ->
                attendance.freeze(cached, LocalDateTime.now())
                _state.update { it.copy(schedule = cached) }
            }
            refresh()
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            repository.refresh()
                .onSuccess { fresh ->
                    // Старый шаблон фиксирует всё начавшееся, и только потом заменяется новым
                    _state.value.schedule?.let { attendance.freeze(it, LocalDateTime.now()) }
                    _state.update { it.copy(schedule = fresh, refreshing = false, error = null) }
                }
                .onFailure { e ->
                    _state.update { it.copy(refreshing = false, error = e.message ?: "Не удалось обновить") }
                }
        }
    }

    fun shiftDay(days: Long) = _state.update { it.copy(date = it.date.plusDays(days)) }

    fun goToday() = _state.update { it.copy(date = LocalDate.now()) }

    fun setStatus(item: DayItem, status: Attendance) {
        // Повторное нажатие на выбранное снимает отметку
        val new = if (item.status == status) Attendance.NONE else status
        viewModelScope.launch { attendance.setStatus(item, new) }
    }

    fun setNote(item: DayItem, note: String) = viewModelScope.launch { attendance.setNote(item, note) }

    fun setSubjectNote(subject: String, note: String) =
        viewModelScope.launch { attendance.setSubjectNote(subject, note) }
}
