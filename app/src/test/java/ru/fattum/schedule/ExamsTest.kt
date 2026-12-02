package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.Exam
import ru.fattum.schedule.core.examCountdown
import ru.fattum.schedule.core.splitExams

class ExamsTest {
    private fun exam(date: String, time: String = "09:00", subject: String = "Физика") =
        Exam(date, time, subject, "Иванов", "К-1")

    private val now = LocalDateTime.of(2027, 1, 12, 10, 0)

    @Test fun splitsUpcomingAndPast() {
        val split = splitExams(
            listOf(exam("2027-01-20", subject = "В"), exam("2027-01-05", subject = "А"), exam("2027-01-14", subject = "Б")),
            now,
        )
        assertEquals(listOf("Б", "В"), split.upcoming.map { it.subject })
        assertEquals(listOf("А"), split.past.map { it.subject })
    }

    @Test fun examInProgressIsNotPast() {
        // началась в 9:00, сейчас 10:00: идёт
        assertEquals(1, splitExams(listOf(exam("2027-01-12")), now).upcoming.size)
        // началась в 9:00, сейчас 12:01: прошла
        assertEquals(1, splitExams(listOf(exam("2027-01-12")), LocalDateTime.of(2027, 1, 12, 12, 1)).past.size)
    }

    @Test fun countdownLabels() {
        val today = LocalDate.of(2027, 1, 12)
        assertEquals("сегодня", examCountdown(exam("2027-01-12"), today))
        assertEquals("завтра", examCountdown(exam("2027-01-13"), today))
        assertEquals("через 8 дн.", examCountdown(exam("2027-01-20"), today))
        assertEquals("прошёл", examCountdown(exam("2027-01-10"), today))
    }
}
