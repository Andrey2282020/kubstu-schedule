package ru.fattum.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import ru.fattum.schedule.UiState
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayEntry
import ru.fattum.schedule.core.chooseTeacher
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.REMINDER_OFFSETS
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.fetchedAtInstant
import ru.fattum.schedule.core.isOddWeek
import ru.fattum.schedule.core.lessonsOn
import ru.fattum.schedule.core.semesterEnds
import ru.fattum.schedule.core.semesterStarts
import ru.fattum.schedule.core.offsetLabel
import ru.fattum.schedule.core.triggerAtMillis

// Страницы пролистывания: по 5000 дней в обе стороны от сегодняшней даты
private const val CENTER_PAGE = 5000
private const val PAGE_COUNT = CENTER_PAGE * 2 + 1

private val shortFormat = DateTimeFormatter.ofPattern("d MMMM", Locale("ru"))
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayScreen(
    state: UiState,
    dayFlow: (LocalDate) -> Flow<List<DayEntry>>,
    onStatus: (DayItem, Attendance) -> Unit,
    onNote: (DayItem, String) -> Unit,
    onAddReminder: (DayItem, String, Int) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onNeedNotifications: () -> Unit,
    onDate: (LocalDate) -> Unit,
    onShift: (Long) -> Unit,
    onToday: () -> Unit,
    onMarkDay: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schedule = state.schedule
    val base = remember { LocalDate.now() }
    fun pageOf(date: LocalDate) = (CENTER_PAGE + ChronoUnit.DAYS.between(base, date)).toInt().coerceIn(0, PAGE_COUNT - 1)

    var editing by remember { mutableStateOf<Editing?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showMarkDay by remember { mutableStateOf(false) }
    var reminderFor by remember { mutableStateOf<DayItem?>(null) }
    reminderFor?.let { item ->
        ReminderDialog(
            defaultMinutes = state.defaultOffset,
            item = item,
            onSave = { text, minutes -> onAddReminder(item, text, minutes); reminderFor = null },
            onDismiss = { reminderFor = null },
        )
    }
    editing?.let { e ->
        NoteDialog(e.title, e.initial, onSave = { e.onSave(it); editing = null }, onDismiss = { editing = null })
    }
    if (showMarkDay) {
        AlertDialog(
            onDismissRequest = { showMarkDay = false },
            title = { Text("Отметить все пары дня?") },
            text = {
                Text(
                    "Все начавшиеся пары без отметки получат «Был». Если у пары несколько подгрупп, " +
                        "отметится только ваша, и только когда это понятно по прошлым отметкам.",
                )
            },
            confirmButton = { TextButton(onClick = { showMarkDay = false; onMarkDay() }) { Text("Отметить") } },
            dismissButton = { TextButton(onClick = { showMarkDay = false }) { Text("Отмена") } },
        )
    }
    if (showPicker) {
        DatePickerSheet(
            initial = state.date,
            onPick = { onDate(it); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }

    val pagerState = rememberPagerState(initialPage = pageOf(state.date)) { PAGE_COUNT }
    // Свайп меняет выбранную дату, а выбор даты (календарь, стрелки, «Сегодня») прокручивает страницы
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { onDate(base.plusDays((it - CENTER_PAGE).toLong())) }
    }
    LaunchedEffect(state.date) {
        val target = pageOf(state.date)
        if (pagerState.currentPage != target) pagerState.animateScrollToPage(target)
    }

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.date.format(dateFormat).replaceFirstChar { it.uppercase() } + " ▾",
                        modifier = Modifier.weight(1f).clickable { showPicker = true },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (state.date != LocalDate.now()) TextButton(onClick = onToday) { Text("Сегодня") }
                }
                if (schedule == null) {
                    Text(state.error ?: "Загрузка…", Modifier.padding(top = 16.dp))
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (schedule.isOddWeek(state.date)) "Нечётная неделя" else "Чётная неделя",
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            freshness(schedule),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.date <= LocalDate.now()) {
                            TextButton(onClick = { showMarkDay = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("✓ Все были", fontSize = 13.sp)
                            }
                        }
                    }
                    if (state.date > schedule.semesterEnds) {
                        Text("Семестр закончился ${schedule.semesterEnds.format(shortFormat)}", style = MaterialTheme.typography.bodySmall)
                    } else if (state.date < schedule.semesterStarts) {
                        Text("Семестр начинается ${schedule.semesterStarts.format(shortFormat)}", style = MaterialTheme.typography.bodySmall)
                    }
                    state.error?.let {
                        Text(
                            "Не удалось обновить: $it",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (schedule != null) {
                WeekStrip(
                    selected = state.date,
                    today = LocalDate.now(),
                    hasLessons = { schedule.lessonsOn(it).isNotEmpty() },
                    onPick = onDate,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (schedule != null) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val date = base.plusDays((page - CENTER_PAGE).toLong())
                    val items by remember(date) { dayFlow(date) }.collectAsStateWithLifecycle(emptyList())
                    DayPage(
                        entries = items,
                        onStatus = onStatus,
                        onEditNote = { item ->
                            editing = Editing("Заметка к паре", item.note) { onNote(item, it) }
                        },
                        onAddReminder = { item -> onNeedNotifications(); reminderFor = item },
                        onDeleteReminder = onDeleteReminder,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPage(
    entries: List<DayEntry>,
    onStatus: (DayItem, Attendance) -> Unit,
    onEditNote: (DayItem) -> Unit,
    onAddReminder: (DayItem) -> Unit,
    onDeleteReminder: (Long) -> Unit,
) {
    if (entries.isEmpty()) {
        Text("Пар нет", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        return
    }
    // Выбор подгруппы вручную: номер пары и дата -> преподаватель
    var chosen by remember { mutableStateOf(mapOf<String, String>()) }
    val shown = entries.map { e ->
        chosen["${e.item.date}-${e.item.number}-${e.item.subject}"]?.let { chooseTeacher(e, it) } ?: e
    }
    val groups = shown.groupBy { it.item.number }.toSortedMap()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        groups.forEach { (number, group) ->
            if (group.size > 1) {
                // Одна пара у нескольких подгрупп: показываем это явно
                item(key = "group-$number") {
                    val first = group.first().item
                    Text(
                        modifier = Modifier.animateItem(),
                        text =
                        "$number пара · ${first.timeStart}–${first.timeEnd} · по подгруппам",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(group, key = { it.item.key }) { entry ->
                LessonCard(
                    entry,
                    onStatus = { onStatus(entry.item, it) },
                    onEditNote = { onEditNote(entry.item) },
                    onAddReminder = { onAddReminder(entry.item) },
                    onDeleteReminder = onDeleteReminder,
                    onChooseTeacher = { t ->
                        chosen = chosen + ("${entry.item.date}-${entry.item.number}-${entry.item.subject}" to t)
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

private class Editing(val title: String, val initial: String, val onSave: (String) -> Unit)

/** Напоминание о дз: текст и за сколько до пары показать уведомление. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderDialog(defaultMinutes: Int, item: DayItem, onSave: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(defaultMinutes) }
    val now = System.currentTimeMillis()
    val inFuture = triggerAtMillis(item.date, item.timeStart, minutes) > now
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Напоминание: ${item.subject}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Что напомнить") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Напомнить за", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    REMINDER_OFFSETS.forEach { offset ->
                        FilterChip(
                            selected = minutes == offset,
                            onClick = { minutes = offset },
                            label = { Text(offsetLabel(offset)) },
                        )
                    }
                }
                if (!inFuture) {
                    Text(
                        "Это время уже прошло, выберите меньше",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim(), minutes) }, enabled = inFuture && text.isNotBlank()) {
                Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun NoteDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // Календарь работает с датами в UTC
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis
                if (millis == null) onDismiss()
                else onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            }) { Text("Выбрать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    ) {
        DatePicker(state = pickerState)
    }
}

private fun freshness(schedule: Schedule): String {
    val hours = Duration.between(schedule.fetchedAtInstant, Instant.now()).toHours()
    return when {
        hours < 1 -> "обновлено только что"
        hours < 24 -> "обновлено $hours ч назад"
        else -> "обновлено ${hours / 24} дн назад"
    }
}
