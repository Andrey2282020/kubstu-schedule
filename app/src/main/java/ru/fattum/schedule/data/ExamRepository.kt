package ru.fattum.schedule.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ApiExamResponse
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.apiToExams

class ExamRepository(private val context: Context) {
    private val file = File(context.filesDir, "exams.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun cached(): ExamList? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<ExamList>(file.readText()) }.getOrNull()
    }

    /** Экзамены текущего семестра из API вуза. Кэш заменяется только после успешного разбора. */
    suspend fun refresh(): Result<ExamList> = runCatching {
        val group = currentGroup(context)
        val semester = currentSemester(context)
        val response = json.decodeFromString<ApiExamResponse>(fetchText(timetableUrl("exam", group, semester)))
        check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
        val exams = apiToExams(group, semester, response.data, nowIso())
        withContext(Dispatchers.IO) {
            val temporary = File(file.path + ".tmp")
            temporary.writeText(json.encodeToString(ExamList.serializer(), exams))
            check(temporary.renameTo(file)) { "Не удалось сохранить кэш" }
        }
        exams
    }
}
