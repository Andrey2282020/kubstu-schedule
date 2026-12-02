package ru.fattum.schedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.fattum.schedule.ui.DayScreen
import ru.fattum.schedule.ui.StatsScreen
import ru.fattum.schedule.ui.theme.RaspisanieTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RaspisanieTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val stats by viewModel.stats.collectAsStateWithLifecycle()
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                                label = { Text("Расписание") },
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                                label = { Text("Статистика") },
                            )
                        }
                    },
                ) { padding ->
                    if (tab == 0) {
                        DayScreen(
                            state = state,
                            dayFlow = viewModel::dayFlow,
                            onStatus = viewModel::setStatus,
                            onNote = viewModel::setNote,
                            onDate = viewModel::setDate,
                            onShift = viewModel::shiftDay,
                            onToday = viewModel::goToday,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.padding(padding),
                        )
                    } else {
                        StatsScreen(stats, Modifier.padding(padding))
                    }
                }
            }
        }
    }
}
