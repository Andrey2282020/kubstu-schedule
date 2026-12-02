package ru.fattum.schedule.data

import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.Lesson
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.freezePlan

private const val FROZEN_THROUGH = "frozen_through"

class AttendanceRepository(private val dao: AppDao) {

    fun observeDay(date: LocalDate): Flow<List<StoredLesson>> =
        dao.observeDay(date.toString()).map { rows -> rows.map { it.toStored() } }

    fun observeSubjectNotes(): Flow<Map<String, String>> =
        dao.observeSubjectNotes().map { rows -> rows.associate { it.subject to it.note } }

    /** Сохраняет начавшиеся пары по [schedule]. Вызывать до замены шаблона новым. */
    suspend fun freeze(schedule: Schedule, now: LocalDateTime) {
        val through = dao.getMeta(FROZEN_THROUGH)?.let { LocalDate.parse(it) }
        val plan = schedule.freezePlan(through, now)
        if (plan.lessons.isNotEmpty()) {
            dao.insertLessons(plan.lessons.map { (date, lesson) -> lesson.toEntity(date) })
        }
        plan.frozenThrough?.let { dao.putMeta(MetaEntity(FROZEN_THROUGH, it.toString())) }
    }

    suspend fun setStatus(item: DayItem, status: Attendance) {
        ensureRow(item)
        dao.setStatus(item.date.toString(), item.number, item.teacher, status.name)
    }

    suspend fun setNote(item: DayItem, note: String) {
        ensureRow(item)
        dao.setNote(item.date.toString(), item.number, item.teacher, note)
    }

    suspend fun setSubjectNote(subject: String, note: String) {
        if (note.isBlank()) dao.deleteSubjectNote(subject) else dao.putSubjectNote(SubjectNoteEntity(subject, note))
    }

    // Пара ещё из шаблона: сохраняем её, чтобы отметка или заметка не потерялась
    private suspend fun ensureRow(item: DayItem) {
        dao.insertLessons(listOf(item.toEntity()))
    }
}

private fun Lesson.toEntity(date: LocalDate) =
    LessonEntity(date = date.toString(), number = number, timeStart = timeStart, timeEnd = timeEnd,
        subject = subject, type = type, teacher = teacher, room = room)

private fun DayItem.toEntity() =
    LessonEntity(date = date.toString(), number = number, timeStart = timeStart, timeEnd = timeEnd,
        subject = subject, type = type, teacher = teacher, room = room)

private fun LessonEntity.toStored() =
    StoredLesson(LocalDate.parse(date), number, timeStart, timeEnd, subject, type, teacher, room,
        runCatching { Attendance.valueOf(status) }.getOrDefault(Attendance.NONE), note)
