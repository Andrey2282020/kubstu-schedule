package ru.fattum.schedule.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Время пар всегда московское, независимо от часового пояса телефона. */
val MOSCOW: ZoneId = ZoneId.of("Europe/Moscow")

/** Варианты «за сколько до пары напомнить», в минутах. */
val REMINDER_OFFSETS = listOf(15, 30, 60, 180, 720, 1440)

data class Reminder(val id: Long, val text: String, val minutesBefore: Int, val triggerAt: Long)

/** Пара вместе с её напоминаниями. */
/** [others] — такая же пара у другого преподавателя (подгруппа), показывается в той же карточке. */
data class DayEntry(val item: DayItem, val reminders: List<Reminder>, val others: List<DayEntry> = emptyList())

fun offsetLabel(minutes: Int): String = when {
    minutes % 1440 == 0 -> "${minutes / 1440} дн"
    minutes % 60 == 0 -> "${minutes / 60} ч"
    else -> "$minutes мин"
}

/** Момент (мс от начала эпохи), когда нужно показать напоминание. */
fun triggerAtMillis(date: LocalDate, timeStart: String, minutesBefore: Int): Long =
    LocalDateTime.of(date, LocalTime.parse(timeStart))
        .minusMinutes(minutesBefore.toLong())
        .atZone(MOSCOW)
        .toInstant()
        .toEpochMilli()
