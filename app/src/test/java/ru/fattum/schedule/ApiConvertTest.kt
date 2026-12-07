package ru.fattum.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.fattum.schedule.core.*

class ApiConvertTest {
    private val autumn = SemesterId(2026, 1)

    private fun row(
        day: Int, pair: Int, parity: Int = 1, kind: String = "Лекции", disc: String = "Физика",
        teacher: String? = "А", from: Int = 1, to: Int = 18, start: String = "2026-08-31", end: String = "2027-01-03",
    ) = ApiLesson(
        gr = "Г", graph = ApiRange(start, end), nedtype = ApiNed(parity), dayofweek = ApiDay(day), pair = pair,
        kindofnagr = ApiKind(kind), disc = ApiDisc(disc), weekFrom = from, weekTo = to,
        classroom = "А-1", teacher = teacher,
    )

    @Test fun emptyResponseMeansNoSchedule() {
        assertNull(apiToSchedule("Г", autumn, emptyList(), "2026-12-01T10:00:00+03:00"))
    }

    @Test fun buildsWeeksTimesAndTypes() {
        val s = apiToSchedule("Г", autumn, listOf(
            row(1, 3, 1, "Лабораторные занятия"), row(2, 1, 2, "Практические занятия"), row(2, 1, 2, "Лекции", teacher = null),
        ), "2026-12-01T10:00:00+03:00")!!
        val mon = s.weeks.getValue("odd").getValue("mon").single()
        assertEquals("11:20", mon.timeStart); assertEquals("12:50", mon.timeEnd); assertEquals("лабораторная", mon.type)
        val tue = s.weeks.getValue("even").getValue("tue")
        assertEquals(listOf("", "А"), tue.map { it.teacher })
        assertEquals("2026-08-31", s.semester.starts); assertEquals("2027-01-03", s.semester.ends)
    }

    @Test fun parityIsContinuousThroughTheAcademicYear() {
        val autumnSchedule = apiToSchedule("Г", autumn, listOf(row(1, 1)), "2026-12-01T10:00:00+03:00")!!
        assertTrue(autumnSchedule.isOddWeek(LocalDate.of(2026, 8, 31)))
        assertFalse(autumnSchedule.isOddWeek(LocalDate.of(2026, 12, 1))) // как показывал сайт вуза
        val spring = apiToSchedule("Г", SemesterId(2025, 2), listOf(row(1, 1, start = "2026-02-09", end = "2026-06-14")), "x")!!
        assertFalse(spring.isOddWeek(LocalDate.of(2026, 2, 9))) // 24-я неделя учебного года
    }

    @Test fun weekRangeLimitsLessons() {
        val s = apiToSchedule("Г", autumn, listOf(row(1, 3, 1, "Лабораторные занятия", from = 9, to = 18)), "x")!!
        assertEquals(1, s.weekNumber(LocalDate.of(2026, 8, 31)))
        assertEquals(9, s.weekNumber(LocalDate.of(2026, 10, 26)))
        assertTrue(s.lessonsOn(LocalDate.of(2026, 10, 19)).isEmpty())  // 8-я неделя
        assertEquals(1, s.lessonsOn(LocalDate.of(2026, 10, 26)).size) // 9-я
    }

    @Test fun unknownPairNumberIsAnError() {
        try {
            apiToSchedule("Г", autumn, listOf(row(1, 8)), "x"); fail()
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test fun semesterCandidatesFollowTheCalendar() {
        assertEquals(listOf(SemesterId(2026, 1), SemesterId(2025, 2)), semesterCandidates(LocalDate.of(2026, 12, 6)))
        assertEquals(listOf(SemesterId(2026, 2), SemesterId(2026, 1)), semesterCandidates(LocalDate.of(2027, 1, 20)))
        assertEquals(listOf(SemesterId(2026, 2), SemesterId(2026, 1)), semesterCandidates(LocalDate.of(2027, 3, 1)))
        assertEquals(listOf(SemesterId(2027, 1), SemesterId(2026, 2)), semesterCandidates(LocalDate.of(2027, 9, 1)))
    }

    @Test fun convertsExams() {
        val exams = apiToExams("Г", autumn, listOf(
            ApiExam("2027-01-14", "09:00:00", ApiDisc("Физика"), "А", "К-1"),
            ApiExam("2027-01-12", "13:00", ApiDisc("Химия"), null, null),
        ), "x")
        assertEquals(listOf("Химия", "Физика"), exams.exams.map { it.subject })
        assertEquals("09:00", exams.exams[1].time)
        assertEquals(2026, exams.year); assertEquals(1, exams.semester)
        assertTrue(apiToExams("Г", autumn, emptyList(), "x").exams.isEmpty())
    }

    @Test fun academicYearStartHandlesWeekends() {
        assertEquals(LocalDate.of(2025, 9, 1), academicYearStart(2025)) // понедельник
        assertEquals(LocalDate.of(2026, 8, 31), academicYearStart(2026)) // вторник
        assertEquals(LocalDate.of(2024, 9, 2), academicYearStart(2024)) // воскресенье
        assertEquals(LocalDate.of(2029, 9, 3), academicYearStart(2029)) // суббота
    }
}
