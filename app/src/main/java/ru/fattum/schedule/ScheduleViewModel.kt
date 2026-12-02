package ru.fattum.schedule

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.data.ScheduleRepository

data class UiState(
    val schedule: Schedule? = null,
    val date: LocalDate = LocalDate.now(),
    val refreshing: Boolean = false,
    val error: String? = null,
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(application)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            repository.cached()?.let { cached -> _state.update { it.copy(schedule = cached) } }
            refresh()
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            repository.refresh()
                .onSuccess { fresh -> _state.update { it.copy(schedule = fresh, refreshing = false, error = null) } }
                .onFailure { e ->
                    _state.update { it.copy(refreshing = false, error = e.message ?: "Не удалось обновить") }
                }
        }
    }

    fun shiftDay(days: Long) = _state.update { it.copy(date = it.date.plusDays(days)) }

    fun goToday() = _state.update { it.copy(date = LocalDate.now()) }
}
