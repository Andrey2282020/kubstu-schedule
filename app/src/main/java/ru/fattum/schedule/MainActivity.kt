package ru.fattum.schedule

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import ru.fattum.schedule.data.Notifications
import ru.fattum.schedule.ui.DayScreen
import ru.fattum.schedule.ui.StatsScreen
import ru.fattum.schedule.ui.theme.RaspisanieTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Android 13+: без разрешения уведомления не показываются. */
    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifications.ensureChannel(this)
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
                                icon = { Text("📅") },
                                label = { Text("Расписание") },
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Text("📊") },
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
                            onAddReminder = viewModel::addReminder,
                            onDeleteReminder = viewModel::deleteReminder,
                            onNeedNotifications = ::ensureNotificationPermission,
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
