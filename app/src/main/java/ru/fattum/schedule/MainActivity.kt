package ru.fattum.schedule

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ru.fattum.schedule.core.formatTime
import ru.fattum.schedule.core.lessonsOn
import ru.fattum.schedule.core.parseTime
import ru.fattum.schedule.data.setAlarms
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.Crossfade
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.fattum.schedule.data.Notifications
import java.time.LocalDate
import ru.fattum.schedule.ui.AlarmScreen
import ru.fattum.schedule.ui.DataScreen
import ru.fattum.schedule.ui.DayScreen
import ru.fattum.schedule.ui.ExamsScreen
import ru.fattum.schedule.core.defaultSemester
import ru.fattum.schedule.core.key
import ru.fattum.schedule.core.semesterFromKey
import ru.fattum.schedule.core.semesterOf
import ru.fattum.schedule.ui.GroupPickerScreen
import ru.fattum.schedule.ui.StatsScreen
import ru.fattum.schedule.ui.theme.RaspisanieTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScheduleViewModel by viewModels()
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { viewModel.exportBackup(it, ::toast) }
        }
    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importBackup(it, ::toast) }
        }

    /** Перезапускает приложение, чтобы оно открыло данные выбранной группы. */
    private fun restartApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)!!
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finishAffinity()
        kotlin.system.exitProcess(0)
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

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
                val semesterStats by viewModel.semesterStats.collectAsStateWithLifecycle()
                val lessons by viewModel.lessons.collectAsStateWithLifecycle()
                var tab by rememberSaveable { mutableIntStateOf(0) }
                // Вкладка «Статистика»: что выбрано, и пришли ли мы в «Пары» из неё
                var statsSemesterKey by rememberSaveable { mutableStateOf<String?>(null) }
                var statsSubject by rememberSaveable { mutableStateOf<String?>(null) }
                var statsVariant by rememberSaveable { mutableStateOf<String?>(null) }
                var cameFromStats by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = tab == 0 && cameFromStats) { tab = 1; cameFromStats = false }
                var pickingGroup by rememberSaveable { mutableStateOf(false) }
                if (state.group == null || pickingGroup) {
                    GroupPickerScreen(
                        current = state.group,
                        onChangeGroup = viewModel::changeGroup,
                        loadGroups = viewModel::loadGroups,
                        onCancel = if (state.group != null) ({ pickingGroup = false }) else null,
                        onSaved = ::restartApp,
                    )
                    return@RaspisanieTheme
                }
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0; cameFromStats = false },
                                icon = { Icon(painterResource(R.drawable.ic_nav_schedule), contentDescription = null) },
                                label = { Text("Пары") },
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1; cameFromStats = false },
                                icon = { Icon(painterResource(R.drawable.ic_nav_stats), contentDescription = null) },
                                label = { Text("Статистика") },
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2; cameFromStats = false },
                                icon = { Icon(painterResource(R.drawable.ic_nav_exams), contentDescription = null) },
                                label = { Text("Экзамены") },
                            )
                            NavigationBarItem(
                                selected = tab == 3,
                                onClick = { tab = 3; cameFromStats = false },
                                icon = { Icon(painterResource(R.drawable.ic_nav_alarm), contentDescription = null) },
                                label = { Text("Будильник") },
                            )
                            NavigationBarItem(
                                selected = tab == 4,
                                onClick = { tab = 4; cameFromStats = false },
                                icon = { Icon(painterResource(R.drawable.ic_nav_settings), contentDescription = null) },
                                label = { Text("Настройки") },
                            )
                        }
                    },
                ) { padding ->
                    Crossfade(targetState = tab, label = "tab") { currentTab ->
                    if (currentTab == 0) {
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
                            onMarkDay = { viewModel.markDayPresent(state.date, ::toast) },
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.padding(padding),
                        )
                    } else if (currentTab == 1) {
                        val semesters = semesterStats.map { it.first }
                        val semester = semesterFromKey(statsSemesterKey)?.takeIf { it in semesters }
                            ?: defaultSemester(semesters, LocalDate.now())
                        StatsScreen(
                            semesters = semesters,
                            semester = semester,
                            onSemester = { statsSemesterKey = it.key; statsSubject = null; statsVariant = null },
                            stats = semesterStats.firstOrNull { it.first == semester }?.second.orEmpty(),
                            lessons = lessons.filter { semesterOf(it.date) == semester },
                            onOpenDay = { viewModel.setDate(it); cameFromStats = true; tab = 0 },
                            subject = statsSubject,
                            variant = statsVariant,
                            onSelect = { subj, variant -> statsSubject = subj; statsVariant = variant },
                            modifier = Modifier.padding(padding),
                        )
                    } else if (currentTab == 2) {
                        ExamsScreen(state.exams, Modifier.padding(padding))
                    } else if (currentTab == 3) {
                        val tomorrow = LocalDate.now().plusDays(1)
                        val firstLesson = state.schedule?.lessonsOn(tomorrow)
                            ?.mapNotNull { parseTime(it.timeStart) }?.minOrNull()
                        AlarmScreen(
                            hint = if (firstLesson != null) "Первая пара завтра в ${formatTime(firstLesson)}" else "Завтра пар нет",
                            onSet = { times -> lifecycleScope.launch { toast(setAlarms(this@MainActivity, times)) } },
                            modifier = Modifier.padding(padding),
                        )
                    } else {
                        DataScreen(
                            defaultOffset = state.defaultOffset,
                            onDefaultOffset = viewModel::setDefaultOffset,
                            promptsEnabled = state.promptsEnabled,
                            onPromptsEnabled = {
                                viewModel.setPromptsEnabled(it)
                                if (it) ensureNotificationPermission()
                            },
                            onExport = { exportLauncher.launch("kubstu-backup-${LocalDate.now()}.json") },
                            onImport = { importLauncher.launch(arrayOf("*/*")) },
                            group = state.group.orEmpty(),
                            onPickGroup = { pickingGroup = true },
                            modifier = Modifier.padding(padding),
                        )
                    }
                    }
                }
            }
        }
    }
}
