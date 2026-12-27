package com.sleeppulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sleeppulse.app.ui.SleepViewModel
import com.sleeppulse.app.ui.components.FloatingBottomBar
import com.sleeppulse.app.ui.components.FloatingNavItem
import com.sleeppulse.app.ui.components.TwilightBackdrop
import com.sleeppulse.app.ui.screens.HistoryScreen
import com.sleeppulse.app.ui.screens.HomeScreen
import com.sleeppulse.app.ui.screens.MorningSummaryScreen
import com.sleeppulse.app.ui.screens.OnboardingScreen
import com.sleeppulse.app.ui.screens.SettingsScreen
import com.sleeppulse.app.ui.screens.TrackingScreen
import com.sleeppulse.app.ui.theme.SleepPulseTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: SleepViewModel by viewModels()
    private val pendingOpenSessionId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

private val TOP_TABS = listOf(
    FloatingNavItem("home", "Sleep", Icons.Rounded.Bedtime),
    FloatingNavItem("history", "Journal", Icons.Rounded.AutoGraph),
    FloatingNavItem("settings", "Settings", Icons.Rounded.Settings)
)

@Composable
private fun SleepPulseNavApp(
    viewModel: SleepViewModel,
    pendingOpenSessionId: MutableStateFlow<Long?>
) {
    val settingsOrNull by viewModel.settingsOrNull.collectAsStateWithLifecycle()
    val loadedSettings = settingsOrNull
    if (loadedSettings == null) {
        // Brief zero-flash twilight placeholder while DataStore resolves initial onboarding flag
        TwilightBackdrop {}
        return
    }

    val navController = rememberNavController()
    val context = LocalContext.current

    val completedSessions by viewModel.completedSessions.collectAsStateWithLifecycle()
    val clipCounts by viewModel.clipCountsBySession.collectAsStateWithLifecycle()
    val liveState by viewModel.liveTrackingState.collectAsStateWithLifecycle()
    val ambientState by viewModel.ambientState.collectAsStateWithLifecycle()
    val clipPlaybackState by viewModel.clipPlaybackState.collectAsStateWithLifecycle()
    val preSleepTags by viewModel.preSleepTags.collectAsStateWithLifecycle()
    val pendingSession by pendingOpenSessionId.collectAsStateWithLifecycle()

    LaunchedEffect(completedSessions.size) {
        viewModel.refreshClipCounts()
    }

    LaunchedEffect(pendingSession) {
        val id = pendingSession
        if (id != null && id > 0L) {
            pendingOpenSessionId.value = null
            navController.navigate("summary/$id") { launchSingleTop = true }
        }
    }

    val startDest = if (loadedSettings.onboardingCompleted) "home" else "onboarding"
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in TOP_TABS.map { it.route }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDest,
            enterTransition = { fadeIn(tween(260)) + scaleIn(initialScale = 0.985f, animationSpec = tween(260)) },
            exitTransition = { fadeOut(tween(180)) + scaleOut(targetScale = 0.985f, animationSpec = tween(180)) }
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinished = {
                        viewModel.completeOnboarding()
                        navController.navigate("home") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("home") {
                HomeScreen(
                    settings = loadedSettings,
                    lastSession = completedSessions.firstOrNull(),
                    ambientState = ambientState,
                    preSleepTags = preSleepTags,
                    isTracking = liveState.isTracking,
                    onUpdateAlarmTime = viewModel::updateAlarmTime,
                    onUpdateWakeWindow = viewModel::updateWakeWindow,
                    onUpdateLightAlarmRamp = viewModel::updateLightAlarmRampMinutes,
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
                            navController.navigate("summary/$sessionId") { popUpTo("home") }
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
                    onSaveReflection = { mood, tags, notes -> viewModel.saveReflection(sessionId, mood, tags, notes) },
                    onDeleteSession = { viewModel.deleteSession(sessionId) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("history") {
                HistoryScreen(
                    sessions = completedSessions,
                    clipCountsBySession = clipCounts,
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
                    settings = loadedSettings,
                    sessionCount = completedSessions.size,
                    onUpdateSleepGoal = viewModel::updateSleepGoal,
                    onUpdateWakeWindow = viewModel::updateWakeWindow,
                    onUpdateLightAlarmRamp = viewModel::updateLightAlarmRampMinutes,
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

        if (showBottomBar) {
            FloatingBottomBar(
                items = TOP_TABS,
                selectedRoute = currentRoute,
                onSelect = { route ->
                    if (currentRoute != route) {
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
