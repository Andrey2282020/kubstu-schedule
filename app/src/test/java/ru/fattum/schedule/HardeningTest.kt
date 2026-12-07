package ru.fattum.schedule

import java.io.IOException
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.fattum.schedule.core.*

class HardeningTest {
    private fun schedule(starts: String, ends: String) = Schedule(
        group = "Г", fetchedAt = "2026-12-01T10:00:00+03:00", anchor = Anchor(starts, true),
        semester = Semester(starts, ends), weeks = emptyMap(),
    )

    private val autumn = schedule("2026-08-31", "2027-01-03")
    private val spring = schedule("2027-02-08", "2027-06-13")

    @Test fun firstScheduleIsAccepted() {
        assertEquals(RefreshDecision.Accept, decideRefresh(null, autumn, LocalDate.of(2026, 12, 7)))
    }

    @Test fun pastSemesterIsRejected() {
        val decision = decideRefresh(autumn, schedule("2026-02-09", "2026-06-14"), LocalDate.of(2026, 12, 7))
        assertTrue(decision is RefreshDecision.Reject)
    }

    @Test fun truncatedResponseIsRejected() {
        val decision = decideRefresh(autumn, schedule("2026-08-31", "2026-10-05"), LocalDate.of(2026, 10, 10))
        assertTrue(decision is RefreshDecision.Reject)
    }

    @Test fun longerResponseOfSameSemesterIsAccepted() {
        val decision = decideRefresh(schedule("2026-08-31", "2026-12-20"), autumn, LocalDate.of(2026, 12, 7))
        assertEquals(RefreshDecision.Accept, decision)
    }

    @Test fun futureSemesterWaitsWhileCurrentIsRunning() {
        assertEquals(RefreshDecision.KeepSaved, decideRefresh(autumn, spring, LocalDate.of(2027, 1, 2)))
    }

    @Test fun futureSemesterIsAcceptedAfterCurrentEnded() {
        assertEquals(RefreshDecision.Accept, decideRefresh(autumn, spring, LocalDate.of(2027, 1, 4)))
        assertEquals(RefreshDecision.Accept, decideRefresh(autumn, spring, LocalDate.of(2027, 2, 8)))
    }

    private val s1 = SemesterId(2026, 2)
    private val s2 = SemesterId(2026, 1)

    @Test fun firstSuccessfulSkipsEmptyAndBadSemesters() {
        val result = firstSuccessful(listOf(s1, s2)) { if (it == s1) null else "ok" }
        assertEquals("ok", result)
        val afterError = firstSuccessful(listOf(s1, s2)) { if (it == s1) error("isok=false") else "ok" }
        assertEquals("ok", afterError)
    }

    @Test fun firstSuccessfulReportsErrorsWhenNothingFound() {
        try {
            firstSuccessful<String>(listOf(s1, s2)) { if (it == s1) error("первая") else null }
            fail()
        } catch (e: IllegalStateException) {
            assertEquals("первая", e.message)
        }
        assertNull(firstSuccessful<String>(listOf(s1, s2)) { null })
    }

    @Test fun networkFailureStopsSearchImmediately() {
        var calls = 0
        try {
            firstSuccessful<String>(listOf(s1, s2)) { calls++; throw IOException("сеть") }
            fail()
        } catch (_: IOException) {
        }
        assertEquals(1, calls)
    }

    private fun exams(year: Int, number: Int, vararg subjects: String) =
        ExamList("Г", "x", year, number, subjects.map { Exam("2027-01-20", "09:00", it, "", "") })

    @Test fun emptyAnswerDoesNotEraseSavedExams() {
        val cached = exams(2026, 1, "Физика")
        assertSame(cached, chooseExams(cached, exams(2026, 1)))
    }

    @Test fun emptyAnswerForNewSemesterReplacesOldList() {
        val fresh = exams(2026, 2)
        assertSame(fresh, chooseExams(exams(2026, 1, "Физика"), fresh))
        assertSame(fresh, chooseExams(null, fresh))
    }

    @Test fun nonEmptyAnswerReplacesSavedExams() {
        val fresh = exams(2026, 1, "Физика", "Математика")
        assertSame(fresh, chooseExams(exams(2026, 1, "Физика"), fresh))
    }

    @Test fun backupRowValidation() {
        assertTrue(isValidBackupLesson("2026-12-07", 3, "11:20", "12:50"))
        assertFalse(isValidBackupLesson("2026-12-07", 3, "9", "12:50"))
        assertFalse(isValidBackupLesson("2026-12-07", 3, "11:20", "25:00"))
        assertFalse(isValidBackupLesson("2026-12-07", 3, "12:50", "11:20"))
        assertFalse(isValidBackupLesson("2026-13-07", 3, "11:20", "12:50"))
        assertFalse(isValidBackupLesson("2026-12-07", 0, "11:20", "12:50"))
    }
}
