package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.dayItems

class DayItemStateTest {
    private val date = LocalDate.of(2026, 12, 2)
    private val lesson = StoredLesson(date, 1, "08:00", "09:30", "Физика", "лекция", "А", "1", Attendance.NONE, "")

    private fun state(time: String) =
        dayItems(null, listOf(lesson), date, LocalDateTime.of(2026, 12, 2, time.take(2).toInt(), time.takeLast(2).toInt()))[0]

    @Test fun beforeLesson() {
        val i = state("07:00"); assertEquals(Triple(false, false, false), Triple(i.started, i.current, i.finished))
    }

    @Test fun duringLesson() {
        val i = state("08:30"); assertEquals(Triple(true, true, false), Triple(i.started, i.current, i.finished))
    }

    @Test fun afterLesson() {
        val i = state("09:30"); assertEquals(Triple(true, false, true), Triple(i.started, i.current, i.finished))
    }
}
