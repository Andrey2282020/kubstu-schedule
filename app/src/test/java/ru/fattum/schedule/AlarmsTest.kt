package ru.fattum.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ru.fattum.schedule.core.AlarmField
import ru.fattum.schedule.core.formatTime
import ru.fattum.schedule.core.parseTime
import ru.fattum.schedule.core.solveAlarms

class AlarmsTest {
    private val t = { s: String -> parseTime(s)!! }

    @Test fun parsesTimes() {
        assertEquals(450, parseTime("7:30")); assertEquals(450, parseTime("07.30")); assertEquals(450, parseTime("730"))
        assertEquals(450, parseTime("0730")); assertEquals(0, parseTime("0:00"))
        assertNull(parseTime("24:00")); assertNull(parseTime("7:60")); assertNull(parseTime("07")); assertNull(parseTime("abc"))
        assertEquals("07:05", formatTime(425))
    }

    @Test fun computesLast() {
        val s = solveAlarms(t("7:00"), 5, 10, null, emptyList())
        assertEquals(AlarmField.LAST, s.derived); assertEquals(t("7:40"), s.last)
        assertEquals(listOf(420, 430, 440, 450, 460), s.times)
    }

    @Test fun computesFirst() {
        val s = solveAlarms(null, 5, 10, t("7:40"), emptyList())
        assertEquals(t("7:00"), s.first)
    }

    @Test fun computesCount() {
        val s = solveAlarms(t("7:00"), null, 10, t("7:40"), emptyList())
        assertEquals(5, s.count); assertNull(s.error)
    }

    @Test fun computesInterval() {
        val s = solveAlarms(t("7:00"), 5, null, t("7:40"), emptyList())
        assertEquals(10, s.interval)
    }

    @Test fun reportsInconsistentValues() {
        assertNotNull(solveAlarms(t("7:00"), null, 7, t("7:40"), emptyList()).error) // 40 не делится на 7
        assertNotNull(solveAlarms(t("7:00"), 4, null, t("7:40"), emptyList()).error) // 40 не делится на 3
        assertNotNull(solveAlarms(t("8:00"), null, 10, t("7:00"), emptyList()).error)
        assertNotNull(solveAlarms(t("23:50"), 5, 10, null, emptyList()).error) // за полночь
        assertNotNull(solveAlarms(null, 5, 10, t("0:30"), emptyList()).error) // раньше 00:00
    }

    @Test fun twoFieldsAreNotEnough() {
        val s = solveAlarms(t("7:00"), 5, null, null, emptyList())
        assertNull(s.derived); assertNull(s.times)
    }

    @Test fun singleAlarm() {
        val s = solveAlarms(t("7:00"), 1, null, null, emptyList())
        assertEquals(listOf(420), s.times)
        assertEquals(listOf(420), solveAlarms(t("7:00"), 1, null, t("7:00"), emptyList()).times)
        assertNotNull(solveAlarms(t("7:00"), 1, null, t("7:10"), emptyList()).error)
    }

    @Test fun allFourRecomputesOldestEdited() {
        // правили по порядку: время первого, количество, интервал, последнее -> пересчитывается первое
        val order = listOf(AlarmField.FIRST, AlarmField.COUNT, AlarmField.INTERVAL, AlarmField.LAST)
        val s = solveAlarms(t("7:00"), 5, 10, t("7:30"), order)
        assertEquals(AlarmField.FIRST, s.derived); assertEquals(t("6:50"), s.first)
        val s2 = solveAlarms(t("7:00"), 5, 10, t("7:30"), listOf(AlarmField.LAST, AlarmField.FIRST, AlarmField.COUNT, AlarmField.INTERVAL))
        assertEquals(AlarmField.LAST, s2.derived); assertEquals(t("7:40"), s2.last)
    }
}
