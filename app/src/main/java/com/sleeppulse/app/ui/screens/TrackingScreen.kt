package com.sleeppulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.tracking.AmbientPlaybackState
import com.sleeppulse.app.tracking.LiveTrackingState
import com.sleeppulse.app.ui.components.LiveSignalSparkline
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrackingScreen(
    liveState: LiveTrackingState,
    ambientState: AmbientPlaybackState,
    onStopAmbient: () -> Unit,
    onEndSleep: (Long) -> Unit,
    onBack: () -> Unit
) {
    var ultraDim by remember { mutableStateOf(false) }
    var currentTimeText by remember { mutableStateOf("") }
    var elapsedText by remember { mutableStateOf("0m") }

    LaunchedEffect(liveState.startTimeMillis) {
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            val now = System.currentTimeMillis()
            currentTimeText = tf.format(Date(now))
            if (liveState.startTimeMillis > 0L) {
                val mins = maxOf(0L, (now - liveState.startTimeMillis) / 60_000L)
                elapsedText = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
            }
            delay(1_000L)
        }
    }

    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val alarmText = if (liveState.targetAlarmMillis > 0L) {
        val start = fmt.format(Date(liveState.targetAlarmMillis - liveState.wakeWindowMinutes * 60_000L))
        val end = fmt.format(Date(liveState.targetAlarmMillis))
        if (liveState.wakeWindowMinutes > 0) "$start – $end" else end
    } else "--:--"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (ultraDim) Color.Black else SleepColors.Background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { ultraDim = !ultraDim }
            .padding(24.dp)
    ) {
        if (ultraDim) {
            // OLED ultra-dim bedside clock
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentTimeText,
                    fontSize = 68.sp,
                    fontWeight = FontWeight.ExtraLight,
                    color = Color(0xFF475569)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Alarm $alarmText • Tap to brighten",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF334155)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = SleepColors.Teal, modifier = Modifier.size(18.dp))
                        Text("Monitoring Sleep", style = MaterialTheme.typography.titleMedium, color = SleepColors.Teal)
                    }
                    Text(
                        "Tap bg to dim",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.TextMuted
                    )
                }

                // Clock & live sensors
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = currentTimeText,
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Light,
                        color = SleepColors.TextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = SleepColors.Amber, modifier = Modifier.size(18.dp))
                        Text("Smart alarm $alarmText", style = MaterialTheme.typography.titleMedium, color = SleepColors.Amber)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Elapsed: $elapsedText • Mode: ${liveState.trackingMode.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SleepColors.TextSecondary
                    )

                    Spacer(Modifier.height(28.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Live Signal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SleepColors.TextSecondary
                                )
                                Text(
                                    "Stage: ${liveState.currentStage.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SleepColors.Teal
                                )
                            }
                            LiveSignalSparkline(signals = liveState.recentSignals)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (liveState.micActive) "Mic: ${liveState.latestAudioDb.toInt()} dB" else "Mic: Off",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.TextMuted
                                )
                                Text(
                                    "Epochs: ${liveState.epochCount} • Snores: ${liveState.snoreEvents} • Clips: ${liveState.clipsRecorded}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.TextMuted
                                )
                            }
                            if (liveState.recordingClipsEnabled && ambientState.isPlaying) {
                                Text(
                                    "Clip capture paused while ambient sound is playing",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.Amber
                                )
                            }
                        }
                    }

                    if (ambientState.isPlaying) {
                        Spacer(Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SleepColors.VioletDim),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SleepColors.Violet)
                                    val rem = ambientState.remainingSeconds
                                    val timerText = if (rem != null) "${rem / 60}m ${rem % 60}s left" else "Playing"
                                    Text(
                                        "${ambientState.sound.label} • $timerText",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = SleepColors.TextPrimary
                                    )
                                }
                                IconButton(onClick = onStopAmbient) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Stop ambient sound", tint = SleepColors.TextPrimary)
                                }
                            }
                        }
                    }
                }

                // Bottom actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onEndSleep(liveState.sessionId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SleepColors.Coral,
                            contentColor = Color(0xFF1F0A0A)
                        )
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("End Sleep & View Summary", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Keep Tracking in Background", color = SleepColors.TextSecondary)
                    }
                }
            }
        }
    }
}
