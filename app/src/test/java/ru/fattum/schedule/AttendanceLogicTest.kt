package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fattum.schedule.core.Anchor
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.Lesson
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.Semester
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.freezePlan
import ru.fattum.schedule.core.nextWidgetChange
import ru.fattum.schedule.core.widgetStartDate

class AttendanceLogicTest {
    private fun lesson(number: Int, start: String, end: String, teacher: String = "А") =
        Lesson(number, start, end, "Физика", "лекция", teacher, "1")

    // Якорь: 2026-12-01 чётная неделя. Нечётная: пн (две подгруппы). Чётная: вт, ср.
    private val schedule = Schedule(
        group = "Г",
        fetchedAt = "2026-12-01T21:49:07+03:00",
        anchor = Anchor("2026-12-01", false),
        semester = Semester("2026-11-30", "2027-01-03"),
        weeks = mapOf(
            "odd" to mapOf(
                "mon" to listOf(lesson(3, "11:20", "12:50", "А"), lesson(3, "11:20", "12:50", "Б")),
            ),
            "even" to mapOf(
                "tue" to listOf(lesson(1, "08:00", "09:30")),
                "wed" to listOf(lesson(2, "09:40", "11:10")),
            ),
        ),
    )

    private fun at(day: Int, time: String) = LocalDateTime.of(2026, 12, day, time.take(2).toInt(), time.drop(3).toInt())

    @Test fun firstFreezeTakesPastDaysAndStartedToday() {
        val plan = schedule.freezePlan(null, at(2, "10:00")) // среда, пара 09:40 уже идёт
        assertEquals(listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)), plan.lessons.map { it.first })
        assertEquals(LocalDate.of(2026, 12, 1), plan.frozenThrough)
    }

    @Test fun notStartedTodayIsNotFrozen() {
        val plan = schedule.freezePlan(null, at(2, "09:00"))
        assertEquals(1, plan.lessons.size)
    }

    @Test fun nextFreezeContinuesFromSavedDay() {
        val plan = schedule.freezePlan(LocalDate.of(2026, 12, 1), at(3, "07:00"))
        assertEquals(listOf(LocalDate.of(2026, 12, 2)), plan.lessons.map { it.first })
        assertEquals(LocalDate.of(2026, 12, 2), plan.frozenThrough)
    }

    @Test fun nothingToFreezeBeforeSemester() {
        val plan = schedule.freezePlan(null, LocalDateTime.of(2026, 11, 15, 12, 0))
        assertTrue(plan.lessons.isEmpty())
        assertNull(plan.frozenThrough)
    }

    @Test fun pastDayShowsOnlyStoredEvenIfTemplateChanged() {
        val stored = listOf(StoredLesson(LocalDate.of(2026, 12, 1), 1, "08:00", "09:30", "Физика", "лекция",
            "Старый преподаватель", "1", Attendance.PRESENT, "заметка"))
        val items = dayItems(schedule, stored, LocalDate.of(2026, 12, 1), at(3, "12:00"))
        assertEquals(1, items.size)
        assertEquals("Старый преподаватель", items[0].teacher)
        assertEquals(Attendance.PRESENT, items[0].status)
        assertTrue(items[0].started)
    }

    @Test fun pastDayWithoutStoredIsEmpty() {
        assertTrue(dayItems(schedule, emptyList(), LocalDate.of(2026, 12, 1), at(3, "12:00")).isEmpty())
    }

    @Test fun futureDayComesFromTemplateWithBothSubgroups() {
        val items = dayItems(schedule, emptyList(), LocalDate.of(2026, 12, 7), at(2, "12:00"))
        assertEquals(listOf("А", "Б"), items.map { it.teacher })
        assertTrue(items.none { it.started })
    }

    @Test fun todayMixesStoredAndTemplateWithoutDuplicates() {
        val stored = listOf(StoredLesson(LocalDate.of(2026, 12, 2), 2, "09:40", "11:10", "Физика", "лекция",
            "А", "1", Attendance.ABSENT, ""))
        val items = dayItems(schedule, stored, LocalDate.of(2026, 12, 2), at(2, "10:00"))
        assertEquals(1, items.size)
        assertEquals(Attendance.ABSENT, items[0].status)
    }

    // Чётная среда 2026-12-02: одна пара 09:40-11:10 (грация 60 минут)
    @Test fun widgetChangesAtLessonStartThenAfterGraceThenMidnight() {
        assertEquals(at(2, "09:40"), schedule.nextWidgetChange(at(2, "07:00")))
        assertEquals(at(2, "12:11"), schedule.nextWidgetChange(at(2, "09:40")))
        assertEquals(LocalDateTime.of(2026, 12, 3, 0, 0), schedule.nextWidgetChange(at(2, "12:11")))
    }

    @Test fun widgetShowsTomorrowOnlyAfterGrace() {
        assertEquals(LocalDate.of(2026, 12, 2), schedule.widgetStartDate(at(2, "12:10")))
        assertEquals(LocalDate.of(2026, 12, 3), schedule.widgetStartDate(at(2, "12:11")))
    }
}
