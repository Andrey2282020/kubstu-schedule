package ru.fattum.schedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.dayItems
import ru.fattum.schedule.core.widgetStartDate
import ru.fattum.schedule.data.AppDatabase
import ru.fattum.schedule.data.AttendanceRepository
import ru.fattum.schedule.data.ScheduleRepository

private val DATE_KEY = ActionParameters.Key<String>("date")
private val NUMBER_KEY = ActionParameters.Key<Int>("number")
private val TEACHER_KEY = ActionParameters.Key<String>("teacher")
private val STATUS_KEY = ActionParameters.Key<String>("status")

private class WidgetDay(val title: String, val items: List<DayItem>)

private class WidgetData(val days: List<WidgetDay>, val today: LocalDate)

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale("ru"))

private fun dayTitle(date: LocalDate, today: LocalDate): String {
    val prefix = when (date) {
        today -> "Сегодня"
        today.plusDays(1) -> "Завтра"
        today.plusDays(2) -> "Послезавтра"
        else -> date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale("ru")).replaceFirstChar { it.uppercase() }
    }
    return "$prefix, ${date.format(dayFormat)}"
}

private suspend fun loadWidgetData(context: Context): WidgetData? {
    val schedule = ScheduleRepository(context).cached() ?: return null
    val attendance = AttendanceRepository(AppDatabase.get(context).dao())
    val now = LocalDateTime.now()
    val first = schedule.widgetStartDate(now)
    val days = listOf(first, first.plusDays(1)).map { date ->
        WidgetDay(dayTitle(date, now.toLocalDate()), dayItems(schedule, attendance.observeDay(date).first(), date, now))
    }
    return WidgetData(days, now.toLocalDate())
}

class ScheduleWidget : GlanceAppWidget() {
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
}

@Composable
private fun WidgetContent(data: WidgetData?) {
    GlanceTheme {
        if (data == null) {
            Box(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).padding(12.dp)) {
                Text(
                    "Откройте приложение, чтобы загрузить расписание",
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp),
                )
            }
            return@GlanceTheme
        }
        LazyColumn(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).padding(8.dp)) {
            data.days.forEach { day ->
                item {
                    Text(
                        day.title,
                        modifier = GlanceModifier.padding(top = 4.dp, bottom = 2.dp),
                        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    )
                }
                if (day.items.isEmpty()) {
                    item {
                        Text("Пар нет", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp))
                    }
                } else {
                    items(day.items) { LessonRow(it, data.today) }
                }
            }
        }
    }
}

@Composable
private fun LessonRow(item: DayItem, today: LocalDate) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${item.number}. ${item.timeStart} ${item.subject} · ${item.room}",
            modifier = GlanceModifier.defaultWeight(),
            maxLines = 2,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp),
        )
        // Отмечаться можно у начавшихся пар сегодняшнего дня
        if (item.date == today && item.started) {
            when (item.status) {
                Attendance.EXCUSED -> Tag("уваж.")
                Attendance.CANCELLED -> Tag("отмена")
                else -> Unit
            }
            MarkButton(item, Attendance.PRESENT, "✓")
            MarkButton(item, Attendance.ABSENT, "✗")
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
}

@Composable
private fun MarkButton(item: DayItem, status: Attendance, symbol: String) {
    val selected = item.status == status
    Text(
        symbol,
        modifier = GlanceModifier
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clickable(
                actionRunCallback<MarkAction>(
                    actionParametersOf(
                        DATE_KEY to item.date.toString(),
                        NUMBER_KEY to item.number,
                        TEACHER_KEY to item.teacher,
                        STATUS_KEY to status.name,
                    )
                )
            ),
        style = TextStyle(
            color = if (selected) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
            fontSize = 18.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        ),
    )
}

/** Нажатие «✓» или «✗»: повторное нажатие на выбранное снимает отметку. */
class MarkAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val date = LocalDate.parse(parameters[DATE_KEY] ?: return)
        val number = parameters[NUMBER_KEY] ?: return
        val teacher = parameters[TEACHER_KEY] ?: return
        val status = Attendance.valueOf(parameters[STATUS_KEY] ?: return)

        val schedule = ScheduleRepository(context).cached()
        val attendance = AttendanceRepository(AppDatabase.get(context).dao())
        val item = dayItems(schedule, attendance.observeDay(date).first(), date, LocalDateTime.now())
            .firstOrNull { it.number == number && it.teacher == teacher } ?: return
        attendance.setStatus(item, if (item.status == status) Attendance.NONE else status)
        ScheduleWidget().update(context, glanceId)
    }
}
