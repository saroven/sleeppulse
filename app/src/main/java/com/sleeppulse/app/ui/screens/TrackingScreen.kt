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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.tracking.AmbientPlaybackState
import com.sleeppulse.app.tracking.LiveTrackingState
import com.sleeppulse.app.ui.components.BreathingPulseOrb
import com.sleeppulse.app.ui.components.SlideToWakeBar
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.delay

@Composable
fun TrackingScreen(
    liveState: LiveTrackingState,
    ambientState: AmbientPlaybackState,
    onStopAmbient: () -> Unit,
    onEndSleep: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var ultraDim by remember { mutableStateOf(false) }
    var currentTimeText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeText = TimeFormatter.formatClockCompact(context, System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val alarmText = if (liveState.targetAlarmMillis > 0L) {
        TimeFormatter.formatWindowRange(context, liveState.targetAlarmMillis, liveState.wakeWindowMinutes)
    } else "--:--"

    val latestSignal = liveState.recentSignals.lastOrNull() ?: 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.NightBlack)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { ultraDim = !ultraDim }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        if (ultraDim) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentTimeText,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.ExtraLight,
                    color = Color(0xFF3E4C66),
                    style = MaterialTheme.typography.displayLarge
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Alarm $alarmText • Tap to brighten",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF28344B)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Minimal top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Minimize",
                            tint = SleepColors.TextMuted
                        )
                    }
                    Text(
                        text = "Tap screen to dim",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF435370)
                    )
                }

                // Center calm bedside clock + breathing orb
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        text = currentTimeText,
                        fontSize = 76.sp,
                        fontWeight = FontWeight.ExtraLight,
                        color = SleepColors.TextPrimary.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.displayLarge
                    )

                    BreathingPulseOrb(
                        signalLevel = latestSignal,
                        color = SleepColors.Sky
                    )

                    Text(
                        text = "Alarm $alarmText",
                        style = MaterialTheme.typography.titleMedium,
                        color = SleepColors.SunsetSoft.copy(alpha = 0.9f)
                    )

                    if (ambientState.isPlaying) {
                        Surface(
                            color = SleepColors.IndigoDim,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.clickable { onStopAmbient() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SleepColors.Indigo, modifier = Modifier.size(16.dp))
                                val rem = ambientState.remainingSeconds
                                val timerTxt = if (rem != null) " • ${rem / 60}m" else ""
                                Text(
                                    text = "${ambientState.sound.label}$timerTxt",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SleepColors.TextPrimary
                                )
                                Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Mute", tint = SleepColors.TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else if (liveState.clipsRecorded > 0) {
                        Text(
                            text = "${liveState.clipsRecorded} sound clip${if (liveState.clipsRecorded > 1) "s" else ""} captured",
                            style = MaterialTheme.typography.labelSmall,
                            color = SleepColors.TextMuted
                        )
                    }
                }

                // Bottom accidental-tap-proof Slide to Wake Up
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SlideToWakeBar(
                        label = "Slide to Wake Up",
                        accent = SleepColors.Sky,
                        onConfirmed = { onEndSleep(liveState.sessionId) }
                    )
                }
            }
        }
    }
}
