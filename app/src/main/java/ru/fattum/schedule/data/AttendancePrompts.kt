package ru.fattum.schedule.data

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.fattum.schedule.MainActivity
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.PromptTarget
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.nextPromptTime
import ru.fattum.schedule.core.promptNotificationId
import ru.fattum.schedule.core.promptTargets
import ru.fattum.schedule.widget.refreshWidgets

const val PREFS_NAME = "settings"
const val PREF_PROMPTS = "attendance_prompts"
private const val PREF_PROMPTED = "prompted_slots"
private const val ALARM_REQUEST = Int.MAX_VALUE - 1

fun promptsEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(PREF_PROMPTS, true)

private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
    context, ALARM_REQUEST, Intent(context, AttendancePromptReceiver::class.java),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

fun cancelAttendancePrompt(context: Context) {
    context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))
}

/** Ставит будильник на ближайший момент «через 5 минут после конца пары». Один будильник, перезаписывается. */
suspend fun scheduleNextAttendancePrompt(context: Context) {
    if (!promptsEnabled(context)) {
        cancelAttendancePrompt(context)
        return
    }
    val schedule = ScheduleRepository(context).cached() ?: return
    val next = schedule.nextPromptTime(LocalDateTime.now()) ?: return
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

/** Показывает уведомления по парам, которые закончились и остались без отметки. */
@SuppressLint("MissingPermission") // разрешение проверяется через areNotificationsEnabled
suspend fun postAttendancePrompts(context: Context) {
    if (!promptsEnabled(context)) return
    val schedule = ScheduleRepository(context).cached() ?: return
    val repository = AttendanceRepository(AppDatabase.get(context).dao())
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val items = dayItems(schedule, repository.observeDay(today).first(), today, now)
    val targets = promptTargets(items, repository.observeAll().first(), now)

    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val already = prefs.getStringSet(PREF_PROMPTED, emptySet()).orEmpty()
    val fresh = targets.filter { it.key !in already }
    val manager = NotificationManagerCompat.from(context)
    if (fresh.isNotEmpty() && manager.areNotificationsEnabled()) {
        Notifications.ensureChannel(context)
        fresh.forEach { manager.notify(promptNotificationId(it.date, it.number), buildPrompt(context, it)) }
    }
    // Помним только вчера и сегодня, чтобы набор не рос
    val keep = (already + fresh.map { it.key }).filter {
        runCatching { LocalDate.parse(it.substringBefore('|')) >= today.minusDays(1) }.getOrDefault(false)
    }.toSet()
    prefs.edit().putStringSet(PREF_PROMPTED, keep).apply()
}

private fun buildPrompt(context: Context, target: PromptTarget): android.app.Notification {
    val first = target.candidates.first()
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val own = target.own
    val title = "Пара закончилась: ${own?.first()?.subject ?: first.subject}"
    val text = if (own != null) {
        "${own[0].timeStart}–${own[0].timeEnd} · ${own.joinToString(" / ") { it.teacher }}. Отметить посещение?"
    } else {
        "${first.timeStart}–${first.timeEnd} · подгруппы: ${target.candidates.joinToString(" / ") { it.teacher }}. Откройте приложение, чтобы отметить."
    }
    val builder = NotificationCompat.Builder(context, Notifications.ATTENDANCE_CHANNEL)
        .setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(open)
        .setAutoCancel(true)
        .setTimeoutAfter(3 * 60 * 60 * 1000L)
    if (own != null) {
        builder.addAction(0, "Был", actionIntent(context, target, own[0], Attendance.PRESENT))
        builder.addAction(0, "Не был", actionIntent(context, target, own[0], Attendance.ABSENT))
    }
    return builder.build()
}

private fun actionIntent(context: Context, target: PromptTarget, item: DayItem, status: Attendance): PendingIntent {
    val intent = Intent(context, AttendanceActionReceiver::class.java)
        .putExtra("date", item.date.toString())
        .putExtra("number", item.number)
        .putExtra("subject", item.subject)
        .putExtra("type", item.type)
        .putExtra("status", status.name)
    return PendingIntent.getBroadcast(
        context, "${target.key}|${status.name}".hashCode(), intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Срабатывает через 5 минут после конца пары. */
class AttendancePromptReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                try {
                    postAttendancePrompts(app)
                } finally {
                    // Следующее уведомление планируется, даже если показать это не удалось
                    scheduleNextAttendancePrompt(app)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Нажатие «Был» или «Не был» в уведомлении. */
class AttendanceActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val date = intent.getStringExtra("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val number = intent.getIntExtra("number", -1)
        val subject = intent.getStringExtra("subject") ?: return
        val type = intent.getStringExtra("type") ?: return
        val status = runCatching { Attendance.valueOf(intent.getStringExtra("status").orEmpty()) }.getOrNull() ?: return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = AttendanceRepository(AppDatabase.get(app).dao())
                val schedule = ScheduleRepository(app).cached()
                val item = dayItems(schedule, repository.observeDay(date).first(), date, LocalDateTime.now())
                    .filter { it.number == number && it.subject == subject && it.type == type }
                // Пара у нескольких преподавателей отмечается целиком
                item.forEach { repository.setStatus(it, status) }
                if (item.isNotEmpty()) refreshWidgets(app)
                NotificationManagerCompat.from(app).cancel(promptNotificationId(date, number))
            } finally {
                pending.finish()
            }
        }
    }
}
