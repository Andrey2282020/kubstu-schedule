package ru.fattum.schedule.core

/** Четыре связанных поля: последний = первый + (количество - 1) * интервал. */
enum class AlarmField { FIRST, COUNT, INTERVAL, LAST }

const val MAX_ALARMS = 20
const val MAX_INTERVAL = 720

/**
 * Результат подсчёта. [derived] поле, которое посчитано по остальным (или null, если данных мало),
 * [error] понятное сообщение, если значения не сходятся, [times] время будильников в минутах от полуночи.
 */
data class AlarmSolution(
    val derived: AlarmField?,
    val first: Int?,
    val count: Int?,
    val interval: Int?,
    val last: Int?,
    val error: String?,
    val times: List<Int>?,
)

/** «7:30», «07.30», «730», «0730» в минуты от полуночи. */
fun parseTime(text: String): Int? {
    val t = text.trim()
    val match = Regex("""^(\d{1,2})[:. ](\d{2})$""").matchEntire(t)
    val (h, m) = when {
        match != null -> match.groupValues[1].toInt() to match.groupValues[2].toInt()
        Regex("""^\d{3,4}$""").matches(t) -> t.dropLast(2).toInt() to t.takeLast(2).toInt()
        else -> return null
    }
    return if (h in 0..23 && m in 0..59) h * 60 + m else null
}

fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

/**
 * Если известны три поля из четырёх, четвёртое вычисляется. Если заполнены все четыре,
 * пересчитывается то, которое меняли раньше всех ([editOrder]: от старых правок к новым).
 */
fun solveAlarms(first: Int?, count: Int?, interval: Int?, last: Int?, editOrder: List<AlarmField>): AlarmSolution {
    val values = mapOf(AlarmField.FIRST to first, AlarmField.COUNT to count, AlarmField.INTERVAL to interval, AlarmField.LAST to last)
    val missing = values.filterValues { it == null }.keys
    val derived = when (missing.size) {
        0 -> AlarmField.entries.minBy { editOrder.indexOf(it) }
        1 -> missing.single()
        else -> null
    }
    fun result(f: Int?, c: Int?, i: Int?, l: Int?, error: String? = null): AlarmSolution {
        val ready = error == null && f != null && c != null && (c == 1 || i != null)
        val times = if (ready) List(c!!) { f!! + it * (i ?: 0) } else null
        val tooLate = times != null && times.last() > 24 * 60 - 1
        return AlarmSolution(
            derived, f, c, i, l,
            error ?: if (tooLate) "Последний будильник выходит за полночь" else null,
            if (tooLate) null else times,
        )
    }
    fun fail(message: String) = result(first, count, interval, last, message)

    if (derived == null) return result(first, count, interval, last)
    if (count != null && count !in 1..MAX_ALARMS && derived != AlarmField.COUNT) return fail("Количество: от 1 до $MAX_ALARMS")
    if (interval != null && interval !in 1..MAX_INTERVAL && derived != AlarmField.INTERVAL && count != 1) {
        return fail("Интервал: от 1 до $MAX_INTERVAL минут")
    }
    val single = count == 1 && derived != AlarmField.COUNT

    return when (derived) {
        AlarmField.LAST -> {
            val l = if (single) first!! else first!! + (count!! - 1) * interval!!
            result(first, count, interval, l)
        }
        AlarmField.FIRST -> {
            val f = if (single) last!! else last!! - (count!! - 1) * interval!!
            if (f < 0) fail("Первый будильник получается раньше 00:00") else result(f, count, interval, last)
        }
        AlarmField.COUNT -> {
            val diff = last!! - first!!
            when {
                diff < 0 -> fail("Последний будильник раньше первого")
                diff == 0 -> result(first, 1, interval, last)
                diff % interval!! != 0 -> fail("$diff мин между первым и последним не делятся на интервал $interval")
                diff / interval + 1 > MAX_ALARMS -> fail("Получается больше $MAX_ALARMS будильников")
                else -> result(first, diff / interval + 1, interval, last)
            }
        }
        AlarmField.INTERVAL -> {
            val diff = last!! - first!!
            when {
                single -> if (diff == 0) result(first, 1, null, last) else fail("Один будильник: первое и последнее время совпадают")
                diff <= 0 -> fail("Последний будильник должен быть позже первого")
                diff % (count!! - 1) != 0 -> fail("$diff мин нельзя поровну разделить на ${count - 1} промежутков")
                diff / (count - 1) > MAX_INTERVAL -> fail("Интервал: от 1 до $MAX_INTERVAL минут")
                else -> result(first, count, diff / (count - 1), last)
            }
        }
    }
}
