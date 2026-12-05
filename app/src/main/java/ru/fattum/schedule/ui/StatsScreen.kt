package ru.fattum.schedule.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.SubjectStats
import ru.fattum.schedule.core.subjectLessons

private val rowDate = DateTimeFormatter.ofPattern("d MMM, EEE", Locale("ru"))

/** Список предметов; нажатие на предмет открывает его пары с датами, отметками и заметками. */
@Composable
fun StatsScreen(
    stats: List<SubjectStats>,
    lessons: List<StoredLesson>,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = selected != null) { selected = null }
    AnimatedContent(targetState = selected, label = "stats", modifier = modifier) { key ->
        val current = stats.firstOrNull { it.key == key }
        if (key == null || current == null) {
            StatsList(stats, onOpen = { selected = it.key })
        } else {
            SubjectDetail(current, subjectLessons(lessons, current.subject, current.teacher, LocalDateTime.now()),
                onBack = { selected = null }, onOpenDay = onOpenDay)
        }
    }
}

@Composable
private fun StatsList(stats: List<SubjectStats>, onOpen: (SubjectStats) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Посещаемость", style = MaterialTheme.typography.titleLarge) }
        if (stats.isEmpty()) {
            item { Text("Пока нет начавшихся пар.") }
        } else {
            items(stats, key = { it.key }) { StatsCard(it, onClick = { onOpen(it) }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsCard(stats: SubjectStats, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stats.subject, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stats.teacher, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TypeTags(stats.types)
            val percent = stats.percent
            if (percent == null) {
                Text("Отметок пока нет", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Был на ${stats.present} из ${stats.counted} ($percent%)", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { stats.present.toFloat() / stats.counted }, modifier = Modifier.fillMaxWidth())
            }
            Text(
                "Не был: ${stats.absent} · Уважительная: ${stats.excused}",
                style = MaterialTheme.typography.bodySmall,
            )
            val extra = buildList {
                if (stats.unmarked > 0) add("Не отмечено: ${stats.unmarked}")
                if (stats.cancelled > 0) add("Пары не было: ${stats.cancelled}")
            }
            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeTags(types: List<String>) {
    if (types.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 2.dp)) {
        types.forEach { Tag(lessonTypeLabel(it), lessonTypeColor(it)) }
    }
}

@Composable
private fun SubjectDetail(
    stats: SubjectStats,
    lessons: List<StoredLesson>,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹ Все предметы") }
            Text(stats.subject, style = MaterialTheme.typography.titleLarge)
            Text(stats.teacher, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TypeTags(stats.types)
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val percent = stats.percent
                    if (percent == null) {
                        Text("Отметок пока нет", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("Был на ${stats.present} из ${stats.counted} ($percent%)", style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(progress = { stats.present.toFloat() / stats.counted }, modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        "Не был: ${stats.absent} · Уважительная: ${stats.excused} · Не отмечено: ${stats.unmarked} · Пары не было: ${stats.cancelled}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (lessons.isNotEmpty()) item { DotsCalendar(lessons.asReversed(), onOpenDay) }
        item { Text("Пары (нажмите, чтобы открыть день)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(lessons, key = { "${it.date}|${it.number}" }) { LessonHistoryRow(it, onClick = { onOpenDay(it.date) }) }
    }
}

@Composable
private fun LessonHistoryRow(lesson: StoredLesson, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lesson.date.format(rowDate).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${lesson.number} пара · ${lesson.timeStart}–${lesson.timeEnd}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Tag(lessonTypeLabel(lesson.type), lessonTypeColor(lesson.type))
                Tag(statusLabel(lesson.status), statusColor(lesson.status), Modifier.padding(start = 6.dp))
            }
            if (lesson.note.isNotBlank()) {
                Text("✎ ${lesson.note}", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            }
        }
    }
}

/** Мини-календарь: по точке на пару, от старых к новым, цвет = отметка. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DotsCalendar(oldestFirst: List<StoredLesson>, onOpenDay: (LocalDate) -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                oldestFirst.forEach { l ->
                    Box(
                        Modifier.size(22.dp).clip(CircleShape)
                            .background(statusColor(l.status).copy(alpha = if (l.status == Attendance.NONE) 0.35f else 1f))
                            .clickable { onOpenDay(l.date) },
                    )
                }
            }
            Text(
                "Зелёный — был, красный — не был, жёлтый — уважительная, бледный — не отмечено",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
