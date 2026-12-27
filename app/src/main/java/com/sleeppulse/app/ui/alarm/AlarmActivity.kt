package com.sleeppulse.app.ui.alarm

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.sleeppulse.app.MainActivity
import com.sleeppulse.app.SleepPulseApp
import com.sleeppulse.app.alarm.AlarmReceiver
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.tracking.AmbientSoundPlayer
import com.sleeppulse.app.tracking.SleepTrackingService
import com.sleeppulse.app.ui.components.BreathingPulseOrb
import com.sleeppulse.app.ui.components.SlideToWakeBar
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.theme.SleepColors
import com.sleeppulse.app.ui.theme.SleepPulseTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : ComponentActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private var fadeJob: Job? = null
    private var vibrator: Vibrator? = null
    private var sessionId: Long = -1L
    private var wakeReason: String = "Scheduled alarm time"
    private var snoozeMinutes: Int = 9
    private var isPreviewMode: Boolean = false
    private var isLightAlarm: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockScreenWake()
        AmbientSoundPlayer.stop()

        isPreviewMode = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
        isLightAlarm = intent.getBooleanExtra(AlarmReceiver.EXTRA_IS_LIGHT_ALARM, isPreviewMode)
        sessionId = intent.getLongExtra(AlarmReceiver.EXTRA_SESSION_ID, -1L)
        wakeReason = intent.getStringExtra(AlarmReceiver.EXTRA_WAKE_REASON)
            ?: if (isPreviewMode) "Light alarm preview • Slide to close" else "Scheduled alarm time"

        lifecycleScope.launch {
            val settings = (application as SleepPulseApp).repository.settings.first()
            snoozeMinutes = settings.snoozeMinutes
            val rampSeconds = if (isLightAlarm) {
                if (isPreviewMode) 30 else settings.lightAlarmRampMinutes * 60
            } else {
                settings.fadeInSeconds
            }
            startGentleAlarmSound(
                uriString = settings.alarmToneUri,
                fadeInSeconds = rampSeconds,
                initialVolume = if (isLightAlarm) 0.03f else 0.05f
            )
            if (settings.vibrateOnAlarm) {
                if (isLightAlarm && rampSeconds > 10) {
                    // Delay vibration until 60% into the gentle Light Alarm ramp
                    lifecycleScope.launch {
                        delay((rampSeconds * 600L))
                        startVibration()
                    }
                } else {
                    startVibration()
                }
            }
        }

        setContent {
            SleepPulseTheme {
                AlarmScreen(
                    reason = wakeReason,
                    snoozeMinutes = snoozeMinutes,
                    isPreviewMode = isPreviewMode,
                    isLightAlarm = isLightAlarm,
                    onSnooze = { snoozeAlarm() },
                    onDismiss = { dismissAlarm() }
                )
            }
        }
    }

    private fun enableLockScreenWake() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun startGentleAlarmSound(
        uriString: String?,
        fadeInSeconds: Int,
        initialVolume: Float = 0.05f
    ) {
        val uri: Uri = uriString?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                val initVol = if (fadeInSeconds > 0) initialVolume else 1f
                setVolume(initVol, initVol)
                prepare()
                start()
            }
            mediaPlayer = player

            if (fadeInSeconds > 0) {
                fadeJob = lifecycleScope.launch {
                    val steps = maxOf(20, fadeInSeconds * 2)
                    val stepDelay = (fadeInSeconds * 1000L) / steps
                    for (i in 1..steps) {
                        if (!isActive) break
                        val t = i.toFloat() / steps
                        // Smooth quadratic curve so early Light Alarm stays whisper-soft
                        val curved = t * t
                        val vol = (initialVolume + (1f - initialVolume) * curved).coerceIn(0f, 1f)
                        try { player.setVolume(vol, vol) } catch (_: Throwable) { break }
                        delay(stepDelay)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 700, 500, 1200), 0))
    }

    private fun stopOutputs() {
        fadeJob?.cancel()
        fadeJob = null
        try { mediaPlayer?.stop() } catch (_: Throwable) {}
        try { mediaPlayer?.release() } catch (_: Throwable) {}
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
        getSystemService(NotificationManager::class.java)?.cancel(AlarmReceiver.NOTIFICATION_ID)
    }

    private fun snoozeAlarm() {
        stopOutputs()
        if (!isPreviewMode) {
            SmartAlarmScheduler.scheduleExactAlarm(
                this,
                System.currentTimeMillis() + snoozeMinutes * 60_000L,
                sessionId,
                "Snooze alarm (${snoozeMinutes}m)"
            )
        }
        finish()
    }

    private fun dismissAlarm() {
        stopOutputs()
        if (!isPreviewMode) {
            SmartAlarmScheduler.cancelAlarm(this)
            SleepTrackingService.stop(this, wakeReason)
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (sessionId > 0L) putExtra(MainActivity.EXTRA_OPEN_SESSION_ID, sessionId)
            }
            startActivity(mainIntent)
        }
        finish()
    }

    override fun onDestroy() {
        stopOutputs()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PREVIEW_MODE = "extra_preview_mode"
    }
}

@Composable
private fun AlarmScreen(
    reason: String,
    snoozeMinutes: Int,
    isPreviewMode: Boolean = false,
    isLightAlarm: Boolean = false,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val df = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        while (true) {
            val now = System.currentTimeMillis()
            timeText = TimeFormatter.formatClockCompact(context, now)
            dateText = df.format(Date(now))
            delay(1_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.SunriseBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 36.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = SleepColors.Sunset, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        isPreviewMode -> "LIGHT ALARM PREVIEW"
                        isLightAlarm -> "LIGHT ALARM • GENTLE WAKE"
                        else -> "GOOD MORNING"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = SleepColors.SunsetSoft,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = timeText,
                    fontSize = 76.sp,
                    fontWeight = FontWeight.Light,
                    color = SleepColors.TextPrimary,
                    style = MaterialTheme.typography.displayLarge
                )
                Text(text = dateText, style = MaterialTheme.typography.titleMedium, color = SleepColors.TextSecondary)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BreathingPulseOrb(signalLevel = 0.6f, color = SleepColors.Sunset, modifier = Modifier.size(136.dp))
                Surface(color = SleepColors.SunsetDim, shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.labelLarge,
                        color = SleepColors.SunsetSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SlideToWakeBar(
                    label = if (isPreviewMode) "Slide to Close Preview" else "Slide to Dismiss",
                    accent = SleepColors.Sunset,
                    onConfirmed = onDismiss
                )
                if (!isPreviewMode) {
                    TextButton(onClick = onSnooze) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, tint = SleepColors.TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Snooze ${snoozeMinutes} min", color = SleepColors.TextSecondary, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}
