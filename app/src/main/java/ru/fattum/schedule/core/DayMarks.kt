package ru.fattum.schedule.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private val MARKED = setOf(Attendance.PRESENT, Attendance.ABSENT, Attendance.EXCUSED)

/** Через сколько минут после конца пары спрашивать об отметке, и сколько времени вопрос ещё актуален. */
const val PROMPT_DELAY_MINUTES = 5L
const val PROMPT_MAX_AGE_MINUTES = 180L

/** Одна «логическая» пара: одинаковые предмет и тип в одно время (разные преподаватели считаются одной парой). */
fun lessonGroups(slot: List<DayItem>): List<List<DayItem>> = slot.groupBy { it.subject to it.type }.values.toList()

/**
 * Из пар с одним номером (разные предметы у подгрупп) выбирает ту, на которую ходит пользователь:
 * у которой больше всего его прошлых отметок. Пары с тем же предметом и типом, но другим
 * преподавателем, считаются одной парой. null, если однозначно выбрать нельзя.
 */
fun ownGroup(slot: List<DayItem>, history: List<StoredLesson>): List<DayItem>? {
    val groups = lessonGroups(slot)
    if (groups.size == 1) return groups[0]
    val counts = groups.map { g -> history.count { it.subject == g[0].subject && it.type == g[0].type && it.status in MARKED } }
    val best = counts.max()
    if (best == 0 || counts.count { it == best } > 1) return null
    return groups[counts.indexOf(best)]
}

/** Что отметит кнопка «Все были»: [targets] получат отметку, [skipped] номеров пар пропущено из-за неясной подгруппы. */
data class MarkPlan(val targets: List<DayItem>, val skipped: Int)

fun dayMarkTargets(items: List<DayItem>, history: List<StoredLesson>): MarkPlan {
    val targets = mutableListOf<DayItem>()
    var skipped = 0
    items.groupBy { it.number }.toSortedMap().values.forEach { slot ->
        // Не трогаем номера, где отметка уже есть или пара ещё не началась
        if (slot.any { it.status != Attendance.NONE } || slot.none { it.started }) return@forEach
        val own = ownGroup(slot, history)
        if (own != null) targets.addAll(own) else skipped++
    }
    return MarkPlan(targets, skipped)
}

/** Пара, о которой пора спросить в уведомлении. [own] null, если неясно, какая подгруппа. */
data class PromptTarget(val key: String, val date: LocalDate, val number: Int, val own: List<DayItem>?, val candidates: List<DayItem>)

fun promptTargets(items: List<DayItem>, history: List<StoredLesson>, now: LocalDateTime): List<PromptTarget> =
    items.groupBy { it.date to it.number }.values.mapNotNull { slot ->
        val first = slot.first()
        val end = LocalDateTime.of(first.date, LocalTime.parse(first.timeEnd))
        val due = now >= end.plusMinutes(PROMPT_DELAY_MINUTES) && now <= end.plusMinutes(PROMPT_MAX_AGE_MINUTES)
        if (!due || slot.any { it.status != Attendance.NONE }) null
        else PromptTarget("${first.date}|${first.number}", first.date, first.number, ownGroup(slot, history), slot)
    }.sortedBy { it.number }

fun promptNotificationId(date: LocalDate, number: Int): Int = "$date|$number".hashCode()

/** Когда в следующий раз нужно проверить, не пора ли спросить об отметке. */
fun Schedule.nextPromptTime(now: LocalDateTime, days: Long = 8): LocalDateTime? =
    (0..days).flatMap { shift ->
        val date = now.toLocalDate().plusDays(shift)
        lessonsOn(date).map { LocalDateTime.of(date, LocalTime.parse(it.timeEnd)).plusMinutes(PROMPT_DELAY_MINUTES) }
    }.filter { it > now }.minOrNull()
