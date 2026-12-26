package com.sleeppulse.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.data.preferences.UserSettings
import com.sleeppulse.app.domain.AmbientSound
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.TrackingMode
import com.sleeppulse.app.tracking.AmbientPlaybackState
import com.sleeppulse.app.ui.theme.SleepColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: UserSettings,
    lastSession: SleepSessionEntity?,
    ambientState: AmbientPlaybackState,
    preSleepTags: Set<String>,
    isTracking: Boolean,
    onUpdateAlarmTime: (Int, Int) -> Unit,
    onUpdateWakeWindow: (Int) -> Unit,
    onUpdateTrackingMode: (TrackingMode) -> Unit,
    onToggleRecordClips: (Boolean) -> Unit,
    onToggleAmbient: (AmbientSound) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetAmbientFadeTimer: (Int) -> Unit,
    onTogglePreSleepTag: (String) -> Unit,
    onStartSleep: () -> Unit,
    onOpenTracking: () -> Unit,
    onOpenSession: (Long) -> Unit
) {
    val context = LocalContext.current
    var showTimePicker by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onStartSleep()
        onOpenTracking()
    }

    val nextAlarmMs = remember(settings.alarmHour, settings.alarmMinute) {
        SmartAlarmScheduler.nextAlarmMillis(settings.alarmHour, settings.alarmMinute)
    }
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val alarmText = fmt.format(Date(nextAlarmMs))
    val windowStartText = fmt.format(Date(nextAlarmMs - settings.wakeWindowMinutes * 60_000L))
    val hoursUntil = ((nextAlarmMs - System.currentTimeMillis()) / 3_600_000f).coerceAtLeast(0f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("SleepPulse", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (isTracking) "Tracking active" else "Ready for restful sleep",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isTracking) SleepColors.Teal else SleepColors.TextSecondary
                )
            }
            if (lastSession != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SleepColors.SurfaceElevated,
                    modifier = Modifier.clickable { onOpenSession(lastSession.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(SleepColors.Teal, CircleShape)
                        )
                        Text(
                            text = "Last: ${lastSession.sleepScore ?: 0}",
                            style = MaterialTheme.typography.labelLarge,
                            color = SleepColors.TextPrimary
                        )
                    }
                }
            }
        }

        // Main Smart Alarm Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SleepColors.Outline, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(SleepColors.SurfaceElevated.copy(alpha = 0.5f), SleepColors.Surface)
                        )
                    )
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = SleepColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (settings.wakeWindowMinutes > 0) "SMART WAKE-UP WINDOW" else "ALARM TIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.Amber,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = alarmText,
                    style = MaterialTheme.typography.displayLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showTimePicker = true }
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                Text(
                    text = if (settings.wakeWindowMinutes > 0) {
                        "Wakes gently between $windowStartText and $alarmText"
                    } else {
                        "Tap time to adjust alarm"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.Teal
                )

                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format(Locale.US, "In %.1f hours", hoursUntil),
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextMuted
                )

                Spacer(Modifier.height(18.dp))

                // Wake-up Window Selector
                Text(
                    "Wake-up window",
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextSecondary,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 15, 30, 45).forEach { minutes ->
                        val selected = settings.wakeWindowMinutes == minutes
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateWakeWindow(minutes) },
                            label = {
                                Text(
                                    if (minutes == 0) "Off" else "${minutes}m",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SleepColors.AmberDim,
                                selectedLabelColor = SleepColors.Amber
                            )
                        )
                    }
                }
            }
        }

        // Primary Start Sleep CTA
        Button(
            onClick = {
                if (isTracking) {
                    onOpenTracking()
                } else {
                    val missing = mutableListOf<String>()
                    if (settings.trackingMode != TrackingMode.ACCELEROMETER &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                    ) {
                        missing.add(Manifest.permission.RECORD_AUDIO)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        missing.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (missing.isNotEmpty()) {
                        permissionLauncher.launch(missing.toTypedArray())
                    } else {
                        onStartSleep()
                        onOpenTracking()
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isTracking) SleepColors.Teal else SleepColors.Amber,
                contentColor = Color(0xFF15120A)
            )
        ) {
            Icon(
                imageVector = if (isTracking) Icons.Rounded.Bedtime else Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isTracking) "Open Sleep Monitor" else "Start Sleep",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Tracking Mode Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tracking Mode", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrackingMode.entries.forEach { mode ->
                        val selected = settings.trackingMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) SleepColors.Teal else SleepColors.Outline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onUpdateTrackingMode(mode) },
                            color = if (selected) SleepColors.TealDim else SleepColors.SurfaceElevated
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (mode) {
                                        TrackingMode.HYBRID -> Icons.Rounded.GraphicEq
                                        TrackingMode.ACCELEROMETER -> Icons.Rounded.Sensors
                                        TrackingMode.MICROPHONE -> Icons.Rounded.Mic
                                    },
                                    contentDescription = null,
                                    tint = if (selected) SleepColors.Teal else SleepColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) SleepColors.Teal else SleepColors.TextPrimary
                                )
                            }
                        }
                    }
                }
                Text(
                    settings.trackingMode.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.TextMuted
                )

                if (settings.trackingMode != TrackingMode.ACCELEROMETER) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SleepColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Snore & Sleep-Talk Clips", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Local only • auto-deleted after ${settings.clipRetentionDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = SleepColors.TextMuted
                            )
                        }
                        Switch(
                            checked = settings.recordAudioClips,
                            onCheckedChange = onToggleRecordClips
                        )
                    }
                }
            }
        }

        // Ambient Sleep-Aid Sounds Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Ambient Sleep Aid", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (ambientState.isPlaying) {
                                val rem = ambientState.remainingSeconds
                                val timerTxt = if (rem != null) " • ${rem / 60}m ${rem % 60}s left" else " • Continuous"
                                "Playing ${ambientState.sound.label}$timerTxt"
                            } else {
                                "Synthesized offline sounds with fade-out"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (ambientState.isPlaying) SleepColors.Violet else SleepColors.TextMuted
                        )
                    }
                    if (ambientState.isPlaying) {
                        IconButton(onClick = { onToggleAmbient(ambientState.sound) }) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop sound", tint = SleepColors.Coral)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmbientSound.entries.filter { it != AmbientSound.OFF }.forEach { sound ->
                        val playing = ambientState.isPlaying && ambientState.sound == sound
                        val preferred = !ambientState.isPlaying && settings.defaultAmbientSound == sound
                        FilterChip(
                            selected = playing || preferred,
                            onClick = { onToggleAmbient(sound) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(sound.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (playing) SleepColors.VioletDim else SleepColors.SurfaceElevated,
                                selectedLabelColor = if (playing) SleepColors.Violet else SleepColors.TextPrimary
                            )
                        )
                    }
                }

                // Fade-out timer chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Timer:", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextSecondary)
                    listOf(0, 15, 30, 45, 60).forEach { min ->
                        val selected = settings.ambientFadeTimerMinutes == min
                        FilterChip(
                            selected = selected,
                            onClick = { onSetAmbientFadeTimer(min) },
                            label = { Text(if (min == 0) "∞" else "${min}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SleepColors.VioletDim,
                                selectedLabelColor = SleepColors.Violet
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Volume", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextSecondary)
                    Slider(
                        value = settings.ambientVolume,
                        onValueChange = onSetAmbientVolume,
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = SleepColors.Violet,
                            activeTrackColor = SleepColors.Violet
                        )
                    )
                    Text(
                        "${(settings.ambientVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.TextSecondary
                    )
                }
            }
        }

        // Pre-sleep Lifestyle Tags Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tonight's Sleep Notes", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tag habits affecting tonight's sleep (saved with your session).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.TextMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LifestyleTags.ALL.forEach { tag ->
                        val selected = tag in preSleepTags
                        FilterChip(
                            selected = selected,
                            onClick = { onTogglePreSleepTag(tag) },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SleepColors.AmberDim,
                                selectedLabelColor = SleepColors.Amber
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = settings.alarmHour,
            initialMinute = settings.alarmMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = SleepColors.Surface,
            title = { Text("Set Wake-Up Time", color = SleepColors.TextPrimary) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = state)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateAlarmTime(state.hour, state.minute)
                        showTimePicker = false
                    }
                ) {
                    Text("Save", color = SleepColors.Amber)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = SleepColors.TextSecondary)
                }
            }
        )
    }
}
