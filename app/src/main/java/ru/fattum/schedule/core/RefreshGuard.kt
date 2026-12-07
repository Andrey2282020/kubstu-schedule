package ru.fattum.schedule.core

import java.io.IOException
import java.time.LocalDate

/** Что делать с только что полученным расписанием. */
sealed interface RefreshDecision {
    /** Заменить сохранённое. */
    data object Accept : RefreshDecision

    /** Оставить сохранённое без ошибки: новое пока рано показывать. */
    data object KeepSaved : RefreshDecision

    /** Оставить сохранённое и сообщить о причине. */
    data class Reject(val reason: String) : RefreshDecision
}

/**
 * Защита сохранённого расписания (и истории, которая из него замораживается) от странных ответов API:
 * расписание прошлого семестра, обрезанный ответ, будущий семестр, пока идёт текущий.
 */
fun decideRefresh(saved: Schedule?, fresh: Schedule, today: LocalDate): RefreshDecision {
    if (saved == null) return RefreshDecision.Accept
    if (fresh.semesterStarts < saved.semesterStarts) {
        return RefreshDecision.Reject("Вуз вернул расписание прошлого семестра, оставлено сохранённое")
    }
    if (fresh.semesterStarts == saved.semesterStarts && fresh.semesterEnds < saved.semesterEnds) {
        return RefreshDecision.Reject("Вуз вернул неполное расписание (семестр стал короче), оставлено сохранённое")
    }
    if (fresh.semesterStarts > today && saved.semesterStarts <= today && saved.semesterEnds >= today) {
        return RefreshDecision.KeepSaved
    }
    return RefreshDecision.Accept
}

/**
 * Перебирает семестры по порядку и возвращает первый непустой результат [load] (null означает «пусто»).
 * Сбой сети прерывает перебор сразу. Ошибка данных одного семестра не мешает проверить следующий,
 * но если ничего не найдено, а ошибки были, бросается первая из них.
 */
inline fun <T : Any> firstSuccessful(candidates: List<SemesterId>, load: (SemesterId) -> T?): T? {
    var firstError: Exception? = null
    for (semester in candidates) {
        try {
            load(semester)?.let { return it }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            if (firstError == null) firstError = e
        }
    }
    firstError?.let { throw it }
    return null
}
