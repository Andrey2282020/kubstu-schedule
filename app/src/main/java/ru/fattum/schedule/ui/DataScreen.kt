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
    onChangeGroup: (String, (String?) -> Unit) -> Unit,
    loadGroups: suspend () -> List<String>,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var groupDialog by remember { mutableStateOf(false) }
    var restartDialog by remember { mutableStateOf(false) }
    if (groupDialog) GroupDialog(group, onChangeGroup, loadGroups, onDismiss = { groupDialog = false }, onSaved = { groupDialog = false; restartDialog = true })
    if (restartDialog) AlertDialog(
        onDismissRequest = {},
        title = { Text("Группа изменена") },
        text = { Text("Приложение закроется. Откройте его снова: оно загрузит расписание новой группы. Отметки прежней группы сохранены отдельно и вернутся, если выбрать её снова.") },
        confirmButton = { TextButton(onClick = onRestart) { Text("Закрыть") } },
    )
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
            OutlinedButton(onClick = { groupDialog = true }) { Text("Сменить") }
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
            "Отметки, заметки и напоминания хранятся только на этом телефоне. " +
                "Сохраните копию в файл, чтобы не потерять их при переустановке или смене телефона.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("Сохранить копию в файл") }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Загрузить копию из файла") }
        Text(
            "При загрузке ваши текущие отметки не перезаписываются: из файла добавляется только то, чего на телефоне нет.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun GroupDialog(
    current: String,
    onChangeGroup: (String, (String?) -> Unit) -> Unit,
    loadGroups: suspend () -> List<String>,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var input by remember { mutableStateOf(current) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var groups by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) { groups = loadGroups() }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Группа") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = null },
                    label = { Text("Например, 25-КБ-ИБ4") },
                    singleLine = true,
                    enabled = !busy,
                )
                if (groups.isEmpty()) {
                    Text("Список групп не загрузился, название можно ввести вручную: русские буквы и дефисы, как на сайте.", style = MaterialTheme.typography.bodySmall)
                } else {
                    val matches = filterGroups(groups, if (input == current) "" else input)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                        items(matches) { name ->
                            Text(
                                name,
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { input = name; error = null }.padding(vertical = 10.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (name == input.trim().uppercase()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                onChangeGroup(input) { result -> busy = false; if (result == null) onSaved() else error = result }
            }) { Text(if (busy) "Проверяю…" else "Сохранить") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Отмена") } },
    )
}
