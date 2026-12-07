package ru.fattum.schedule.data

import android.content.Context
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ApiResponse
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.apiToSchedule
import ru.fattum.schedule.core.semesterCandidates
import ru.fattum.schedule.core.RefreshDecision
import ru.fattum.schedule.core.decideRefresh
import ru.fattum.schedule.core.firstSuccessful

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
        val today = LocalDate.now()
        val found = firstSuccessful(semesterCandidates(today)) { semester ->
            val response = json.decodeFromString<ApiResponse>(fetchText(timetableUrl("ofo", group, semester)))
            check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
            apiToSchedule(group, semester, response.data, nowIso())?.let { it to semester }
        }
        val (schedule, _) = checkNotNull(found) { "Для группы $group расписание не найдено" }
        val saved = cached()
        when (val decision = decideRefresh(saved, schedule, today)) {
            RefreshDecision.Accept -> Unit
            RefreshDecision.KeepSaved -> return@runCatching checkNotNull(saved)
            is RefreshDecision.Reject -> error(decision.reason)
        }
        withContext(Dispatchers.IO) { writeAtomically(file, json.encodeToString(Schedule.serializer(), schedule)) }
        schedule
    }
}
