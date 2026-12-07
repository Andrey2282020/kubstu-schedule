package ru.fattum.schedule.data

import java.time.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.isValidBackupLesson
import ru.fattum.schedule.core.mergeMarks

private const val FORMAT = "kubstu-schedule-backup"
private const val VERSION = 2

@Serializable
data class BackupLesson(
    val date: String, val number: Int, val timeStart: String, val timeEnd: String,
    val subject: String, val type: String, val teacher: String, val room: String,
    val status: String, val note: String,
)

@Serializable
data class BackupReminder(
    val date: String, val number: Int, val teacher: String, val subject: String,
    val timeStart: String, val text: String, val minutesBefore: Int, val triggerAt: Long,
)

@Serializable
data class BackupFile(
    val format: String, val version: Int, val exportedAt: String,
    val lessons: List<BackupLesson>, val reminders: List<BackupReminder>,
    /** Группа, для которой сделана копия. В файлах версии 1 её нет. */
    val group: String = "",
)

/** Что сделал импорт, для сообщения пользователю. */
data class ImportSummary(val lessonsAdded: Int, val lessonsUpdated: Int, val remindersAdded: Int, val skipped: Int) {
    val message: String
        get() = "Загружено: новых пар $lessonsAdded, дополнено $lessonsUpdated, напоминаний $remindersAdded" +
            if (skipped > 0) ", пропущено $skipped" else ""
}

/** Резервная копия отметок, заметок и будущих напоминаний в JSON-файле. */
class BackupRepository(private val dao: AppDao, private val scheduler: ReminderScheduler, private val group: String) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun export(): String {
        val lessons = dao.allLessons().map {
            BackupLesson(it.date, it.number, it.timeStart, it.timeEnd, it.subject, it.type, it.teacher, it.room, it.status, it.note)
        }
        val reminders = dao.futureReminders(System.currentTimeMillis()).map {
            BackupReminder(it.date, it.number, it.teacher, it.subject, it.timeStart, it.text, it.minutesBefore, it.triggerAt)
        }
        return json.encodeToString(BackupFile.serializer(), BackupFile(FORMAT, VERSION, LocalDateTime.now().toString(), lessons, reminders, group))
    }

    /** Бросает исключение, если файл не от этого приложения или повреждён. */
    suspend fun import(text: String): ImportSummary {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        require(file.format == FORMAT) { "Это не файл копии расписания" }
        require(file.version <= VERSION) { "Файл создан более новой версией приложения" }
        require(file.group.isEmpty() || file.group == group) {
            "Копия сделана для группы ${file.group}, а выбрана $group. Загрузка отменена."
        }

        val local = dao.allLessons().associateBy { Triple(it.date, it.number, it.teacher) }
        var added = 0
        var updated = 0
        var skipped = 0
        for (row in file.lessons) {
            val status = Attendance.entries.firstOrNull { it.name == row.status }
            val valid = status != null && isValidBackupLesson(row.date, row.number, row.timeStart, row.timeEnd)
            if (!valid) { skipped++; continue }
            val existing = local[Triple(row.date, row.number, row.teacher)]
            if (existing == null) {
                dao.insertLessons(listOf(LessonEntity(
                    date = row.date, number = row.number, timeStart = row.timeStart, timeEnd = row.timeEnd,
                    subject = row.subject, type = row.type, teacher = row.teacher, room = row.room,
                    status = row.status, note = row.note,
                )))
                added++
            } else {
                val localStatus = runCatching { Attendance.valueOf(existing.status) }.getOrDefault(Attendance.NONE)
                val (mergedStatus, mergedNote) = mergeMarks(localStatus, existing.note, status!!, row.note)
                if (mergedStatus != localStatus || mergedNote != existing.note) {
                    dao.setStatus(row.date, row.number, row.teacher, mergedStatus.name)
                    dao.setNote(row.date, row.number, row.teacher, mergedNote)
                    updated++
                }
            }
        }

        val now = System.currentTimeMillis()
        val knownReminders = dao.allReminders().map { listOf(it.date, it.number, it.teacher, it.text, it.minutesBefore) }.toSet()
        var remindersAdded = 0
        for (row in file.reminders) {
            if (row.triggerAt <= now) continue
            if (listOf(row.date, row.number, row.teacher, row.text, row.minutesBefore) in knownReminders) continue
            val entity = ReminderEntity(
                date = row.date, number = row.number, teacher = row.teacher, subject = row.subject,
                timeStart = row.timeStart, text = row.text, minutesBefore = row.minutesBefore, triggerAt = row.triggerAt,
            )
            scheduler.schedule(entity.copy(id = dao.insertReminder(entity)))
            remindersAdded++
        }
        return ImportSummary(added, updated, remindersAdded, skipped)
    }
}
