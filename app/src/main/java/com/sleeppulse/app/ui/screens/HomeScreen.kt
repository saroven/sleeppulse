package com.sleeppulse.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.sleeppulse.app.ui.components.QuickActionPill
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.components.WakeUpArcDial
import com.sleeppulse.app.ui.theme.SleepColors
import java.util.Locale

private enum class HomeSheet { SOUND, NOTES, MODE }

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
    var activeSheet by remember { mutableStateOf<HomeSheet?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onStartSleep()
        onOpenTracking()
    }

    val nextAlarmMs = remember(settings.alarmHour, settings.alarmMinute) {
        SmartAlarmScheduler.nextAlarmMillis(settings.alarmHour, settings.alarmMinute)
    }
    val minutesUntil = ((nextAlarmMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
    val durationUntilText = "In ${TimeFormatter.formatDuration(minutesUntil)}"

    val soundLabel = when {
        ambientState.isPlaying -> "${ambientState.sound.label.substringBefore(" ")} • ${if (ambientState.fadeTimerMinutes > 0) "${ambientState.fadeTimerMinutes}m" else "∞"}"
        settings.defaultAmbientSound != AmbientSound.OFF -> settings.defaultAmbientSound.label.substringBefore(" ")
        else -> "Sound"
    }
    val notesLabel = if (preSleepTags.isNotEmpty()) "${preSleepTags.size} tag${if (preSleepTags.size > 1) "s" else ""}" else "Notes"
    val modeLabel = settings.trackingMode.label

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.BackgroundBrush)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 104.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isTracking) "Sleep Active" else "Tonight",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = if (isTracking) "Monitoring in background" else durationUntilText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isTracking) SleepColors.Sky else SleepColors.TextSecondary
                    )
                }
                if (lastSession != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SleepColors.Surface,
                        modifier = Modifier
                            .border(1.dp, SleepColors.Outline, RoundedCornerShape(20.dp))
                            .clickable { onOpenSession(lastSession.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(SleepColors.Sky, CircleShape)
                            )
                            Text(
                                text = "Last ${lastSession.sleepScore ?: 0}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = SleepColors.TextPrimary
                            )
                        }
                    }
                }
            }

            // Hero Circular Wake-Up Arc Dial
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WakeUpArcDial(
                    alarmHour = settings.alarmHour,
                    alarmMinute = settings.alarmMinute,
                    wakeWindowMinutes = settings.wakeWindowMinutes,
                    targetAlarmMillis = nextAlarmMs,
                    onTimeChanged = onUpdateAlarmTime,
                    onTapCenter = { showTimePicker = true },
                    size = 272.dp
                )
                Text(
                    text = "Drag dial or tap time to adjust",
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextMuted
                )
            }

            // Bottom Controls Cluster: 3 Pills + 1 Hero Start Button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionPill(
                        icon = Icons.Rounded.GraphicEq,
                        label = soundLabel,
                        active = ambientState.isPlaying || settings.defaultAmbientSound != AmbientSound.OFF,
                        accent = SleepColors.Indigo,
                        onClick = { activeSheet = HomeSheet.SOUND },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionPill(
                        icon = Icons.Rounded.EditNote,
                        label = notesLabel,
                        active = preSleepTags.isNotEmpty(),
                        accent = SleepColors.SunsetSoft,
                        onClick = { activeSheet = HomeSheet.NOTES },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionPill(
                        icon = when (settings.trackingMode) {
                            TrackingMode.ACCELEROMETER -> Icons.Rounded.Sensors
                            TrackingMode.MICROPHONE -> Icons.Rounded.Mic
                            TrackingMode.HYBRID -> Icons.Rounded.Bedtime
                        },
                        label = modeLabel,
                        active = true,
                        accent = SleepColors.Sky,
                        onClick = { activeSheet = HomeSheet.MODE },
                        modifier = Modifier.weight(1f)
                    )
                }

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
                        .height(60.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTracking) SleepColors.Sky else SleepColors.Sunset,
                        contentColor = Color(0xFF1A0D05)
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
            }
        }
    }

    // Exact Time Picker Dialog
    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = settings.alarmHour,
            initialMinute = settings.alarmMinute,
            is24Hour = TimeFormatter.is24Hour(context)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = SleepColors.SurfaceSolid,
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
                ) { Text("Save", color = SleepColors.Sunset) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = SleepColors.TextSecondary)
                }
            }
        )
    }

    // Progressive Disclosure Bottom Sheets
    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SleepColors.SurfaceSolid,
            contentColor = SleepColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (activeSheet) {
                    HomeSheet.SOUND -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Sleep Sounds", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    if (ambientState.isPlaying) "Playing ${ambientState.sound.label}" else "Offline synthesized ambience",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (ambientState.isPlaying) SleepColors.Indigo else SleepColors.TextMuted
                                )
                            }
                            if (ambientState.isPlaying) {
                                TextButton(onClick = { onToggleAmbient(ambientState.sound) }) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = SleepColors.Rose, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop", color = SleepColors.Rose)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val soundItems = listOf(
                                AmbientSound.RAIN to Icons.Rounded.WaterDrop,
                                AmbientSound.OCEAN to Icons.Rounded.Waves,
                                AmbientSound.BROWN_NOISE to Icons.Rounded.GraphicEq,
                                AmbientSound.WHITE_NOISE to Icons.Rounded.WindPower
                            )
                            soundItems.forEach { (sound, icon) ->
                                val playing = ambientState.isPlaying && ambientState.sound == sound
                                val chosen = !ambientState.isPlaying && settings.defaultAmbientSound == sound
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onToggleAmbient(sound) },
                                    color = when {
                                        playing -> SleepColors.IndigoDim
                                        chosen -> SleepColors.SurfaceElevated
                                        else -> SleepColors.Surface
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = sound.label,
                                            tint = if (playing || chosen) SleepColors.Indigo else SleepColors.TextSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = sound.label.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (playing || chosen) SleepColors.TextPrimary else SleepColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Fade-out timer", style = MaterialTheme.typography.labelLarge, color = SleepColors.TextSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0, 15, 30, 45, 60).forEach { min ->
                                    val selected = settings.ambientFadeTimerMinutes == min
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetAmbientFadeTimer(min) },
                                        label = { Text(if (min == 0) "∞" else "${min}m") },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SleepColors.IndigoDim,
                                            selectedLabelColor = SleepColors.Indigo
                                        )
                                    )
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Volume", style = MaterialTheme.typography.labelLarge, color = SleepColors.TextSecondary)
                                Text(
                                    String.format(Locale.US, "%d%%", (settings.ambientVolume * 100).toInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.Indigo
                                )
                            }
                            Slider(
                                value = settings.ambientVolume,
                                onValueChange = onSetAmbientVolume,
                                valueRange = 0.05f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SleepColors.Indigo,
                                    activeTrackColor = SleepColors.Indigo
                                )
                            )
                        }
                    }

                    HomeSheet.NOTES -> {
                        Text("Pre-Sleep Notes", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Tag habits from today so you can see how they affect your sleep quality.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SleepColors.TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LifestyleTags.ALL.forEach { tag ->
                                val selected = tag in preSleepTags
                                FilterChip(
                                    selected = selected,
                                    onClick = { onTogglePreSleepTag(tag) },
                                    label = { Text(tag) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.SunsetDim,
                                        selectedLabelColor = SleepColors.SunsetSoft
                                    )
                                )
                            }
                        }
                    }

                    HomeSheet.MODE -> {
                        Text("Tracking & Smart Window", style = MaterialTheme.typography.titleLarge)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Wake-up window", style = MaterialTheme.typography.labelLarge, color = SleepColors.TextSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0, 15, 30, 45).forEach { min ->
                                    FilterChip(
                                        selected = settings.wakeWindowMinutes == min,
                                        onClick = { onUpdateWakeWindow(min) },
                                        label = { Text(if (min == 0) "Off" else "${min}m") },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SleepColors.SunsetDim,
                                            selectedLabelColor = SleepColors.SunsetSoft
                                        )
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Detection method", style = MaterialTheme.typography.labelLarge, color = SleepColors.TextSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TrackingMode.entries.forEach { mode ->
                                    val selected = settings.trackingMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onUpdateTrackingMode(mode) },
                                        color = if (selected) SleepColors.SkyDim else SleepColors.Surface
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (mode) {
                                                    TrackingMode.HYBRID -> Icons.Rounded.Bedtime
                                                    TrackingMode.ACCELEROMETER -> Icons.Rounded.Sensors
                                                    TrackingMode.MICROPHONE -> Icons.Rounded.Mic
                                                },
                                                contentDescription = null,
                                                tint = if (selected) SleepColors.Sky else SleepColors.TextSecondary
                                            )
                                            Text(
                                                mode.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) SleepColors.Sky else SleepColors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                settings.trackingMode.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SleepColors.TextMuted
                            )
                        }

                        if (settings.trackingMode != TrackingMode.ACCELEROMETER) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SleepColors.Surface)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Record Snore & Sleep-Talk Clips", style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "Private local storage • auto-deleted after ${settings.clipRetentionDays}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SleepColors.TextMuted
                                    )
                                }
                                Switch(
                                    checked = settings.recordAudioClips,
                                    onCheckedChange = onToggleRecordClips,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF0A1329),
                                        checkedTrackColor = SleepColors.Sky
                                    )
                                )
                            }
                        }
                    }

                    null -> Unit
                }
            }
        }
    }
}
