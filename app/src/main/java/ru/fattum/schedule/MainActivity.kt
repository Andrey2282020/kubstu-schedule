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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.fattum.schedule.core.Lesson
import ru.fattum.schedule.core.Schedule
import ru.fattum.schedule.core.fetchedAtInstant
import ru.fattum.schedule.core.isOddWeek
import ru.fattum.schedule.core.lessonsOn
import ru.fattum.schedule.ui.theme.RaspisanieTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RaspisanieTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    DayScreen(
                        state = state,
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
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schedule = state.schedule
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
            val lessons = schedule.lessonsOn(state.date)
            if (lessons.isEmpty()) {
                Text("Пар нет", Modifier.padding(top = 24.dp), style = MaterialTheme.typography.bodyLarge)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lessons) { LessonCard(it) }
                }
            }
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("${lesson.number}. ${lesson.timeStart}–${lesson.timeEnd}", style = MaterialTheme.typography.labelLarge)
            Text("${lesson.subject} (${lesson.type})", style = MaterialTheme.typography.titleMedium)
            Text("${lesson.teacher} · ${lesson.room}", style = MaterialTheme.typography.bodyMedium)
        }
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
