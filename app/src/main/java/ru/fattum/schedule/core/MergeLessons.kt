package ru.fattum.schedule.core

/** Пары одного номера с одинаковыми предметом и типом, но разными преподавателями. */
fun groupSimilar(items: List<DayItem>): List<List<DayItem>> =
    items.groupBy { Triple(it.number, it.subject, it.type) }.values.toList()

/**
 * Склеивает такие пары в одну карточку. Основной становится та, что уже отмечена,
 * иначе та, на которую пользователь ходил раньше, иначе первая. Остальные идут в [DayEntry.others].
 */
fun mergeEntries(entries: List<DayEntry>, history: List<StoredLesson>): List<DayEntry> =
    entries.groupBy { Triple(it.item.number, it.item.subject, it.item.type) }.values.map { group ->
        if (group.size == 1) return@map group[0]
        val main = group.firstOrNull { it.item.status != Attendance.NONE }
            ?: ownLesson(group.map { it.item }, history)?.let { own -> group.first { it.item.teacher == own.teacher } }
            ?: group[0]
        main.copy(others = group.filter { it !== main }.map { it.copy(others = emptyList()) })
    }

/** Делает основным преподавателя [teacher] (выбор подгруппы вручную). */
fun chooseTeacher(entry: DayEntry, teacher: String): DayEntry {
    val target = entry.others.firstOrNull { it.item.teacher == teacher } ?: return entry
    val rest = listOf(entry.copy(others = emptyList())) + entry.others.filter { it !== target }
    return target.copy(others = rest)
}
