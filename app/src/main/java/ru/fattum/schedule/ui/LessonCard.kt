package ru.fattum.schedule.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fattum.schedule.core.Attendance
import ru.fattum.schedule.core.DayEntry
import ru.fattum.schedule.core.offsetLabel

private val statusLabels = listOf(
    Attendance.PRESENT to "Был",
    Attendance.ABSENT to "Не был",
    Attendance.EXCUSED to "Уважит.",
    Attendance.CANCELLED to "Пары нет",
)

@Composable
fun LessonCard(
    entry: DayEntry,
    onStatus: (Attendance) -> Unit,
    onEditNote: () -> Unit,
    onAddReminder: () -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onChooseTeacher: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val item = entry.item
    val typeColor = lessonTypeColor(item.type)
    val primary = MaterialTheme.colorScheme.primary
    AppCard(
        modifier = modifier.fillMaxWidth().alpha(if (item.finished) 0.82f else 1f),
        borderWidth = if (item.current) 2.dp else 1.dp,
        borderColor = if (item.current) primary else MaterialTheme.colorScheme.outlineVariant,
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(typeColor))
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)) {
                Row {
                    Column(Modifier.width(54.dp)) {
                        Text(item.timeStart, style = MaterialTheme.typography.titleMedium)
                        Text(item.timeEnd, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            lessonTypeShort(item.type),
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = typeColor,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        if (item.current) {
                            Text("● Идёт сейчас", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
                        }
                        Text(item.subject, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        // Несколько преподавателей (подгруппы): по строке на каждого. Пока нет отметок,
                        // нажатием на строку выбирается, к какому из них относится отметка.
                        val canChoose = entry.others.isNotEmpty() && item.status == Attendance.NONE
                        (listOf(entry) + entry.others).forEachIndexed { index, e ->
                            val line = listOf(e.item.teacher, e.item.room).filter { it.isNotBlank() }.joinToString(" · ")
                            val chosen = index == 0
                            Text(
                                if (entry.others.isEmpty()) line else (if (chosen) "● " else "○ ") + line,
                                modifier = if (canChoose && !chosen) Modifier.clickable { onChooseTeacher(e.item.teacher) } else Modifier,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (chosen && entry.others.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (item.note.isNotBlank()) {
                    Text(
                        "✎ ${item.note}",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                    )
                }
                entry.reminders.forEach { reminder ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "🔔 за ${offsetLabel(reminder.minutesBefore)}: ${reminder.text}",
                            modifier = Modifier.weight(1f).padding(top = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { onDeleteReminder(reminder.id) }) { Text("✕") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    statusLabels.forEach { (status, label) ->
                        StatusButton(label, item.status == status, statusColor(status), { onStatus(status) }, Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEditNote, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(if (item.note.isBlank()) "＋ Заметка" else "Изменить заметку", fontSize = 13.sp)
                    }
                    if (!item.started) {
                        TextButton(onClick = onAddReminder, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text("🔔 Напомнить", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusButton(label: String, selected: Boolean, color: Color, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    // Плавная смена цвета при выборе отметки
    val fill by animateColorAsState(if (selected) color.copy(alpha = 0.16f) else color.copy(alpha = 0f), label = "fill")
    val stroke by animateColorAsState(if (selected) color else MaterialTheme.colorScheme.outlineVariant, label = "stroke")
    val textColor by animateColorAsState(if (selected) color else MaterialTheme.colorScheme.onSurface, label = "text")
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, stroke, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
        )
    }
}
