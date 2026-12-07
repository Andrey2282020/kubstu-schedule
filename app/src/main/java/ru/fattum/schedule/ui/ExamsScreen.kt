package ru.fattum.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.fattum.schedule.core.Exam
import ru.fattum.schedule.core.ExamList
import ru.fattum.schedule.core.dateTime
import ru.fattum.schedule.core.examCountdown
import ru.fattum.schedule.core.label
import ru.fattum.schedule.core.semesterOf
import ru.fattum.schedule.core.splitExams

private val examDate = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", Locale("ru"))

@Composable
fun ExamsScreen(examList: ExamList?, modifier: Modifier = Modifier) {
    val now = LocalDateTime.now()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Экзамены", style = MaterialTheme.typography.titleLarge) }
        when {
            examList == null -> item { Text("Экзамены ещё не загружены. Потяните экран «Пары» вниз, чтобы обновить.") }
            examList.exams.isEmpty() -> item {
                Text("Экзамены пока не назначены. Вуз публикует их ближе к сессии, приложение подхватит их само.")
            }
            else -> {
                val split = splitExams(examList.exams, now)
                items(split.upcoming) { ExamCard(it, now.toLocalDate(), dimmed = false) }
                if (split.past.isNotEmpty()) {
                    item { Text("Прошедшие", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                    items(split.past) { ExamCard(it, now.toLocalDate(), dimmed = true) }
                }
            }
        }
    }
}

@Composable
private fun ExamCard(exam: Exam, today: LocalDate, dimmed: Boolean) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    exam.dateTime.format(examDate).replaceFirstChar { it.uppercase() } + " · " + exam.time,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(examCountdown(exam, today), style = MaterialTheme.typography.labelLarge)
            }
            Text(
                semesterOf(LocalDate.parse(exam.date)).label() + ", сессия",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                exam.subject,
                style = MaterialTheme.typography.titleMedium,
                color = if (dimmed) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            )
            val details = listOf(exam.teacher, exam.room).filter { it.isNotBlank() }.joinToString(" · ")
            if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall)
        }
    }
}
