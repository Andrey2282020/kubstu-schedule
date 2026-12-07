package ru.fattum.schedule.core

import java.time.LocalDate
import java.time.LocalDateTime

/** Семестр, в который попадает дата: с августа осень, январь это ещё осень, с февраля по июль весна. */
fun semesterOf(date: LocalDate): SemesterId = when {
    date.monthValue >= 8 -> SemesterId(date.year, 1)
    date.monthValue == 1 -> SemesterId(date.year - 1, 1)
    else -> SemesterId(date.year - 1, 2)
}

/** «Осень 2026» или «Весна 2027». */
fun SemesterId.label(): String = if (number == 1) "Осень $year" else "Весна ${year + 1}"

val SemesterId.key: String get() = "$year-$number"

fun semesterFromKey(key: String?): SemesterId? {
    val parts = key?.split("-") ?: return null
    if (parts.size != 2) return null
    return SemesterId(parts[0].toIntOrNull() ?: return null, parts[1].toIntOrNull() ?: return null)
}

/** Статистика по каждому семестру, в котором есть начавшиеся пары. Новые семестры первыми. */
fun statsBySemester(lessons: List<StoredLesson>, now: LocalDateTime): List<Pair<SemesterId, List<SubjectStats>>> =
    lessons.groupBy { semesterOf(it.date) }
        .map { (semester, rows) -> semester to subjectStats(rows, now) }
        .filter { it.second.isNotEmpty() }
        .sortedWith(compareByDescending<Pair<SemesterId, List<SubjectStats>>> { it.first.year }.thenByDescending { it.first.number })

/** Какой семестр показывать по умолчанию: текущий по календарю, а если по нему ничего нет, самый новый. */
fun defaultSemester(available: List<SemesterId>, today: LocalDate): SemesterId? =
    available.firstOrNull { it == semesterOf(today) } ?: available.firstOrNull()
