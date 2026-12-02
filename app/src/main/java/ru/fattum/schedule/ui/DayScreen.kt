package ru.fattum.schedule.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.fetchedAtInstant
import ru.fattum.schedule.core.isOddWeek

// Страницы пролистывания: по 5000 дней в обе стороны от сегодняшней даты
private const val CENTER_PAGE = 5000
private const val PAGE_COUNT = CENTER_PAGE * 2 + 1

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayScreen(
    state: UiState,
    dayFlow: (LocalDate) -> Flow<List<DayItem>>,
    onStatus: (DayItem, Attendance) -> Unit,
    onNote: (DayItem, String) -> Unit,
    onDate: (LocalDate) -> Unit,
    onShift: (Long) -> Unit,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schedule = state.schedule
    val base = remember { LocalDate.now() }
    fun pageOf(date: LocalDate) = (CENTER_PAGE + ChronoUnit.DAYS.between(base, date)).toInt().coerceIn(0, PAGE_COUNT - 1)

    var editing by remember { mutableStateOf<Editing?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    editing?.let { e ->
        NoteDialog(e.title, e.initial, onSave = { e.onSave(it); editing = null }, onDismiss = { editing = null })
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onShift(-1) }) { Text("‹") }
                    TextButton(onClick = onToday) { Text("Сегодня") }
                    TextButton(onClick = { onShift(1) }) { Text("›") }
                }
                Text(
                    state.date.format(dateFormat).replaceFirstChar { it.uppercase() } + " ▾",
                    modifier = Modifier.clickable { showPicker = true },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (schedule == null) {
                    Text(state.error ?: "Загрузка…", Modifier.padding(top = 16.dp))
                } else {
                    Text(
                        (if (schedule.isOddWeek(state.date)) "Нечётная неделя" else "Чётная неделя") +
                            " · " + freshness(schedule),
                        style = MaterialTheme.typography.bodySmall,
                    )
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
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val date = base.plusDays((page - CENTER_PAGE).toLong())
                    val items by remember(date) { dayFlow(date) }.collectAsStateWithLifecycle(emptyList())
                    DayPage(
                        items = items,
                        onStatus = onStatus,
                        onEditNote = { item ->
                            editing = Editing("Заметка к паре", item.note) { onNote(item, it) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPage(items: List<DayItem>, onStatus: (DayItem, Attendance) -> Unit, onEditNote: (DayItem) -> Unit) {
    if (items.isEmpty()) {
        Text("Пар нет", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items, key = { it.key }) { item ->
            LessonCard(item, onStatus = { onStatus(item, it) }, onEditNote = { onEditNote(item) })
        }
    }
}

private class Editing(val title: String, val initial: String, val onSave: (String) -> Unit)

private val statusLabels = listOf(
    Attendance.PRESENT to "Был",
    Attendance.ABSENT to "Не был",
    Attendance.EXCUSED to "Уважительная",
    Attendance.CANCELLED to "Пары не было",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonCard(item: DayItem, onStatus: (Attendance) -> Unit, onEditNote: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("${item.number}. ${item.timeStart}–${item.timeEnd}", style = MaterialTheme.typography.labelLarge)
            Text("${item.subject} (${item.type})", style = MaterialTheme.typography.titleMedium)
            Text("${item.teacher} · ${item.room}", style = MaterialTheme.typography.bodyMedium)
            if (item.note.isNotBlank()) Text("Заметка: ${item.note}", style = MaterialTheme.typography.bodyMedium)
            if (item.started) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    statusLabels.forEach { (status, label) ->
                        FilterChip(selected = item.status == status, onClick = { onStatus(status) }, label = { Text(label) })
                    }
                }
            }
            TextButton(onClick = onEditNote) { Text("Заметка к паре") }
        }
    }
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
