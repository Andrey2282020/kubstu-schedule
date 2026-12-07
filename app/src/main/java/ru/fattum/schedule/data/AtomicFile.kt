package ru.fattum.schedule.data

import java.io.File

private val writeLock = Any()

/**
 * Записывает файл целиком: сначала во временный файл с уникальным именем, затем переименованием.
 * Блокировка нужна, чтобы обновление из приложения и из виджета не писали в кэш одновременно.
 */
fun writeAtomically(target: File, text: String) = synchronized(writeLock) {
    val temporary = File.createTempFile(target.name, ".part", target.parentFile)
    try {
        temporary.writeText(text)
        check(temporary.renameTo(target)) { "Не удалось сохранить кэш" }
    } finally {
        temporary.delete()
    }
}
