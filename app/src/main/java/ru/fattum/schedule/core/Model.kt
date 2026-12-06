package ru.fattum.schedule.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Формат schedule.json с сервера: шаблон двух недель и якорь для чётности. */
@Serializable
data class Schedule(
    val group: String,
    @SerialName("fetched_at") val fetchedAt: String,
    val anchor: Anchor,
    val semester: Semester,
    val weeks: Map<String, Map<String, List<Lesson>>>,
)

@Serializable
data class Anchor(
    val date: String,
    @SerialName("week_is_odd") val weekIsOdd: Boolean,
)

@Serializable
data class Semester(val starts: String, val ends: String)

@Serializable
data class Lesson(
    val number: Int,
    @SerialName("time_start") val timeStart: String,
    @SerialName("time_end") val timeEnd: String,
    val subject: String,
    val type: String,
    val teacher: String,
    val room: String,
    /** Пара идёт только с недели [weekFrom] по [weekTo] семестра (неделя 1 начинается с начала семестра). */
    @SerialName("week_from") val weekFrom: Int = 1,
    @SerialName("week_to") val weekTo: Int = 99,
)

/** Формат exams.json с сервера. Пустой список значит, что экзамены ещё не назначены. */
@Serializable
data class ExamList(
    val group: String,
    @SerialName("fetched_at") val fetchedAt: String,
    val year: Int,
    val semester: Int,
    val exams: List<Exam>,
)

@Serializable
data class Exam(
    val date: String,
    val time: String,
    val subject: String,
    val teacher: String,
    val room: String,
)
