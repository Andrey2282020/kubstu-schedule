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
import androidx.compose.material3.FilterChip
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
import ru.fattum.schedule.core.SemesterId
import ru.fattum.schedule.core.StoredLesson
import ru.fattum.schedule.core.label
import ru.fattum.schedule.core.AttendanceCounts
import ru.fattum.schedule.core.SubjectStats
import ru.fattum.schedule.core.VariantStats
import ru.fattum.schedule.core.subjectLessons

private val rowDate = DateTimeFormatter.ofPattern("d MMM, EEE", Locale("ru"))

/**
 * Три уровня: список предметов, затем пары «преподаватель + тип» выбранного предмета,
 * затем список пар с датами, отметками и заметками.
 */
@Composable
fun StatsScreen(
    semesters: List<SemesterId>,
    semester: SemesterId?,
    onSemester: (SemesterId) -> Unit,
    stats: List<SubjectStats>,
    lessons: List<StoredLesson>,
    onOpenDay: (LocalDate) -> Unit,
    /** Выбранные предмет и пара «преподаватель + тип» хранятся снаружи, чтобы пережить переход в день и обратно. */
    subject: String?,
    variant: String?,
    onSelect: (subject: String?, variant: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = subject != null) { if (variant != null) onSelect(subject, null) else onSelect(null, null) }
    AnimatedContent(targetState = subject to variant, label = "stats", modifier = modifier) { (subjectKey, variantKey) ->
        val current = stats.firstOrNull { it.subject == subjectKey }
        val chosen = current?.variants?.firstOrNull { it.key == variantKey }
        when {
            current == null -> SubjectsList(semesters, semester, onSemester, stats, onOpen = { onSelect(it.subject, null) })
            chosen == null -> SubjectScreen(current, onBack = { onSelect(null, null) }, onOpen = { onSelect(current.subject, it.key) })
            else -> VariantDetail(
                chosen,
                subjectLessons(lessons, chosen.subject, chosen.teacher, chosen.type, LocalDateTime.now()),
                onBack = { onSelect(subject, null) }, onOpenDay = onOpenDay,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SubjectsList(
    semesters: List<SemesterId>,
    semester: SemesterId?,
    onSemester: (SemesterId) -> Unit,
    stats: List<SubjectStats>,
    onOpen: (SubjectStats) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Посещаемость", style = MaterialTheme.typography.titleLarge) }
        // Прошедшие семестры можно открыть и посмотреть, их проценты не смешиваются с текущим
        if (semesters.size > 1) item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                semesters.forEach { s ->
                    FilterChip(selected = s == semester, onClick = { onSemester(s) }, label = { Text(s.label()) })
                }
            }
        }
        if (stats.isEmpty()) {
            item { Text("Пока нет начавшихся пар.") }
        } else {
            items(stats, key = { it.key }) { st ->
                AppCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpen(st) }) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(st.subject, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        CountsBlock(st.counts)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectScreen(stats: SubjectStats, onBack: () -> Unit, onOpen: (VariantStats) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹ Все предметы") }
            Text(stats.subject, style = MaterialTheme.typography.titleLarge)
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Всего по предмету", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CountsBlock(stats.counts)
                }
            }
        }
        item { Text("По преподавателям и типам занятий", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(stats.variants, key = { it.key }) { v ->
            AppCard(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpen(v) }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(lessonTypeLabel(v.type), lessonTypeColor(v.type))
                        Text(v.teacher, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleSmall)
                        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    CountsBlock(v.counts)
                }
            }
        }
    }
}

/** Шкала и числа посещаемости: одинаково на всех уровнях. */
@Composable
private fun CountsBlock(counts: AttendanceCounts) {
    val percent = counts.percent
    if (percent == null) {
        Text("Отметок пока нет", style = MaterialTheme.typography.bodyMedium)
    } else {
        Text("Был на ${counts.present} из ${counts.counted} ($percent%)", style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { counts.present.toFloat() / counts.counted }, modifier = Modifier.fillMaxWidth())
    }
    Text("Не был: ${counts.absent} · Уважительная: ${counts.excused}", style = MaterialTheme.typography.bodySmall)
    val extra = buildList {
        if (counts.unmarked > 0) add("Не отмечено: ${counts.unmarked}")
        if (counts.cancelled > 0) add("Пары не было: ${counts.cancelled}")
    }
    if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun VariantDetail(
    variant: VariantStats,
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
            TextButton(onClick = onBack) { Text("‹ ${variant.subject}") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(lessonTypeLabel(variant.type), lessonTypeColor(variant.type))
                Text(variant.teacher, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { CountsBlock(variant.counts) }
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
