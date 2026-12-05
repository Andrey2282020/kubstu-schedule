package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.subjectStats

class StatsTest {
    private fun row(day: Int, subject: String, status: Attendance, start: String = "08:00", teacher: String = "А") =
        StoredLesson(LocalDate.of(2026, 12, day), 1, start, "09:30", subject, "лекция", teacher, "1", status, "")

    private val now = LocalDateTime.of(2026, 12, 10, 12, 0)

    @Test fun countsPerSubjectSortedByName() {
        val stats = subjectStats(
            listOf(
                row(1, "Физика", Attendance.PRESENT), row(2, "Физика", Attendance.PRESENT),
                row(3, "Физика", Attendance.ABSENT), row(4, "Физика", Attendance.EXCUSED),
                row(5, "Физика", Attendance.NONE), row(6, "Физика", Attendance.CANCELLED),
                row(1, "Алгебра", Attendance.PRESENT),
            ),
            now,
        )
        assertEquals(listOf("Алгебра", "Физика"), stats.map { it.subject })
        val physics = stats[1]
        assertEquals(2, physics.present); assertEquals(1, physics.absent); assertEquals(1, physics.excused)
        assertEquals(1, physics.unmarked); assertEquals(1, physics.cancelled)
        assertEquals(4, physics.counted)
        assertEquals(50, physics.percent) // 2 из 4, «пары не было» и неотмеченные не учитываются
    }

    @Test fun notStartedLessonsAreIgnored() {
        val stats = subjectStats(
            listOf(
                row(10, "Физика", Attendance.PRESENT, "08:00"), // уже началась
                row(10, "Физика", Attendance.PRESENT, "13:00"), // сегодня, но позже
                row(20, "Физика", Attendance.NONE),             // в будущем
            ),
            now,
        )
        assertEquals(1, stats.size)
        assertEquals(1, stats[0].present)
        assertEquals(0, stats[0].unmarked)
    }

    @Test fun noMarksMeansNoPercent() {
        val stats = subjectStats(listOf(row(1, "Физика", Attendance.NONE)), now)
        assertNull(stats[0].percent)
    }

    @Test fun separatesTeachersOfSameSubject() {
        val stats = subjectStats(
            listOf(
                row(1, "Физика", Attendance.PRESENT, teacher = "Иванов"),
                row(2, "Физика", Attendance.PRESENT, teacher = "Иванов"),
                row(1, "Физика", Attendance.NONE, teacher = "Петров"),
            ),
            now,
        )
        assertEquals(2, stats.size)
        assertEquals("Иванов", stats[0].teacher) // с отметками идёт первым
        assertEquals(100, stats[0].percent)
        assertEquals("Петров", stats[1].teacher)
        assertNull(stats[1].percent)
    }

    @Test fun collectsTypesPerTeacher() {
        val lecture = row(1, "Физика", Attendance.PRESENT, teacher = "Иванов")
        val practice = lecture.copy(date = LocalDate.of(2026, 12, 2), type = "практика")
        val stats = subjectStats(listOf(lecture, practice), now)
        assertEquals(listOf("лекция", "практика"), stats.single().types)
    }

    @Test fun subjectLessonsAreNewestFirstAndStartedOnly() {
        val all = listOf(
            row(1, "Физика", Attendance.PRESENT), row(3, "Физика", Attendance.ABSENT),
            row(2, "Физика", Attendance.NONE, teacher = "Б"), row(20, "Физика", Attendance.NONE),
            row(2, "Алгебра", Attendance.PRESENT),
        )
        val lessons = ru.fattum.schedule.core.subjectLessons(all, "Физика", "А", now)
        assertEquals(listOf(3, 1), lessons.map { it.date.dayOfMonth })
    }
}
