package ru.fattum.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DataScreen(onExport: () -> Unit, onImport: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Данные", style = MaterialTheme.typography.titleLarge)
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
