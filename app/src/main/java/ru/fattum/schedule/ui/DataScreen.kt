package ru.fattum.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import ru.fattum.schedule.core.filterGroups
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.fattum.schedule.core.REMINDER_OFFSETS
import ru.fattum.schedule.core.offsetLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataScreen(
    defaultOffset: Int,
    onDefaultOffset: (Int) -> Unit,
    promptsEnabled: Boolean,
    onPromptsEnabled: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    group: String,
    onPickGroup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Настройки", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Группа", style = MaterialTheme.typography.bodyLarge)
                Text(group, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(onClick = onPickGroup) { Text("Сменить") }
        }
        Text("Напоминание о дз по умолчанию за:", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            REMINDER_OFFSETS.forEach { offset ->
                FilterChip(
                    selected = defaultOffset == offset,
                    onClick = { onDefaultOffset(offset) },
                    label = { Text(offsetLabel(offset)) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Спрашивать об отметке после пары", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Через 5 минут после конца пары придёт уведомление с кнопками «Был» и «Не был».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = promptsEnabled, onCheckedChange = onPromptsEnabled)
        }
        Text("Данные", style = MaterialTheme.typography.titleMedium)
        Text(
            "Отметки, заметки и напоминания хранятся на этом телефоне (автобэкап Android может восстановить их " +
                "при смене телефона). Сохраните копию в файл, чтобы не потерять их при переустановке.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("Сохранить копию в файл") }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Загрузить копию из файла") }
        Text(
            "Копия привязана к группе: файл другой группы загрузить нельзя. При загрузке ваши текущие отметки " +
                "не перезаписываются: из файла добавляется только то, чего на телефоне нет.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
