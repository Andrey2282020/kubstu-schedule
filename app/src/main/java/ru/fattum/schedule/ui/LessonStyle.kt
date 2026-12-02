package ru.fattum.schedule.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.fattum.schedule.core.Attendance

/** Цвет полоски и ярлыка по типу пары. */
fun lessonTypeColor(type: String): Color = when {
    type.startsWith("лек", ignoreCase = true) -> Color(0xFF4F7FD1)
    type.startsWith("практ", ignoreCase = true) -> Color(0xFF2E9E6B)
    type.startsWith("лаб", ignoreCase = true) -> Color(0xFFD9822B)
    else -> Color(0xFF8A8F98)
}

fun lessonTypeShort(type: String): String = when {
    type.startsWith("лек", ignoreCase = true) -> "лек"
    type.startsWith("практ", ignoreCase = true) -> "практ"
    type.startsWith("лаб", ignoreCase = true) -> "лаб"
    else -> type.take(5)
}

@Composable
fun statusColor(status: Attendance): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (status) {
        Attendance.PRESENT -> if (dark) Color(0xFF7BD6A3) else Color(0xFF1B7A4B)
        Attendance.ABSENT -> if (dark) Color(0xFFFF8A80) else Color(0xFFC62828)
        Attendance.EXCUSED -> if (dark) Color(0xFFFFD166) else Color(0xFF9A6700)
        else -> if (dark) Color(0xFFB0B6BE) else Color(0xFF5E636B)
    }
}

/** Карточка с единым видом для всех экранов. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.dp,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(borderWidth, borderColor),
        content = content,
    )
}
