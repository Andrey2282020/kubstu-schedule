package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.fattum.schedule.core.*

class SemestersTest {
    private val now = LocalDateTime.of(2027, 3, 1, 12, 0)

    private fun lesson(date: LocalDate, subject: String = "Физика", status: Attendance = Attendance.PRESENT) =
        StoredLesson(date, 1, "08:00", "09:30", subject, "лекция", "А", "1", status, "")

    @Test fun semesterByDate() {
        assertEquals(SemesterId(2026, 1), semesterOf(LocalDate.of(2026, 9, 15)))
        assertEquals(SemesterId(2026, 1), semesterOf(LocalDate.of(2027, 1, 3))) // январь ещё осенний семестр
        assertEquals(SemesterId(2026, 2), semesterOf(LocalDate.of(2027, 2, 10)))
        assertEquals(SemesterId(2026, 2), semesterOf(LocalDate.of(2027, 6, 14)))
        assertEquals(SemesterId(2027, 1), semesterOf(LocalDate.of(2027, 9, 1)))
    }

    @Test fun labelsAndKeys() {
        assertEquals("Осень 2026", SemesterId(2026, 1).label())
        assertEquals("Весна 2027", SemesterId(2026, 2).label())
        assertEquals(SemesterId(2026, 2), semesterFromKey(SemesterId(2026, 2).key))
        assertNull(semesterFromKey("мусор"))
        assertNull(semesterFromKey(null))
    }

    @Test fun statsDoNotMixSemesters() {
        val all = listOf(
            lesson(LocalDate.of(2026, 10, 5)), lesson(LocalDate.of(2026, 10, 12), status = Attendance.ABSENT),
            lesson(LocalDate.of(2027, 2, 15)),
        )
        val result = statsBySemester(all, now)
        assertEquals(listOf(SemesterId(2026, 2), SemesterId(2026, 1)), result.map { it.first }) // весна первой
        assertEquals(100, result[0].second.single().counts.percent)
        assertEquals(50, result[1].second.single().counts.percent)
    }

    @Test fun defaultIsCalendarSemesterOtherwiseNewest() {
        val available = listOf(SemesterId(2026, 2), SemesterId(2026, 1))
        assertEquals(SemesterId(2026, 1), defaultSemester(available, LocalDate.of(2026, 12, 7)))
        assertEquals(SemesterId(2026, 2), defaultSemester(available, LocalDate.of(2027, 8, 1).minusDays(60)))
        assertEquals(SemesterId(2026, 2), defaultSemester(available, LocalDate.of(2027, 9, 1))) // осени 2027 ещё нет
        assertNull(defaultSemester(emptyList(), LocalDate.of(2027, 9, 1)))
    }
}
