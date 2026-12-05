package ru.fattum.schedule.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Attendance { NONE, PRESENT, ABSENT, EXCUSED, CANCELLED }

/** Пара, сохранённая на телефоне: после сохранения смена шаблона её не меняет. */
data class StoredLesson(
    val date: LocalDate,
    val number: Int,
    val timeStart: String,
    val timeEnd: String,
    val subject: String,
    val type: String,
    val teacher: String,
    val room: String,
    val status: Attendance,
    val note: String,
)

/** Пара для показа: либо сохранённая, либо ещё только из шаблона. */
data class DayItem(
    val date: LocalDate,
    val number: Int,
    val timeStart: String,
    val timeEnd: String,
    val subject: String,
    val type: String,
    val teacher: String,
    val room: String,
    val status: Attendance,
    val note: String,
    val started: Boolean,
    /** Пара идёт прямо сейчас. */
    val current: Boolean = false,
    /** Пара уже закончилась. */
    val finished: Boolean = false,
) {
    val key: String get() = "$date-$number-$teacher"
}

fun lessonStarted(date: LocalDate, timeStart: String, now: LocalDateTime): Boolean {
    val today = now.toLocalDate()
    return date < today || (date == today && !LocalTime.parse(timeStart).isAfter(now.toLocalTime()))
}

fun lessonEnded(date: LocalDate, timeEnd: String, now: LocalDateTime): Boolean {
    val today = now.toLocalDate()
    return date < today || (date == today && !LocalTime.parse(timeEnd).isAfter(now.toLocalTime()))
}

/**
 * Пары дня: сохранённые + пары из шаблона, которых ещё нет в базе.
 * Прошедшие дни показываются только из базы, чтобы новый шаблон их не менял.
 */
fun dayItems(schedule: Schedule?, stored: List<StoredLesson>, date: LocalDate, now: LocalDateTime): List<DayItem> {
    val fromBase = stored.map {
        DayItem(it.date, it.number, it.timeStart, it.timeEnd, it.subject, it.type, it.teacher, it.room,
            it.status, it.note, lessonStarted(it.date, it.timeStart, now),
            current = lessonStarted(it.date, it.timeStart, now) && !lessonEnded(it.date, it.timeEnd, now),
            finished = lessonEnded(it.date, it.timeEnd, now))
    }
    val fromTemplate = if (schedule == null || date < now.toLocalDate()) {
        emptyList()
    } else {
        schedule.lessonsOn(date)
            .filter { l -> stored.none { it.number == l.number && it.teacher == l.teacher } }
            .map { DayItem(date, it.number, it.timeStart, it.timeEnd, it.subject, it.type, it.teacher, it.room,
                Attendance.NONE, "", lessonStarted(date, it.timeStart, now),
                current = lessonStarted(date, it.timeStart, now) && !lessonEnded(date, it.timeEnd, now),
                finished = lessonEnded(date, it.timeEnd, now)) }
    }
    return (fromBase + fromTemplate).sortedWith(compareBy({ it.number }, { it.teacher }))
}

/** Что нужно сохранить в базу и до какого дня включительно всё уже сохранено. */
data class FreezePlan(val lessons: List<Pair<LocalDate, Lesson>>, val frozenThrough: LocalDate?)

/**
 * Пары, которые уже начались, по текущему шаблону. Вызывать ДО замены шаблона новым,
 * тогда изменения расписания затронут только будущие пары.
 */
fun Schedule.freezePlan(frozenThrough: LocalDate?, now: LocalDateTime): FreezePlan {
    val today = now.toLocalDate()
    val last = minOf(today.minusDays(1), semesterEnds)
    val from = frozenThrough?.plusDays(1) ?: semesterStarts
    val lessons = mutableListOf<Pair<LocalDate, Lesson>>()
    var day = from
    while (day <= last) {
        lessonsOn(day).forEach { lessons += day to it }
        day = day.plusDays(1)
    }
    lessonsOn(today)
        .filter { lessonStarted(today, it.timeStart, now) }
        .forEach { lessons += today to it }
    return FreezePlan(lessons, if (from <= last) last else frozenThrough)
}

/** Статистика посещаемости по предмету и преподавателю (учитываются только начавшиеся пары). */
data class SubjectStats(
    val subject: String,
    val teacher: String,
    val present: Int,
    val absent: Int,
    val excused: Int,
    val unmarked: Int,
    val cancelled: Int,
    /** Типы пар этого преподавателя по предмету (лекция, практика, лабораторная). */
    val types: List<String> = emptyList(),
) {
    /** Пары, по которым есть отметка о посещении (без «пары не было»). */
    val counted: Int get() = present + absent + excused
    val percent: Int? get() = if (counted == 0) null else present * 100 / counted
    val key: String get() = "$subject|$teacher"
}

/**
 * Считает по паре «предмет + преподаватель»: у подгрупп преподаватели разные,
 * поэтому чужая подгруппа не портит статистику своей. Карточки без отметок идут в конец.
 */
fun subjectStats(lessons: List<StoredLesson>, now: LocalDateTime): List<SubjectStats> =
    lessons
        .filter { lessonStarted(it.date, it.timeStart, now) }
        .groupBy { it.subject to it.teacher }
        .map { (key, rows) ->
            SubjectStats(
                subject = key.first,
                teacher = key.second,
                present = rows.count { it.status == Attendance.PRESENT },
                absent = rows.count { it.status == Attendance.ABSENT },
                excused = rows.count { it.status == Attendance.EXCUSED },
                unmarked = rows.count { it.status == Attendance.NONE },
                cancelled = rows.count { it.status == Attendance.CANCELLED },
                types = rows.map { it.type }.distinct().sorted(),
            )
        }
        .sortedWith(compareBy({ it.counted == 0 && it.cancelled == 0 }, { it.subject }, { it.teacher }))

/** Начавшиеся пары одного предмета у одного преподавателя, от новых к старым. */
fun subjectLessons(all: List<StoredLesson>, subject: String, teacher: String, now: LocalDateTime): List<StoredLesson> =
    all.filter { it.subject == subject && it.teacher == teacher && lessonStarted(it.date, it.timeStart, now) }
        .sortedWith(compareByDescending<StoredLesson> { it.date }.thenByDescending { it.number })
