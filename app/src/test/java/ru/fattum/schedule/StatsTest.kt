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
        val c = stats[1].counts
        assertEquals(2, c.present); assertEquals(1, c.absent); assertEquals(1, c.excused)
        assertEquals(1, c.unmarked); assertEquals(1, c.cancelled)
        assertEquals(4, c.counted)
        assertEquals(50, c.percent) // 2 из 4, «пары не было» и неотмеченные не учитываются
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
        assertEquals(1, stats[0].counts.present)
        assertEquals(0, stats[0].counts.unmarked)
    }

    @Test fun noMarksMeansNoPercent() {
        assertNull(subjectStats(listOf(row(1, "Физика", Attendance.NONE)), now)[0].counts.percent)
    }

    @Test fun splitsSubjectByTeacherAndType() {
        val lecture = row(1, "Физика", Attendance.PRESENT, teacher = "Иванов")
        val lab = lecture.copy(date = LocalDate.of(2026, 12, 2), type = "лабораторная", status = Attendance.ABSENT)
        val other = row(3, "Физика", Attendance.NONE, teacher = "Петров")
        val stat = subjectStats(listOf(lecture, lab, other), now).single()
        assertEquals(3, stat.variants.size)
        assertEquals(listOf("лабораторная", "лекция"), stat.variants.take(2).map { it.type }) // с отметками первыми
        assertEquals("Петров", stat.variants.last().teacher) // без отметок в конце
        assertEquals(50, stat.counts.percent)
    }

    @Test fun pairWithTwoTeachersCountsOncePerSubject() {
        val a = row(1, "Физика", Attendance.PRESENT, teacher = "А")
        val b = a.copy(teacher = "Б")
        val stat = subjectStats(listOf(a, b), now).single()
        assertEquals(1, stat.counts.counted)             // по предмету одна пара
        assertEquals(1, stat.variants[0].counts.counted) // у каждого преподавателя своя
        assertEquals(2, stat.variants.size)
    }

    @Test fun markedRowWinsInsideSharedPair() {
        val a = row(1, "Физика", Attendance.PRESENT, teacher = "А")
        val stat = subjectStats(listOf(a, a.copy(teacher = "Б", status = Attendance.NONE)), now).single()
        assertEquals(1, stat.counts.present)
        assertEquals(0, stat.counts.unmarked)
    }

    @Test fun subjectLessonsAreNewestFirstAndStartedOnly() {
        val all = listOf(
            row(1, "Физика", Attendance.PRESENT), row(3, "Физика", Attendance.ABSENT),
            row(2, "Физика", Attendance.NONE, teacher = "Б"), row(20, "Физика", Attendance.NONE),
            row(2, "Алгебра", Attendance.PRESENT),
            row(4, "Физика", Attendance.PRESENT).copy(type = "практика"),
        )
        val lessons = ru.fattum.schedule.core.subjectLessons(all, "Физика", "А", "лекция", now)
        assertEquals(listOf(3, 1), lessons.map { it.date.dayOfMonth })
    }
}
