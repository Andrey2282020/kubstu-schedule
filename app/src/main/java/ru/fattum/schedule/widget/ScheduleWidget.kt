package ru.fattum.schedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.action.ActionParameters
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.fattum.schedule.MainActivity
import ru.fattum.schedule.R
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.groupSimilar
import ru.fattum.schedule.core.shortName
import ru.fattum.schedule.ui.lessonTypeShort
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.fetchedAtInstant
import ru.fattum.schedule.core.fitCount
import ru.fattum.schedule.core.widgetStartDate
import ru.fattum.schedule.data.AppDatabase
import ru.fattum.schedule.data.AttendanceRepository
import ru.fattum.schedule.data.ScheduleRepository
import ru.fattum.schedule.data.syncSchedule

// Свои цвета: на оболочках вроде HyperOS цвета системной темы для виджетов недоступны
private val textPrimary = ColorProvider(day = Color(0xFF191C1A), night = Color(0xFFE1E3DF))
private val textSecondary = ColorProvider(day = Color(0xFF5E636B), night = Color(0xFFA9ADB5))
private fun typeColor(type: String) = when {
    type.startsWith("лек", ignoreCase = true) -> ColorProvider(day = Color(0xFF3A67B5), night = Color(0xFF8CB0F0))
    type.startsWith("практ", ignoreCase = true) -> ColorProvider(day = Color(0xFF1F7F55), night = Color(0xFF6FD3A2))
    type.startsWith("лаб", ignoreCase = true) -> ColorProvider(day = Color(0xFFB8650F), night = Color(0xFFF2B067))
    else -> ColorProvider(day = Color(0xFF5E636B), night = Color(0xFFA9ADB5))
}

private val accent = ColorProvider(day = Color(0xFF1B7A4B), night = Color(0xFF7BD6A3))

// Высоты строк в dp, по ним считается, сколько строк помещается в виджет
private const val HEADER_HEIGHT = 24
private const val LESSON_HEIGHT = 36
private const val LINE_HEIGHT = 14
private const val EMPTY_HEIGHT = 22
private const val MORE_HEIGHT = 20
private const val TOP_BAR_HEIGHT = 32
private const val PADDING = 20

private sealed class Entry(val height: Int) {
    class Header(val title: String) : Entry(HEADER_HEIGHT)
    class Lesson(val items: List<DayItem>) : Entry(LESSON_HEIGHT + LINE_HEIGHT * (items.size - 1)) {
        val item: DayItem get() = items.first()
    }
    object Empty : Entry(EMPTY_HEIGHT)
}

private class WidgetData(val entries: List<Entry>, val updated: String)

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale("ru"))
private val updatedFormat = DateTimeFormatter.ofPattern("dd.MM HH:mm")

private fun dayTitle(date: LocalDate, today: LocalDate): String {
    val prefix = when (date) {
        today -> "Сегодня"
        today.plusDays(1) -> "Завтра"
        today.plusDays(2) -> "Послезавтра"
        else -> date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale("ru"))
            .replaceFirstChar { it.uppercase() }
    }
    return "$prefix, ${date.format(dayFormat)}"
}

private suspend fun loadWidgetData(context: Context): WidgetData? {
    val schedule = ScheduleRepository(context).cached() ?: return null
    val attendance = AttendanceRepository(AppDatabase.get(context).dao())
    val now = LocalDateTime.now()
    val first = schedule.widgetStartDate(now)
    val entries = buildList {
        listOf(first, first.plusDays(1)).forEach { date ->
            add(Entry.Header(dayTitle(date, now.toLocalDate())))
            val items = dayItems(schedule, attendance.observeDay(date).first(), date, now)
            if (items.isEmpty()) add(Entry.Empty) else groupSimilar(items).forEach { add(Entry.Lesson(it)) }
        }
    }
    val updated = schedule.fetchedAtInstant.atZone(ZoneId.systemDefault()).format(updatedFormat)
    return WidgetData(entries, updated)
}

class ScheduleWidget : GlanceAppWidget() {
    // Exact: виджет получает свой реальный размер и сам решает, сколько строк показать
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetData(context)
        provideContent { WidgetContent(data) }
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch { scheduleNextWidgetUpdate(app) }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelWidgetUpdate(context.applicationContext)
    }
}

@Composable
private fun WidgetContent(data: WidgetData?) {
    val available = LocalSize.current.height.value.toInt() - PADDING - TOP_BAR_HEIGHT
    // Нажатие в любом месте виджета открывает приложение
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .padding(10.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text("Расписание", style = TextStyle(color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (data != null) {
                    Text("обновлено ${data.updated}", style = TextStyle(color = textSecondary, fontSize = 10.sp), maxLines = 1)
                }
            }
            Box(
                GlanceModifier.width(40.dp).padding(vertical = 2.dp).clickable(actionRunCallback<RefreshAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Text("↻", style = TextStyle(color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold))
            }
        }
        if (data == null) {
            Text(
                "Откройте приложение, чтобы загрузить расписание",
                modifier = GlanceModifier.padding(top = 8.dp),
                style = TextStyle(color = textSecondary, fontSize = 13.sp),
            )
            return@Column
        }

        val entries = data.entries
        var count = fitCount(entries.map { it.height }, available)
        if (count < entries.size) count = fitCount(entries.map { it.height }, available - MORE_HEIGHT)
        var shown = entries.take(count)
        while (shown.lastOrNull() is Entry.Header) shown = shown.dropLast(1) // заголовок без пар не нужен
        val hidden = entries.drop(shown.size).count { it is Entry.Lesson }

        shown.forEach { entry ->
            when (entry) {
                is Entry.Header -> Text(
                    entry.title,
                    modifier = GlanceModifier.padding(top = 4.dp),
                    style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                is Entry.Empty -> Text("Пар нет", style = TextStyle(color = textSecondary, fontSize = 13.sp))
                is Entry.Lesson -> LessonRow(entry.items)
            }
        }
        if (hidden > 0) {
            Text("и ещё $hidden", style = TextStyle(color = textSecondary, fontSize = 11.sp))
        }
    }
}

@Composable
private fun LessonRow(items: List<DayItem>) {
    val item = items.first()
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            item.timeStart,
            modifier = GlanceModifier.width(44.dp),
            style = TextStyle(color = if (item.current) accent else textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Column(GlanceModifier.defaultWeight()) {
            Text(item.subject, style = TextStyle(color = textPrimary, fontSize = 13.sp), maxLines = 1)
            // Тип пары цветным ярлыком слева, преподаватель сокращён до «Фамилия И.О.»
            items.forEach {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lessonTypeShort(it.type),
                        modifier = GlanceModifier.width(34.dp),
                        style = TextStyle(color = typeColor(it.type), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        "${it.room} · ${shortName(it.teacher)}",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = textSecondary, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Кнопка ↻: загружает расписание с сервера и перерисовывает виджет. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        syncSchedule(context)
        refreshWidgets(context)
    }
}
