package ru.fattum.schedule.data

import android.content.Context
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ApiExamResponse
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.apiToExams
import ru.fattum.schedule.core.chooseExams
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
        val group = checkNotNull(savedGroup(context)) { "Группа не выбрана" }ч
        val semesters = semesterCandidates(LocalDate.now())
        var firstError: Exception? = null
        val lists = semesters.mapNotNull { semester ->
            try {
                val response = json.decodeFromString<ApiExamResponse>(fetchText(timetableUrl("exam", group, semester)))
                check(response.isok) { response.errorMessage ?: "API вуза вернуло ошибку" }
                apiToExams(group, semester, response.data, nowIso())
            } catch (e: java.io.IOException) {
                throw e
            } catch (e: Exception) {
                if (firstError == null) firstError = e
                null
            }
        }
        // Ошибка одного семестра не мешает показать другой; если не загрузился ни один, это ошибка
        if (lists.isEmpty()) throw (firstError ?: IllegalStateException("Экзамены не загрузились"))
        val merged = lists.first().copy(exams = lists.flatMap { it.exams }.distinct().sortedWith(compareBy({ it.date }, { it.time })))
        val exams = chooseExams(cached(), merged)
        if (exams === merged) {
            withContext(Dispatchers.IO) { writeAtomically(file, json.encodeToString(ExamList.serializer(), exams)) }
        }
        exams
    }
}
