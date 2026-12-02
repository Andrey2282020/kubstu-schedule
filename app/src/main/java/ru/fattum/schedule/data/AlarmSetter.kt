package ru.fattum.schedule.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.AlarmClock
import kotlinx.coroutines.delay
import ru.fattum.schedule.core.formatTime

/**
 * Ставит будильники в системном приложении «Часы». Каждый срабатывает один раз
 * в ближайшее такое время (сегодня, если оно ещё не прошло, иначе завтра).
 */
suspend fun setAlarms(activity: Activity, minutes: List<Int>): String {
    var done = 0
    try {
        for (m in minutes) {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, m / 60)
                .putExtra(AlarmClock.EXTRA_MINUTES, m % 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Пара")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            activity.startActivity(intent)
            done++
            delay(400) // системные Часы не любят слишком частые запросы
        }
    } catch (_: ActivityNotFoundException) {
        return "Не найдено приложение «Часы». Поставлено: $done из ${minutes.size}"
    } catch (e: SecurityException) {
        return "Нет разрешения ставить будильники. Поставлено: $done из ${minutes.size}"
    }
    return "Поставлено будильников: $done (${formatTime(minutes.first())}–${formatTime(minutes.last())})"
}
