package ru.fattum.schedule.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Сколько часов после начала экзамен ещё считается «идущим», а не прошедшим. */
private const val EXAM_HOURS = 3L

val Exam.dateTime: LocalDateTime get() = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time))

data class ExamSplit(val upcoming: List<Exam>, val past: List<Exam>)

/** Предстоящие по возрастанию даты, прошедшие от самых недавних. */
fun splitExams(exams: List<Exam>, now: LocalDateTime): ExamSplit {
    val (past, upcoming) = exams.sortedBy { it.dateTime }.partition { it.dateTime.plusHours(EXAM_HOURS) < now }
    return ExamSplit(upcoming, past.reversed())
}

fun examCountdown(exam: Exam, today: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, LocalDate.parse(exam.date))
    return when {
        days < 0 -> "прошёл"
        days == 0L -> "сегодня"
        days == 1L -> "завтра"
        else -> "через $days дн."
    }
}

/**
 * Что сохранить после обновления экзаменов: пустой ответ за тот же семестр не должен
 * стирать уже загруженный список.
 */
fun chooseExams(cached: ExamList?, fresh: ExamList): ExamList =
    if (fresh.exams.isEmpty() && cached != null && cached.exams.isNotEmpty() &&
        cached.year == fresh.year && cached.semester == fresh.semester) cached else fresh
