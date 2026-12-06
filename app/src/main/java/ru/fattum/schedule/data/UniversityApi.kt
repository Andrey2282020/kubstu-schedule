package ru.fattum.schedule.data

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.fattum.schedule.core.SemesterId

private const val API = "https://elkaf.kubstu.ru/api/timetable"
const val DEFAULT_GROUP = "25-КБ-ИБ4"

private const val PREFS = "university"

/** Группа, для которой показывается расписание. */
fun currentGroup(context: Context): String =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("group", DEFAULT_GROUP) ?: DEFAULT_GROUP

/** Семестр, расписание которого последний раз успешно загружено (для экзаменов). */
fun currentSemester(context: Context): SemesterId {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val year = prefs.getInt("semester_year", 0)
    val number = prefs.getInt("semester_number", 0)
    return if (year > 0 && number > 0) SemesterId(year, number) else ru.fattum.schedule.core.semesterCandidates(LocalDate.now()).first()
}

fun saveSemester(context: Context, semester: SemesterId) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putInt("semester_year", semester.year).putInt("semester_number", semester.number).apply()
}

fun nowIso(): String = OffsetDateTime.now().toString()

fun timetableUrl(kind: String, group: String, semester: SemesterId): String =
    "$API/$kind?gr=${URLEncoder.encode(group, "UTF-8")}&ugod=${semester.year}&semestr=${semester.number}"

/** GET-запрос к API вуза, возвращает тело ответа. */
suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Accept", "application/json")
        check(connection.responseCode == 200) { "Сайт вуза ответил ${connection.responseCode}" }
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
