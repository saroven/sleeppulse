package com.sleeppulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sleeppulse.app.ui.SleepViewModel
import com.sleeppulse.app.ui.screens.HistoryScreen
import com.sleeppulse.app.ui.screens.HomeScreen
import com.sleeppulse.app.ui.screens.MorningSummaryScreen
import com.sleeppulse.app.ui.screens.SettingsScreen
import com.sleeppulse.app.ui.screens.TrackingScreen
import com.sleeppulse.app.ui.theme.SleepColors
import com.sleeppulse.app.ui.theme.SleepPulseTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: SleepViewModel by viewModels()
    private val pendingOpenSessionId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractSessionExtra(intent)

        setContent {
            SleepPulseTheme {
                SleepPulseNavApp(
                    viewModel = viewModel,
                    pendingOpenSessionId = pendingOpenSessionId
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSessionExtra(intent)
    }

    private fun extractSessionExtra(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_OPEN_SESSION_ID, -1L) ?: -1L
        if (id > 0L) {
            pendingOpenSessionId.value = id
            intent?.removeExtra(EXTRA_OPEN_SESSION_ID)
        }
    }

    companion object {
        const val EXTRA_OPEN_SESSION_ID = "extra_open_session_id"
    }
}

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    SLEEP("home", "Sleep", Icons.Rounded.Bedtime),
    JOURNAL("history", "Journal", Icons.Rounded.AutoGraph),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
private fun SleepPulseNavApp(
    viewModel: SleepViewModel,
    pendingOpenSessionId: MutableStateFlow<Long?>
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val completedSessions by viewModel.completedSessions.collectAsStateWithLifecycle()
    val liveState by viewModel.liveTrackingState.collectAsStateWithLifecycle()
    val ambientState by viewModel.ambientState.collectAsStateWithLifecycle()
    val clipPlaybackState by viewModel.clipPlaybackState.collectAsStateWithLifecycle()
    val preSleepTags by viewModel.preSleepTags.collectAsStateWithLifecycle()
    val pendingSession by pendingOpenSessionId.collectAsStateWithLifecycle()

    LaunchedEffect(pendingSession) {
        val id = pendingSession
        if (id != null && id > 0L) {
            pendingOpenSessionId.value = null
            navController.navigate("summary/$id") {
                launchSingleTop = true
            }
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in TopTab.entries.map { it.route }

    Scaffold(
        containerColor = SleepColors.Background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = SleepColors.Surface) {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SleepColors.Amber,
                                selectedTextColor = SleepColors.Amber,
                                indicatorColor = SleepColors.AmberDim,
                                unselectedIconColor = SleepColors.TextMuted,
                                unselectedTextColor = SleepColors.TextMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(
                    settings = settings,
                    lastSession = completedSessions.firstOrNull(),
                    ambientState = ambientState,
                    preSleepTags = preSleepTags,
                    isTracking = liveState.isTracking,
                    onUpdateAlarmTime = viewModel::updateAlarmTime,
                    onUpdateWakeWindow = viewModel::updateWakeWindow,
                    onUpdateTrackingMode = viewModel::updateTrackingMode,
                    onToggleRecordClips = viewModel::updateRecordAudioClips,
                    onToggleAmbient = { viewModel.toggleAmbientSound(it) },
                    onSetAmbientVolume = viewModel::setAmbientVolume,
                    onSetAmbientFadeTimer = viewModel::setAmbientFadeTimer,
                    onTogglePreSleepTag = viewModel::togglePreSleepTag,
                    onStartSleep = { viewModel.startSleepTracking(context) },
                    onOpenTracking = { navController.navigate("tracking") },
                    onOpenSession = { id -> navController.navigate("summary/$id") }
                )
            }

            composable("tracking") {
                TrackingScreen(
                    liveState = liveState,
                    ambientState = ambientState,
                    onStopAmbient = viewModel::stopAmbientSound,
                    onEndSleep = { sessionId ->
                        viewModel.stopSleepTracking(context)
                        if (sessionId > 0L) {
                            navController.navigate("summary/$sessionId") {
                                popUpTo("home")
                            }
                        } else {
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "summary/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: -1L
                val session by viewModel.observeSession(sessionId).collectAsStateWithLifecycle(initialValue = null)
                val epochs by viewModel.observeEpochs(sessionId).collectAsStateWithLifecycle(initialValue = emptyList())
                val clips by viewModel.observeClips(sessionId).collectAsStateWithLifecycle(initialValue = emptyList())
                MorningSummaryScreen(
                    session = session,
                    epochs = epochs,
                    clips = clips,
                    clipPlaybackState = clipPlaybackState,
                    onTogglePlayClip = viewModel::togglePlayClip,
                    onStopClipPlayback = viewModel::stopClipPlayback,
                    onShareClip = { viewModel.shareClip(context, it) },
                    onDeleteClip = viewModel::deleteClip,
                    onSaveReflection = { mood, tags, notes ->
                        viewModel.saveReflection(sessionId, mood, tags, notes)
                    },
                    onDeleteSession = { viewModel.deleteSession(sessionId) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("history") {
                HistoryScreen(
                    sessions = completedSessions,
                    onOpenSession = { id -> navController.navigate("summary/$id") },
                    onShareCsv = { viewModel.shareCsv(context) },
                    onShareJson = { viewModel.shareJson(context) },
                    onBuildCsv = { viewModel.buildCsvExport() },
                    onBuildJson = { viewModel.buildJsonExport() },
                    onSeedSampleWeek = viewModel::seedSampleWeek
                )
            }

            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    sessionCount = completedSessions.size,
                    onUpdateSleepGoal = viewModel::updateSleepGoal,
                    onUpdateSnoozeMinutes = viewModel::updateSnoozeMinutes,
                    onUpdateFadeInSeconds = viewModel::updateFadeInSeconds,
                    onUpdateVibrate = viewModel::updateVibrateOnAlarm,
                    onUpdateAlarmToneUri = viewModel::updateAlarmToneUri,
                    onUpdateRecordAudioClips = viewModel::updateRecordAudioClips,
                    onUpdateClipSensitivity = viewModel::updateClipSensitivity,
                    onUpdateClipRetentionDays = viewModel::updateClipRetentionDays,
                    onShareCsv = { viewModel.shareCsv(context) },
                    onShareJson = { viewModel.shareJson(context) },
                    onClearAllData = viewModel::clearAllData
                )
            }
        }
    }
}
