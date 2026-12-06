package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.dayMarkTargets
import ru.fattum.schedule.core.ownGroup
import ru.fattum.schedule.core.promptTargets

class DayMarksTest {
    private val date = LocalDate.of(2026, 12, 2)

    private fun item(number: Int, teacher: String, status: Attendance = Attendance.NONE, started: Boolean = true,
                     subject: String = "Англ", start: String = "08:00", end: String = "09:30") =
        DayItem(date, number, start, end, subject, "практика", teacher, "1", status, "", started)

    private fun history(subject: String, teacher: String, status: Attendance, times: Int) =
        List(times) { StoredLesson(date.minusDays(it + 1L), 1, "08:00", "09:30", subject, "практика", teacher, "1", status, "") }

    @Test fun sameSubjectAndTypeIsOneLesson() {
        val slot = listOf(item(1, "А"), item(1, "Б"))
        assertEquals(listOf("А", "Б"), ownGroup(slot, emptyList())?.map { it.teacher })
    }

    @Test fun differentSubjectsChosenByHistory() {
        val slot = listOf(item(1, "А", subject = "Англ"), item(1, "Б", subject = "Нем"))
        val h = history("Нем", "Б", Attendance.PRESENT, 3) + history("Англ", "А", Attendance.PRESENT, 1)
        assertEquals("Б", ownGroup(slot, h)?.single()?.teacher)
    }

    @Test fun differentSubjectsUnclearWithoutHistoryOrOnTie() {
        val slot = listOf(item(1, "А", subject = "Англ"), item(1, "Б", subject = "Нем"))
        assertNull(ownGroup(slot, emptyList()))
        assertNull(ownGroup(slot, history("Англ", "А", Attendance.PRESENT, 2) + history("Нем", "Б", Attendance.ABSENT, 2)))
    }

    @Test fun markDayMarksBothTeachersOfOnePairAndSkipsAmbiguous() {
        val items = listOf(
            item(1, "А"), item(1, "Б"),                     // один предмет и тип: отмечаем обоих
            item(2, "В", subject = "Физика"), item(2, "Д", subject = "Химия"), // разные предметы, истории нет: пропуск
            item(3, "Г", status = Attendance.ABSENT),       // уже отмечено
            item(4, "Е", started = false),                  // не началась
        )
        val plan = dayMarkTargets(items, emptyList())
        assertEquals(listOf("А", "Б"), plan.targets.map { it.teacher })
        assertEquals(1, plan.skipped)
    }

    @Test fun promptsOnlyAfterDelayAndUntilMaxAge() {
        val items = listOf(item(1, "А"))
        assertEquals(0, promptTargets(items, emptyList(), LocalDateTime.of(2026, 12, 2, 9, 34)).size)
        assertEquals(1, promptTargets(items, emptyList(), LocalDateTime.of(2026, 12, 2, 9, 35)).size)
        assertEquals(0, promptTargets(items, emptyList(), LocalDateTime.of(2026, 12, 2, 12, 31)).size)
        assertNotNull(promptTargets(items, emptyList(), LocalDateTime.of(2026, 12, 2, 10, 0))[0].own)
    }

    @Test fun noPromptWhenAlreadyMarked() {
        val items = listOf(item(1, "А", status = Attendance.PRESENT))
        assertEquals(0, promptTargets(items, emptyList(), LocalDateTime.of(2026, 12, 2, 10, 0)).size)
    }
}
