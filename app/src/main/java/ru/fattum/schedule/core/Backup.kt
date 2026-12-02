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
