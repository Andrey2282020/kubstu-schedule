package ru.fattum.schedule.data

import android.content.Context
import java.time.LocalDateTime
import ru.fattum.schedule.core.Schedule

/**
 * Загружает расписание. Старый шаблон сначала фиксирует всё начавшееся,
 * и только потом заменяется новым, поэтому прошлые пары не меняются.
 */
suspend fun syncSchedule(context: Context): Result<Schedule> {
    val repository = ScheduleRepository(context)
    val old = repository.cached()
    val attendance = AttendanceRepository(AppDatabase.get(context).dao())
    return repository.refresh().onSuccess { old?.let { attendance.freeze(it, LocalDateTime.now()) } }
}
