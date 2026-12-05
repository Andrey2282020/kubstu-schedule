package ru.fattum.schedule.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.fattum.schedule.widget.refreshWidgets

private const val EXTRA_ID = "id"
private const val EXTRA_TITLE = "title"
private const val EXTRA_TEXT = "text"

/** Ставит и снимает будильники, по которым показываются напоминания. */
class ReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun intent(id: Long) = Intent(context, ReminderReceiver::class.java)

    fun schedule(reminder: ReminderEntity) {
        if (reminder.triggerAt <= System.currentTimeMillis()) return
        val intent = intent(reminder.id)
            .putExtra(EXTRA_ID, reminder.id)
            .putExtra(EXTRA_TITLE, "${reminder.subject}, ${reminder.timeStart}")
            .putExtra(EXTRA_TEXT, reminder.text)
        val pending = PendingIntent.getBroadcast(
            context, reminder.id.toInt(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
                return
            }
        } catch (_: SecurityException) {
            // нет права на точные будильники: ставим неточный
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
    }

    fun cancel(id: Long) {
        val pending = PendingIntent.getBroadcast(
            context, id.toInt(), intent(id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    /** После перезагрузки телефона будильники пропадают: ставим заново. */
    suspend fun rescheduleAll(dao: AppDao) {
        dao.futureReminders(System.currentTimeMillis()).forEach { schedule(it) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val text = intent.getStringExtra(EXTRA_TEXT) ?: return
        val id = intent.getLongExtra(EXTRA_ID, 0).toInt()
        Notifications.show(context, id, title, text)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler(context.applicationContext)
                    .rescheduleAll(AppDatabase.get(context).dao())
                refreshWidgets(context.applicationContext)
                scheduleNextAttendancePrompt(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
