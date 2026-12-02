package ru.fattum.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ru.fattum.schedule.core.AlarmField
import ru.fattum.schedule.core.formatTime
import ru.fattum.schedule.core.solveAlarms
import ru.fattum.schedule.core.parseTime

@Composable
fun AlarmScreen(hint: String?, onSet: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    // Печатается только то, что ввёл пользователь; четвёртое поле считается само
    var first by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableStateOf("") }
    var interval by rememberSaveable { mutableStateOf("") }
    var last by rememberSaveable { mutableStateOf("") }
    var orderText by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }

    fun order() = orderText.split(",").filter { it.isNotEmpty() }.map { AlarmField.valueOf(it) }
    fun solve(f: String, c: String, i: String, l: String, order: List<AlarmField>) =
        solveAlarms(parseTime(f), c.trim().toIntOrNull(), i.trim().toIntOrNull(), parseTime(l), order)

    fun edit(field: AlarmField, text: String) {
        val values = mutableMapOf(AlarmField.FIRST to first, AlarmField.COUNT to count, AlarmField.INTERVAL to interval, AlarmField.LAST to last)
        values[field] = text
        var newOrder = order().filter { it != field } + if (text.isNotBlank()) listOf(field) else emptyList()
        val solution = solve(values.getValue(AlarmField.FIRST), values.getValue(AlarmField.COUNT), values.getValue(AlarmField.INTERVAL), values.getValue(AlarmField.LAST), newOrder)
        // Заполнены все четыре: поле, которое правили раньше всех, становится вычисляемым
        val derived = solution.derived
        if (derived != null && values.getValue(derived).isNotBlank()) {
            val valid = when (derived) {
                AlarmField.FIRST, AlarmField.LAST -> parseTime(values.getValue(derived)) != null
                else -> values.getValue(derived).trim().toIntOrNull() != null
            }
            if (valid) { values[derived] = ""; newOrder = newOrder - derived }
        }
        first = values.getValue(AlarmField.FIRST); count = values.getValue(AlarmField.COUNT)
        interval = values.getValue(AlarmField.INTERVAL); last = values.getValue(AlarmField.LAST)
        orderText = newOrder.joinToString(",") { it.name }
    }

    val solution = solve(first, count, interval, last, order())
    fun shown(field: AlarmField, raw: String, computed: String?) =
        if (raw.isNotBlank() || solution.derived != field) raw else computed.orEmpty()

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Будильники", style = MaterialTheme.typography.titleLarge)
        Text(
            "Заполните любые три поля, четвёртое посчитается само. Если заполнить все четыре, " +
                "пересчитается то поле, которое вы меняли раньше остальных.",
            style = MaterialTheme.typography.bodyMedium,
        )
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        AlarmInput(
            "Первый будильник (ЧЧ:ММ)", shown(AlarmField.FIRST, first, solution.first?.let(::formatTime)),
            solution.derived == AlarmField.FIRST && first.isBlank(),
        ) { edit(AlarmField.FIRST, it) }
        AlarmInput(
            "Сколько будильников", shown(AlarmField.COUNT, count, solution.count?.toString()),
            solution.derived == AlarmField.COUNT && count.isBlank(),
        ) { edit(AlarmField.COUNT, it) }
        AlarmInput(
            "Интервал, минут", shown(AlarmField.INTERVAL, interval, solution.interval?.toString()),
            solution.derived == AlarmField.INTERVAL && interval.isBlank(),
        ) { edit(AlarmField.INTERVAL, it) }
        AlarmInput(
            "Последний будильник (ЧЧ:ММ)", shown(AlarmField.LAST, last, solution.last?.let(::formatTime)),
            solution.derived == AlarmField.LAST && last.isBlank(),
        ) { edit(AlarmField.LAST, it) }

        solution.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        val times = solution.times
        Button(onClick = { confirm = true }, enabled = times != null, modifier = Modifier.fillMaxWidth()) {
            Text("Рассчитать и показать")
        }
        OutlinedButton(
            onClick = { first = ""; count = ""; interval = ""; last = ""; orderText = "" },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Очистить") }

        if (confirm && times != null) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text("Поставить ${times.size} будильн.?") },
                text = { Text(times.joinToString(", ") { formatTime(it) }) },
                confirmButton = { TextButton(onClick = { confirm = false; onSet(times) }) { Text("Поставить") } },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } },
            )
        }
    }
}

@Composable
private fun AlarmInput(label: String, value: String, auto: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(if (auto) "$label · посчитано" else label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
