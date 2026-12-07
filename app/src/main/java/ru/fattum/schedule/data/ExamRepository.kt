package ru.fattum.schedule.data

import android.content.Context
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ApiExamResponse
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.apiToExams
import ru.fattum.schedule.core.semesterCandidates

class ExamRepository(private val context: Context) {
    private val file = groupFile(context, "exams", ".json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun cached(): ExamList? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<ExamList>(file.readText()) }.getOrNull()
    }

    /**
     * Экзамены текущего и предыдущего семестров (сессия идёт после конца семестра, а новое
     * расписание может появиться раньше). Кэш заменяется только после успешного разбора.
     */
    suspend fun refresh(): Result<ExamList> = runCatching {
        val group = checkNotNull(savedGroup(context)) { "Группа не выбрана" }
        val semesters = semesterCandidates(LocalDate.now())
        val lists = semesters.map { semester ->
            val response = json.decodeFromString<ApiExamResponse>(fetchText(timetableUrl("exam", group, semester)))
            check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
            apiToExams(group, semester, response.data, nowIso())
        }
        val exams = lists.first().copy(exams = lists.flatMap { it.exams }.distinct().sortedWith(compareBy({ it.date }, { it.time })))
        withContext(Dispatchers.IO) {
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(ExamList.serializer(), exams))
            check(temporary.renameTo(file)) { "Не удалось сохранить кэш" }
        }
        exams
    }
}
