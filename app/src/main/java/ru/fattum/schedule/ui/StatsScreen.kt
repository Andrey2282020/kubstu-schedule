package ru.fattum.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.fattum.schedule.core.SubjectStats

@Composable
fun StatsScreen(stats: List<SubjectStats>, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Посещаемость", style = MaterialTheme.typography.titleLarge) }
        if (stats.isEmpty()) {
            item { Text("Пока нет начавшихся пар.") }
        } else {
            items(stats, key = { it.key }) { StatsCard(it) }
        }
    }
}

@Composable
private fun StatsCard(stats: SubjectStats) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stats.subject, style = MaterialTheme.typography.titleMedium)
            Text(stats.teacher, style = MaterialTheme.typography.bodySmall)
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
