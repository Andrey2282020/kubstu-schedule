package ru.fattum.schedule.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Семестр вуза: [year] это год начала учебного года, [number] 1 (осень) или 2 (весна). */
data class SemesterId(val year: Int, val number: Int)

/** Расписание звонков: API отдаёт только номер пары. */
val PAIR_TIMES: Map<Int, Pair<String, String>> = mapOf(
    1 to ("08:00" to "09:30"),
    2 to ("09:40" to "11:10"),
    3 to ("11:20" to "12:50"),
    4 to ("13:20" to "14:50"),
    5 to ("15:00" to "16:30"),
    6 to ("16:40" to "18:10"),
    7 to ("18:20" to "19:50"),
    8 to ("20:00" to "21:30"),
)

/** Какие семестры запрашивать для даты: сначала более новый, при пустом ответе следующий. */
fun semesterCandidates(date: LocalDate): List<SemesterId> {
    val y = date.year
    return if (date.monthValue >= 8) listOf(SemesterId(y, 1), SemesterId(y - 1, 2))
    else listOf(SemesterId(y - 1, 2), SemesterId(y - 1, 1))
}

/** «Лекции» -> «лекция» и т. д., чтобы цвета и подписи в приложении не зависели от формулировок вуза. */
fun lessonTypeName(kind: String): String {
    val k = kind.trim().lowercase()
    return when {
        k.startsWith("лекц") -> "лекция"
        k.startsWith("практ") -> "практика"
        k.startsWith("лаборатор") -> "лабораторная"
        else -> k
    }
}

/**
 * Понедельник первой учебной недели года: неделя, в которую попадает 1 сентября.
 * Если 1 сентября суббота или воскресенье, занятия начинаются со следующего понедельника.
 */
fun academicYearStart(year: Int): LocalDate {
    val first = LocalDate.of(year, 9, 1)
    return if (first.dayOfWeek.value >= DayOfWeek.SATURDAY.value) first.plusDays(8L - first.dayOfWeek.value)
    else first.with(DayOfWeek.MONDAY)
}

private val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

/**
 * Превращает ответ API в шаблон двух недель. Чётность недель считается от начала
 * семестра: первая неделя семестра нечётная, дальше чередуются. Пустой список означает, что расписания нет.
 */
fun apiToSchedule(group: String, semester: SemesterId, rows: List<ApiLesson>, fetchedAt: String): Schedule? {
    if (rows.isEmpty()) return null
    val unknown = rows.map { it.pair }.firstOrNull { it !in PAIR_TIMES }
    require(unknown == null) { "Неизвестное время пары №$unknown" }
    val start = rows.minOf { LocalDate.parse(it.graph.datestart) }
    val end = rows.maxOf { LocalDate.parse(it.graph.dateend) }
    val firstWeek = semesterFirstWeek(start)
    fun week(parity: Int) = DAY_KEYS.mapIndexed { index, key ->
        key to rows.filter { it.nedtype.id == parity && it.dayofweek.id == index + 1 }
            .sortedWith(compareBy({ it.pair }, { it.teacher.orEmpty() }))
            .map {
                val (from, to) = PAIR_TIMES.getValue(it.pair)
                Lesson(
                    number = it.pair, timeStart = from, timeEnd = to,
                    subject = it.disc.name.trim(), type = lessonTypeName(it.kindofnagr.name),
                    teacher = it.teacher.orEmpty().trim(), room = it.classroom.orEmpty().trim(),
                    weekFrom = it.weekFrom, weekTo = it.weekTo,
                )
            }
    }.toMap()
    return Schedule(
        group = group,
        fetchedAt = fetchedAt,
        anchor = Anchor(firstWeek.toString(), weekIsOdd = true),
        semester = Semester(start.toString(), end.toString()),
        weeks = mapOf("odd" to week(1), "even" to week(2)),
    )
}

/** Экзамены из ответа API. Пустой список это нормально: сессия ещё не назначена. */
fun apiToExams(group: String, semester: SemesterId, rows: List<ApiExam>, fetchedAt: String): ExamList {
    val exams = rows.map {
        require(Regex("""\d{4}-\d{2}-\d{2}""").matches(it.date)) { "Неразобранная дата экзамена: ${it.date}" }
        Exam(
            date = it.date,
            time = LocalTime.parse(it.time.ifBlank { "00:00" }).toString(),
            subject = it.disc.name.trim(),
            teacher = it.teacher.orEmpty().trim(),
            room = it.classroom.orEmpty().trim(),
        )
    }.sortedWith(compareBy({ it.date }, { it.time }))
    return ExamList(group, fetchedAt, semester.year, semester.number, exams)
}
