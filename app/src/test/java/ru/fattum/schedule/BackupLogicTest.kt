package ru.fattum.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.fitCount
import ru.fattum.schedule.core.mergeMarks

class BackupLogicTest {
    @Test fun localMarksWin() {
        assertEquals(
            Pair(Attendance.PRESENT, "моя"),
            mergeMarks(Attendance.PRESENT, "моя", Attendance.ABSENT, "из файла"),
        )
    }

    @Test fun backupFillsGaps() {
        assertEquals(
            Pair(Attendance.ABSENT, "из файла"),
            mergeMarks(Attendance.NONE, "  ", Attendance.ABSENT, "из файла"),
        )
    }

    @Test fun fitsLeadingItemsOnly() {
        assertEquals(2, fitCount(listOf(24, 36, 36), 60))
        assertEquals(0, fitCount(listOf(24, 36), 10))
        assertEquals(3, fitCount(listOf(1, 1, 1), 100))
        assertEquals(1, fitCount(listOf(30, 10, 10), 35)) // дальше не заглядываем, порядок важен
    }
}
