package ru.fattum.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.updateAll
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.nextWidgetChange
import ru.fattum.schedule.data.ScheduleRepository

private const val ALARM_REQUEST = Int.MAX_VALUE

/** Перерисовывает виджеты и ставит будильник на ближайшее изменение. */
suspend fun refreshWidgets(context: Context) {
    ScheduleWidget().updateAll(context)
    scheduleNextWidgetUpdate(context)
}

private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
    context, ALARM_REQUEST, Intent(context, WidgetAlarmReceiver::class.java),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** Снимает будильник, когда с экрана убран последний виджет. */
fun cancelWidgetUpdate(context: Context) {
    context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
}

suspend fun scheduleNextWidgetUpdate(context: Context) {
    // Виджетов нет: цепочку будильников не продолжаем
    val manager = android.appwidget.AppWidgetManager.getInstance(context)
    if (manager.getAppWidgetIds(android.content.ComponentName(context, ScheduleWidgetReceiver::class.java)).isEmpty()) {
        cancelWidgetUpdate(context)
        return
    }
    val schedule = ScheduleRepository(context).cached() ?: return
    val next = schedule.nextWidgetChange(LocalDateTime.now())
    val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    val pending = alarmIntent(context)
    val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    try {
        if (exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
            return
        }
    } catch (_: SecurityException) {
        // нет права на точные будильники
    }
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
}

class WidgetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshWidgets(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
