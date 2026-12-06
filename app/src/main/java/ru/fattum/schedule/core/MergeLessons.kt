package ru.fattum.schedule.core

/** Пары одного номера с одинаковыми предметом и типом, но разными преподавателями. */
fun groupSimilar(items: List<DayItem>): List<List<DayItem>> =
    items.groupBy { Triple(it.number, it.subject, it.type) }.values.toList()

/** Все пары карточки: основная и остальные преподаватели. */
fun DayEntry.all(): List<DayEntry> = listOf(this) + others

/**
 * Склеивает такие пары в одну карточку (одна пара с несколькими преподавателями).
 * Показывается отметка и заметка той, что уже заполнена; напоминания собираются со всех.
 */
fun mergeEntries(entries: List<DayEntry>): List<DayEntry> =
    entries.groupBy { Triple(it.item.number, it.item.subject, it.item.type) }.values.map { group ->
        if (group.size == 1) return@map group[0]
        val main = group.firstOrNull { it.item.status != Attendance.NONE } ?: group[0]
        val note = group.map { it.item.note }.firstOrNull { it.isNotBlank() } ?: ""
        DayEntry(
            item = main.item.copy(note = note),
            reminders = group.flatMap { it.reminders }.sortedBy { it.triggerAt },
            others = group.filter { it !== main }.map { it.copy(others = emptyList()) },
        )
    }

/** «Гаврилов Александр Иванович» -> «Гаврилов А.И.» (для узких мест вроде виджета). */
fun shortName(full: String): String {
    val parts = full.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.size < 2) return full.trim()
    return parts[0] + " " + parts.drop(1).joinToString("") { it.first().uppercase() + "." }
}
