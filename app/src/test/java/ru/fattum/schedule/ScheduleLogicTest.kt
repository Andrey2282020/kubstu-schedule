package ru.fattum.schedule

import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.isOddWeek
import ru.fattum.schedule.core.lessonsOn
import ru.fattum.schedule.core.widgetStartDate

class ScheduleLogicTest {
    // Якорь: вторник 2026-12-01, неделя чётная
    private val schedule = Json { ignoreUnknownKeys = true }.decodeFromString<Schedule>(
        """
        {"group":"Г","fetched_at":"2026-12-01T21:49:07+03:00",
         "anchor":{"date":"2026-12-01","week_is_odd":false},
         "semester":{"starts":"2026-08-31","ends":"2027-01-03"},
         "weeks":{
           "odd":{"mon":[{"number":3,"time_start":"11:20","time_end":"12:50","subject":"Физика","type":"лабораторная","teacher":"А","room":"1"},
                         {"number":3,"time_start":"11:20","time_end":"12:50","subject":"Физика","type":"лабораторная","teacher":"Б","room":"1"}],
                  "tue":[]},
           "even":{"mon":[],"tue":[{"number":1,"time_start":"08:00","time_end":"09:30","subject":"Физика","type":"лекция","teacher":"А","room":"2"}]}}}
        """.trimIndent()
    )

    @Test fun parityAroundAnchor() {
        assertFalse(schedule.isOddWeek(LocalDate.of(2026, 12, 1)))  // сам якорь
        assertFalse(schedule.isOddWeek(LocalDate.of(2026, 11, 30))) // понедельник той же недели
        assertFalse(schedule.isOddWeek(LocalDate.of(2026, 12, 6)))  // воскресенье той же недели
        assertTrue(schedule.isOddWeek(LocalDate.of(2026, 12, 7)))
        assertFalse(schedule.isOddWeek(LocalDate.of(2026, 12, 14)))
    }

    @Test fun parityBeforeAnchor() {
        assertTrue(schedule.isOddWeek(LocalDate.of(2026, 11, 29)))  // воскресенье предыдущей недели
        assertTrue(schedule.isOddWeek(LocalDate.of(2026, 11, 23)))
        assertFalse(schedule.isOddWeek(LocalDate.of(2026, 11, 16)))
    }

    @Test fun lessonsFollowTemplate() {
        assertEquals(1, schedule.lessonsOn(LocalDate.of(2026, 12, 1)).size) // чётный вторник
        assertEquals(2, schedule.lessonsOn(LocalDate.of(2026, 12, 7)).size) // нечётный понедельник, две подгруппы
        assertTrue(schedule.lessonsOn(LocalDate.of(2026, 12, 8)).isEmpty())
        assertTrue(schedule.lessonsOn(LocalDate.of(2026, 12, 5)).isEmpty()) // день, которого нет в шаблоне
    }

    @Test fun nothingOutsideSemester() {
        assertTrue(schedule.lessonsOn(LocalDate.of(2026, 8, 24)).isEmpty())
        assertTrue(schedule.lessonsOn(LocalDate.of(2027, 1, 5)).isEmpty())
    }

    @Test fun widgetSwitchesToTomorrowAfterGracePeriod() {
        val tuesday = LocalDate.of(2026, 12, 1) // единственная пара 08:00-09:30
        assertEquals(tuesday, schedule.widgetStartDate(LocalDateTime.of(tuesday, java.time.LocalTime.of(10, 0))))
        assertEquals(tuesday, schedule.widgetStartDate(LocalDateTime.of(tuesday, java.time.LocalTime.of(10, 30))))
        assertEquals(tuesday.plusDays(1), schedule.widgetStartDate(LocalDateTime.of(tuesday, java.time.LocalTime.of(10, 31))))
        // день без пар: сразу завтра
        val noLessons = LocalDate.of(2026, 12, 8)
        assertEquals(noLessons.plusDays(1), schedule.widgetStartDate(LocalDateTime.of(noLessons, java.time.LocalTime.of(7, 0))))
    }
}
