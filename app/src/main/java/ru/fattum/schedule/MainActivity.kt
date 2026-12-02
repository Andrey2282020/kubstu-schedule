package ru.fattum.schedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayItem
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.fetchedAtInstant
import ru.fattum.schedule.core.isOddWeek
import ru.fattum.schedule.ui.theme.RaspisanieTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RaspisanieTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val day by viewModel.day.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    DayScreen(
                        state = state,
                        day = day,
                        onStatus = viewModel::setStatus,
                        onNote = viewModel::setNote,
                        onSubjectNote = viewModel::setSubjectNote,
                        onPrev = { viewModel.shiftDay(-1) },
                        onNext = { viewModel.shiftDay(1) },
                        onToday = viewModel::goToday,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayScreen(
    state: UiState,
    day: DayData,
    onStatus: (DayItem, Attendance) -> Unit,
    onNote: (DayItem, String) -> Unit,
    onSubjectNote: (String, String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schedule = state.schedule
    var editing by remember { mutableStateOf<Editing?>(null) }
    editing?.let { e ->
        NoteDialog(e.title, e.initial, onSave = { e.onSave(it); editing = null }, onDismiss = { editing = null })
    }
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onPrev) { Text("‹") }
                TextButton(onClick = onToday) { Text("Сегодня") }
                TextButton(onClick = onNext) { Text("›") }
            }
            Text(
                state.date.format(dateFormat).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge,
            )
            if (schedule == null) {
                Text(state.error ?: "Загрузка…", Modifier.padding(top = 16.dp))
                return@Column
            }
            Text(
                (if (schedule.isOddWeek(state.date)) "Нечётная неделя" else "Чётная неделя") + " · " + freshness(schedule),
                style = MaterialTheme.typography.bodySmall,
            )
            state.error?.let {
                Text("Не удалось обновить: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            val lessons = day.items
            if (lessons.isEmpty()) {
                Text("Пар нет", Modifier.padding(top = 24.dp), style = MaterialTheme.typography.bodyLarge)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lessons, key = { it.key }) { item ->
                        LessonCard(
                            item = item,
                            subjectNote = day.subjectNotes[item.subject].orEmpty(),
                            onStatus = { onStatus(item, it) },
                            onEditNote = {
                                editing = Editing("Заметка к паре", item.note) { onNote(item, it) }
                            },
                            onEditSubjectNote = {
                                editing = Editing("Заметка к предмету", day.subjectNotes[item.subject].orEmpty()) {
                                    onSubjectNote(item.subject, it)
                                }
                            },
                        )
                    }
                }
            }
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
private fun LessonCard(
    item: DayItem,
    subjectNote: String,
    onStatus: (Attendance) -> Unit,
    onEditNote: () -> Unit,
    onEditSubjectNote: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("${item.number}. ${item.timeStart}–${item.timeEnd}", style = MaterialTheme.typography.labelLarge)
            Text("${item.subject} (${item.type})", style = MaterialTheme.typography.titleMedium)
            Text("${item.teacher} · ${item.room}", style = MaterialTheme.typography.bodyMedium)
            if (item.note.isNotBlank()) Text("Заметка: ${item.note}", style = MaterialTheme.typography.bodyMedium)
            if (subjectNote.isNotBlank()) {
                Text("К предмету: $subjectNote", style = MaterialTheme.typography.bodyMedium)
            }
            if (item.started) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    statusLabels.forEach { (status, label) ->
                        FilterChip(selected = item.status == status, onClick = { onStatus(status) }, label = { Text(label) })
                    }
                }
            }
            Row {
                TextButton(onClick = onEditNote) { Text("Заметка к паре") }
                TextButton(onClick = onEditSubjectNote) { Text("К предмету") }
            }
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

private fun freshness(schedule: Schedule): String {
    val hours = Duration.between(schedule.fetchedAtInstant, Instant.now()).toHours()
    return when {
        hours < 1 -> "обновлено только что"
        hours < 24 -> "обновлено $hours ч назад"
        else -> "обновлено ${hours / 24} дн назад"
    }
}
