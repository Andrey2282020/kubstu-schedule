package ru.fattum.schedule.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Чистая логика без Android: разворачивает шаблон двух недель в конкретные даты. */

private val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

private fun mondayOf(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

/**
 * Понедельник первой недели семестра. Если семестр начинается в субботу или воскресенье,
 * занятия идут со следующего понедельника. Первая неделя семестра нечётная, дальше чередуются
 * (подтверждено расписанием вуза: 9 февраля 2026 была нечётная неделя).
 */
fun semesterFirstWeek(start: LocalDate): LocalDate =
    if (start.dayOfWeek.value >= DayOfWeek.SATURDAY.value) start.plusDays(8L - start.dayOfWeek.value) else mondayOf(start)

val Schedule.semesterStarts: LocalDate get() = LocalDate.parse(semester.starts)
val Schedule.semesterEnds: LocalDate get() = LocalDate.parse(semester.ends)
val Schedule.fetchedAtInstant: Instant get() = java.time.OffsetDateTime.parse(fetchedAt).toInstant()

/** Нечётная ли неделя, в которую попадает [date]. */
fun Schedule.isOddWeek(date: LocalDate): Boolean {
    val days = ChronoUnit.DAYS.between(mondayOf(LocalDate.parse(anchor.date)), mondayOf(date))
    val weeks = Math.floorDiv(days, 7L)
    return anchor.weekIsOdd == (weeks % 2L == 0L)
}

/** Номер недели семестра: с начала семестра, первая неделя это 1. */
fun Schedule.weekNumber(date: LocalDate): Int =
    Math.floorDiv(ChronoUnit.DAYS.between(semesterFirstWeek(semesterStarts), mondayOf(date)), 7L).toInt() + 1

/** Пары на дату по шаблону. Вне семестра пар нет. */
fun Schedule.lessonsOn(date: LocalDate): List<Lesson> {
    if (date < semesterStarts || date > semesterEnds) return emptyList()
    val week = if (isOddWeek(date)) "odd" else "even"
    val number = weekNumber(date)
    return weeks[week]?.get(DAY_KEYS[date.dayOfWeek.value - 1]).orEmpty().filter { number in it.weekFrom..it.weekTo }
}

/**
 * Для виджета: день, который нужно показывать как «сегодня»-«завтра».
 * Если сегодня пар не осталось (или их нет), первым показывается завтра.
 * [graceMinutes] даёт время отметиться после последней пары.
 */
fun Schedule.widgetStartDate(now: java.time.LocalDateTime, graceMinutes: Long = 60): LocalDate {
    val today = now.toLocalDate()
    val last = lessonsOn(today).maxOfOrNull { java.time.LocalTime.parse(it.timeEnd) } ?: return today.plusDays(1)
    return if (now > java.time.LocalDateTime.of(today, last).plusMinutes(graceMinutes)) today.plusDays(1) else today
}

/**
 * Когда виджету нужно обновиться в следующий раз: начало очередной пары
 * (появляются кнопки отметки), момент переключения на завтра или полночь.
 */
fun Schedule.nextWidgetChange(now: java.time.LocalDateTime, graceMinutes: Long = 60): java.time.LocalDateTime {
    val today = now.toLocalDate()
    val lessons = lessonsOn(today)
    val candidates = buildList {
        lessons.forEach { add(java.time.LocalDateTime.of(today, java.time.LocalTime.parse(it.timeStart))) }
        lessons.maxOfOrNull { java.time.LocalTime.parse(it.timeEnd) }?.let {
            add(java.time.LocalDateTime.of(today, it).plusMinutes(graceMinutes + 1))
        }
        add(today.plusDays(1).atStartOfDay())
    }
    return candidates.filter { it > now }.min()
}
