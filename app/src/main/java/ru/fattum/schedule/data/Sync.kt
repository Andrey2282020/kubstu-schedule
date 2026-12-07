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
    // Сначала фиксируем прошедшее по старому шаблону, потом заменяем его: сбой посередине ничего не портит
    old?.let { attendance.freeze(it, LocalDateTime.now()) }
    return repository.refresh()
}
