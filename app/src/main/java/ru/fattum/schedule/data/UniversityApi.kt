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
/** Группа, данные которой лежат в файлах без суффикса (так хранились до выбора группы). */
const val LEGACY_GROUP = "25-КБ-ИБ4"

private const val PREFS = "university"

/**
 * Выбранная группа или null, если приложение запущено впервые. Если приложение уже использовалось
 * до появления выбора группы (есть старая база или кэш), остаётся прежняя группа без вопросов.
 */
fun savedGroup(context: Context): String? {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    prefs.getString("group", null)?.let { return it }
    if (!prefs.getBoolean("legacy_checked", false)) {
        prefs.edit().putBoolean("legacy_checked", true).commit()
        val existing = context.getDatabasePath("schedule.db").exists() || java.io.File(context.filesDir, "schedule.json").exists()
        if (existing) {
            prefs.edit().putString("group", LEGACY_GROUP).commit()
            return LEGACY_GROUP
        }
    }
    return null
}

/** Группа для имён файлов и запросов; до выбора группы это прежняя группа (ничего не загружается). */
fun currentGroup(context: Context): String = savedGroup(context) ?: LEGACY_GROUP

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
suspend fun fetchText(url: String, accept: String = "application/json"): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Accept", accept)
        check(connection.responseCode == 200) { "Сайт вуза ответил ${connection.responseCode}" }
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

/** Для группы по умолчанию имена файлов прежние (там лежат уже накопленные данные), для остальных с суффиксом. */
fun groupSuffix(group: String): String =
    if (group == LEGACY_GROUP) "" else "_" + group.hashCode().toUInt().toString(16)

fun groupFile(context: Context, base: String, extension: String): java.io.File =
    java.io.File(context.filesDir, base + groupSuffix(currentGroup(context)) + extension)

/** Сохраняет выбранную группу. Кэш и база у каждой группы свои, поэтому смена ничего не стирает. */
fun saveGroup(context: Context, group: String) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString("group", group).remove("semester_year").remove("semester_number").commit()
}

private val checkJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

/** Есть ли у группы расписание в API вуза (в одном из ближайших семестров). */
suspend fun groupExists(group: String): Result<Boolean> = runCatching {
    ru.fattum.schedule.core.semesterCandidates(LocalDate.now()).any { semester ->
        val response = checkJson.decodeFromString<ru.fattum.schedule.core.ApiResponse>(fetchText(timetableUrl("ofo", group, semester)))
        check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
        response.data.isNotEmpty()
    }
}

private const val GROUPS_PAGE = "https://elkaf.kubstu.ru/timetable/default/time-table-student-ofo"
private const val GROUPS_MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000

/** Список групп вуза. Берётся со страницы расписания и кэшируется на две недели. */
suspend fun loadGroups(context: Context): List<String> = withContext(Dispatchers.IO) {
    val file = java.io.File(context.filesDir, "groups.txt")
    val cached = runCatching { file.readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList())
    val fresh = cached.isNotEmpty() && System.currentTimeMillis() - file.lastModified() < GROUPS_MAX_AGE_MS
    if (fresh) return@withContext cached
    runCatching { ru.fattum.schedule.core.parseGroups(fetchText(GROUPS_PAGE, accept = "text/html")) }
        .getOrDefault(emptyList())
        .also { if (it.isNotEmpty()) file.writeText(it.joinToString("\n")) }
        .ifEmpty { cached }
}
