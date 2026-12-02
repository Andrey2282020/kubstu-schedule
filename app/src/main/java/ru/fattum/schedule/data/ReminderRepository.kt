package ru.fattum.schedule.data

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.triggerAtMillis

class ReminderRepository(private val dao: AppDao, private val scheduler: ReminderScheduler) {

    fun observeDay(date: LocalDate): Flow<List<ReminderEntity>> = dao.observeReminders(date.toString())

    /** false, если время напоминания уже прошло. */
    suspend fun add(item: DayItem, text: String, minutesBefore: Int): Boolean {
        val triggerAt = triggerAtMillis(item.date, item.timeStart, minutesBefore)
        if (triggerAt <= System.currentTimeMillis()) return false
        val entity = ReminderEntity(
            date = item.date.toString(), number = item.number, teacher = item.teacher, subject = item.subject,
            timeStart = item.timeStart, text = text, minutesBefore = minutesBefore, triggerAt = triggerAt,
        )
        val id = dao.insertReminder(entity)
        scheduler.schedule(entity.copy(id = id))
        return true
    }

    suspend fun delete(id: Long) {
        scheduler.cancel(id)
        dao.deleteReminder(id)
    }
}
