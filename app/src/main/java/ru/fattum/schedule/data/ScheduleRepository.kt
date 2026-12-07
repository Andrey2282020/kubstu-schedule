package ru.fattum.schedule.data

import android.content.Context
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ApiResponse
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.apiToSchedule
import ru.fattum.schedule.core.semesterCandidates
import ru.fattum.schedule.core.semesterStarts

class ScheduleRepository(private val context: Context) {
    private val file = groupFile(context, "schedule", ".json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Последнее успешно загруженное расписание или null, если кэша нет или он повреждён. */
    suspend fun cached(): Schedule? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<Schedule>(file.readText()) }.getOrNull()
    }

    /** Скачивает расписание из API вуза. Кэш заменяется только после успешного разбора. */
    suspend fun refresh(): Result<Schedule> = runCatching {
        val group = checkNotNull(savedGroup(context)) { "Группа не выбрана" }
        var found: Pair<Schedule, ru.fattum.schedule.core.SemesterId>? = null
        for (semester in semesterCandidates(LocalDate.now())) {
            val response = json.decodeFromString<ApiResponse>(fetchText(timetableUrl("ofo", group, semester)))
            check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
            val schedule = apiToSchedule(group, semester, response.data, nowIso())
            if (schedule != null) { found = schedule to semester; break }
        }
        val (schedule, semester) = checkNotNull(found) { "Для группы $group расписание не найдено" }
        // Если вуз вернул пустой ответ для нового семестра и данные только за прошлый, оставляем то, что уже сохранено
        val saved = cached()
        check(saved == null || schedule.semesterStarts >= saved.semesterStarts) {
            "Вуз вернул расписание прошлого семестра, оставлено сохранённое"
        }
        withContext(Dispatchers.IO) {
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(Schedule.serializer(), schedule))
            check(temporary.renameTo(file)) { "Не удалось сохранить кэш" }
        }
        saveSemester(context, semester)
        schedule
    }
}
