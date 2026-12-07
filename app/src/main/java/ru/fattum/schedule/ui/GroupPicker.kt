package ru.fattum.schedule.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ru.fattum.schedule.core.filterGroups

/**
 * Выбор группы на весь экран: при первом запуске и по кнопке в настройках.
 * [onCancel] null, если группа ещё не выбрана и закрыть экран нельзя.
 */
@Composable
fun GroupPickerScreen(
    current: String?,
    onChangeGroup: (String, (String?) -> Unit) -> Unit,
    loadGroups: suspend () -> List<String>,
    onCancel: (() -> Unit)?,
    onSaved: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var groups by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(Unit) { groups = loadGroups() }
    if (onCancel != null) BackHandler(enabled = !busy) { onCancel() }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (current == null) "Выберите группу" else "Смена группы", style = MaterialTheme.typography.titleLarge)
            Text(
                if (current == null) "Расписание загрузится из расписания вуза. Начните вводить название и выберите группу из списка."
                else "Сейчас: $current. Отметки прежней группы сохранятся отдельно.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; error = null },
                label = { Text("Поиск, например 25-КБ-ИБ4") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
            val list = groups
            when {
                list == null -> Text("Загружаю список групп…", style = MaterialTheme.typography.bodySmall)
                list.isEmpty() -> Text(
                    "Список групп не загрузился. Название можно ввести вручную: русские буквы и дефисы, как на сайте.",
                    style = MaterialTheme.typography.bodySmall,
                )
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(filterGroups(list, input)) { name ->
                        Text(
                            name,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { input = name; error = null }.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (name == input.trim().uppercase()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (onCancel != null) OutlinedButton(enabled = !busy, onClick = onCancel) { Text("Отмена") }
                Button(
                    enabled = !busy && input.isNotBlank(),
                    onClick = {
                        busy = true
                        onChangeGroup(input) { result -> busy = false; if (result == null) onSaved() else error = result }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(if (busy) "Проверяю…" else "Выбрать") }
            }
        }
    }
}
