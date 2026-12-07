package ru.fattum.schedule.core

/**
 * Как соединить отметку на телефоне с отметкой из файла: свои данные не затираются,
 * из файла берётся только то, чего на телефоне ещё нет.
 */
fun mergeMarks(
    localStatus: Attendance,
    localNote: String,
    backupStatus: Attendance,
    backupNote: String,
): Pair<Attendance, String> = Pair(
    if (localStatus == Attendance.NONE) backupStatus else localStatus,
    if (localNote.isBlank()) backupNote else localNote,
)

/** Годится ли строка пары из файла копии: дата, номер и время разбираются, начало раньше конца. */
fun isValidBackupLesson(date: String, number: Int, timeStart: String, timeEnd: String): Boolean = runCatching {
    java.time.LocalDate.parse(date)
    val start = java.time.LocalTime.parse(timeStart)
    val end = java.time.LocalTime.parse(timeEnd)
    number in 1..20 && start.isBefore(end)
}.getOrDefault(false)

/** Сколько первых элементов с высотами [heights] помещается в [available] (одна единица измерения). */
fun fitCount(heights: List<Int>, available: Int): Int {
    var sum = 0
    var count = 0
    for (height in heights) {
        if (sum + height > available) break
        sum += height
        count++
    }
    return count
}
