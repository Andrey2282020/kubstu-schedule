package ru.fattum.schedule

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.offsetLabel
import ru.fattum.schedule.core.triggerAtMillis

class ReminderTest {
    @Test fun triggerIsInMoscowTime() {
        // Пара в 08:00 по Москве (UTC+3), за 15 минут: 07:45 МСК = 04:45 UTC
        val expected = Instant.parse("2026-12-03T04:45:00Z").toEpochMilli()
        assertEquals(expected, triggerAtMillis(LocalDate.of(2026, 12, 3), "08:00", 15))
    }

    @Test fun dayBeforeCrossesMidnight() {
        val expected = Instant.parse("2026-12-02T05:00:00Z").toEpochMilli() // 02.12 08:00 МСК
        assertEquals(expected, triggerAtMillis(LocalDate.of(2026, 12, 3), "08:00", 1440))
    }

    @Test fun labels() {
        assertEquals("15 мин", offsetLabel(15))
        assertEquals("1 ч", offsetLabel(60))
        assertEquals("12 ч", offsetLabel(720))
        assertEquals("1 дн", offsetLabel(1440))
    }
}
