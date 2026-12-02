package ru.fattum.schedule.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.fattum.schedule.core.Schedule

const val SCHEDULE_URL = "https://fattum.ru/schedule/?json"

class ScheduleRepository(context: Context) {
    private val file = File(context.filesDir, "schedule.json")
    private val json = Json { ignoreUnknownKeys = true }

    /** Последнее успешно загруженное расписание или null, если кэша нет или он повреждён. */
    suspend fun cached(): Schedule? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<Schedule>(file.readText()) }.getOrNull()
    }

    /** Скачивает расписание. Кэш заменяется только после успешного разбора. */
    suspend fun refresh(): Result<Schedule> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(SCHEDULE_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                check(connection.responseCode == 200) { "Сервер ответил ${connection.responseCode}" }
                val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val schedule = json.decodeFromString<Schedule>(text)
                val temporary = File(file.path + ".tmp")
                temporary.writeText(text)
                check(temporary.renameTo(file)) { "Не удалось сохранить кэш" }
                schedule
            } finally {
                connection.disconnect()
            }
        }
    }
}
