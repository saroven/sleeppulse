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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockScreenWake()

        // Silence ambient sleep sound so the alarm is clearly audible
        AmbientSoundPlayer.stop()

        sessionId = intent.getLongExtra(AlarmReceiver.EXTRA_SESSION_ID, -1L)
        wakeReason = intent.getStringExtra(AlarmReceiver.EXTRA_WAKE_REASON) ?: "Scheduled alarm time"

        lifecycleScope.launch {
            val settings = (application as SleepPulseApp).repository.settings.first()
            snoozeMinutes = settings.snoozeMinutes
            startGentleAlarmSound(settings.alarmToneUri, settings.fadeInSeconds)
            if (settings.vibrateOnAlarm) {
                startVibration()
            }
        }

        setContent {
            SleepPulseTheme {
                AlarmScreen(
                    reason = wakeReason,
                    snoozeMinutes = snoozeMinutes,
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
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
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

    private fun startGentleAlarmSound(uriString: String?, fadeInSeconds: Int) {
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
                setVolume(if (fadeInSeconds > 0) 0.05f else 1f, if (fadeInSeconds > 0) 0.05f else 1f)
                prepare()
                start()
            }
            mediaPlayer = player

            if (fadeInSeconds > 0) {
                fadeJob = lifecycleScope.launch {
                    val steps = maxOf(10, fadeInSeconds * 2)
                    val stepDelay = (fadeInSeconds * 1000L) / steps
                    for (i in 1..steps) {
                        if (!isActive) break
                        val vol = (0.05f + 0.95f * (i.toFloat() / steps)).coerceIn(0f, 1f)
                        try {
                            player.setVolume(vol, vol)
                        } catch (_: Throwable) {
                            break
                        }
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
        val pattern = longArrayOf(0, 500, 700, 500, 1200)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopOutputs() {
        fadeJob?.cancel()
        fadeJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
        getSystemService(NotificationManager::class.java)?.cancel(AlarmReceiver.NOTIFICATION_ID)
    }

    private fun snoozeAlarm() {
        stopOutputs()
        val snoozeAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        SmartAlarmScheduler.scheduleExactAlarm(
            this,
            snoozeAt,
            sessionId,
            "Snooze alarm (${snoozeMinutes}m)"
        )
        finish()
    }

    private fun dismissAlarm() {
        stopOutputs()
        SleepTrackingService.stop(this, wakeReason)
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (sessionId > 0L) {
                putExtra(MainActivity.EXTRA_OPEN_SESSION_ID, sessionId)
            }
        }
        startActivity(mainIntent)
        finish()
    }

    override fun onDestroy() {
        stopOutputs()
        super.onDestroy()
    }
}

@Composable
private fun AlarmScreen(
    reason: String,
    snoozeMinutes: Int,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val df = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        while (true) {
            val now = Date()
            timeText = tf.format(now)
            dateText = df.format(now)
            delay(1_000L)
        }
    }

    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF2B1E12), SleepColors.Background, Color(0xFF070B18))
                )
            )
            .padding(horizontal = 28.dp, vertical = 48.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = SleepColors.Amber,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "GOOD MORNING",
                    style = MaterialTheme.typography.labelLarge,
                    color = SleepColors.Amber,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = timeText,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Light,
                    color = SleepColors.TextPrimary
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium,
                    color = SleepColors.TextSecondary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(132.dp)
                        .scale(scale)
                        .background(SleepColors.Amber.copy(alpha = 0.14f), CircleShape)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .background(SleepColors.Amber.copy(alpha = 0.24f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = SleepColors.Amber,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.titleMedium,
                    color = SleepColors.Teal,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Alarm volume is gently fading in",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.TextMuted
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SleepColors.Amber,
                        contentColor = Color(0xFF1A1205)
                    )
                ) {
                    Text("I'm Awake • View Summary", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onSnooze,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Rounded.Snooze, contentDescription = null, tint = SleepColors.TextPrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Snooze ${snoozeMinutes} min", color = SleepColors.TextPrimary, fontSize = 15.sp)
                }
            }
        }
    }
}
