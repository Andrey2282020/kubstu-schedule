package ru.fattum.schedule.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.ExamList

const val EXAMS_URL = "https://fattum.ru/schedule/?exams"

class ExamRepository(context: Context) {
    private val file = File(context.filesDir, "exams.json")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun cached(): ExamList? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<ExamList>(file.readText()) }.getOrNull()
    }

    /** Кэш заменяется только после успешного разбора. */
    suspend fun refresh(): Result<ExamList> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(EXAMS_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                check(connection.responseCode == 200) { "Сервер ответил ${connection.responseCode}" }
                val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val exams = json.decodeFromString<ExamList>(text)
                val temporary = File(file.path + ".tmp")
                temporary.writeText(text)
                check(temporary.renameTo(file)) { "Не удалось сохранить кэш" }
                exams
            } finally {
                connection.disconnect()
            }
        }
    }
}
