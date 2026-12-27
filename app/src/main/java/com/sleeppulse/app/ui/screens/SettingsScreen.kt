package com.sleeppulse.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.data.preferences.UserSettings
import com.sleeppulse.app.ui.alarm.AlarmActivity
import com.sleeppulse.app.ui.components.GlassCard
import com.sleeppulse.app.ui.components.TwilightBackdrop
import com.sleeppulse.app.ui.theme.SleepColors
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: UserSettings,
    sessionCount: Int,
    onUpdateSleepGoal: (Float) -> Unit,
    onUpdateWakeWindow: (Int) -> Unit,
    onUpdateLightAlarmRamp: (Int) -> Unit,
    onUpdateSnoozeMinutes: (Int) -> Unit,
    onUpdateFadeInSeconds: (Int) -> Unit,
    onUpdateVibrate: (Boolean) -> Unit,
    onUpdateAlarmToneUri: (String?) -> Unit,
    onUpdateRecordAudioClips: (Boolean) -> Unit,
    onUpdateClipSensitivity: (Int) -> Unit,
    onUpdateClipRetentionDays: (Int) -> Unit,
    onShareCsv: () -> Unit,
    onShareJson: () -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            onUpdateAlarmToneUri(uri?.toString())
        }
    }

    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
    val exactAlarmGranted = SmartAlarmScheduler.canScheduleExactAlarms(context)
    val pm = context.getSystemService(PowerManager::class.java)
    val batteryUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true

    val toneTitle = remember(settings.alarmToneUri) {
        val uri = settings.alarmToneUri?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        try {
            uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) } ?: "System default"
        } catch (_: Throwable) {
            "System default"
        }
    }

    TwilightBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)

            SectionHeader("RELIABILITY")
            GlassCard {
                Column {
                    StatusRow("Microphone", micGranted) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    }
                    RowDivider()
                    StatusRow("Notifications", notifGranted) {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                        )
                    }
                    RowDivider()
                    StatusRow("Exact Alarms", exactAlarmGranted) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }
                    }
                    RowDivider()
                    StatusRow("Unrestricted Battery", batteryUnrestricted) {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        } catch (_: Throwable) {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                }
            }

            SectionHeader("ALARM")
            GlassCard {
                Column {
                    ValueRow("Alarm tone", toneTitle) {
                        val currentUri = settings.alarmToneUri?.let { Uri.parse(it) }
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Tone")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        }
                        ringtoneLauncher.launch(intent)
                    }
                    RowDivider()
                    ValueRow("Preview alarm", "Test sound & wake UI") {
                        context.startActivity(
                            Intent(context, AlarmActivity::class.java).apply {
                                putExtra(AlarmActivity.EXTRA_PREVIEW_MODE, true)
                            }
                        )
                    }
                RowDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Smart wake window (${if (settings.wakeWindowMinutes == 0) "Off" else "${settings.wakeWindowMinutes}m before"})", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 15, 30, 45, 60).forEach { min ->
                            FilterChip(
                                selected = settings.wakeWindowMinutes == min,
                                onClick = { onUpdateWakeWindow(min) },
                                label = { Text(if (min == 0) "Off" else "${min}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepColors.SunsetDim,
                                    selectedLabelColor = SleepColors.SunsetSoft
                                )
                            )
                        }
                    }
                }
                RowDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Light alarm gradual ramp (${settings.lightAlarmRampMinutes}m)", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Starts at 3% volume and rises smoothly before vibration",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.TextMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5, 10).forEach { min ->
                            FilterChip(
                                selected = settings.lightAlarmRampMinutes == min,
                                onClick = { onUpdateLightAlarmRamp(min) },
                                label = { Text("${min}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepColors.SkyDim,
                                    selectedLabelColor = SleepColors.Sky
                                )
                            )
                        }
                    }
                }
                RowDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Hard alarm fade-in", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 30, 60, 120).forEach { sec ->
                            FilterChip(
                                selected = settings.fadeInSeconds == sec,
                                onClick = { onUpdateFadeInSeconds(sec) },
                                label = { Text(if (sec == 0) "Off" else "${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepColors.SunsetDim,
                                    selectedLabelColor = SleepColors.SunsetSoft
                                )
                            )
                        }
                    }
                }
                RowDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Snooze length", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 9, 10, 15).forEach { min ->
                            FilterChip(
                                selected = settings.snoozeMinutes == min,
                                onClick = { onUpdateSnoozeMinutes(min) },
                                label = { Text("${min}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepColors.SunsetDim,
                                    selectedLabelColor = SleepColors.SunsetSoft
                                )
                            )
                        }
                    }
                }
                RowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibrate with alarm", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.vibrateOnAlarm,
                        onCheckedChange = onUpdateVibrate,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0A1329),
                            checkedTrackColor = SleepColors.Sky
                        )
                    )
                }
            }
        }

        SectionHeader("SOUND CLIPS")
        GlassCard {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Record Snore & Sleep Talk", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Stored locally only, never uploaded",
                            style = MaterialTheme.typography.labelSmall,
                            color = SleepColors.TextMuted
                        )
                    }
                    Switch(
                        checked = settings.recordAudioClips,
                        onCheckedChange = onUpdateRecordAudioClips,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0A1329),
                            checkedTrackColor = SleepColors.Sky
                        )
                    )
                }
                if (settings.recordAudioClips) {
                    RowDivider()
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Sensitivity", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Low", 1 to "Medium", 2 to "High").forEach { (lvl, label) ->
                                FilterChip(
                                    selected = settings.clipSensitivity == lvl,
                                    onClick = { onUpdateClipSensitivity(lvl) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.SkyDim,
                                        selectedLabelColor = SleepColors.Sky
                                    )
                                )
                            }
                        }
                    }
                    RowDivider()
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Auto-delete after", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 14, 30).forEach { days ->
                                FilterChip(
                                    selected = settings.clipRetentionDays == days,
                                    onClick = { onUpdateClipRetentionDays(days) },
                                    label = { Text("${days}d") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.SkyDim,
                                        selectedLabelColor = SleepColors.Sky
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        SectionHeader("SLEEP GOAL")
        GlassCard {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nightly target", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        String.format(Locale.US, "%.1f hours", settings.sleepGoalHours),
                        style = MaterialTheme.typography.labelLarge,
                        color = SleepColors.Sky
                    )
                }
                Slider(
                    value = settings.sleepGoalHours,
                    onValueChange = { onUpdateSleepGoal((it * 2).toInt() / 2f) },
                    valueRange = 5f..11f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = SleepColors.Sky,
                        activeTrackColor = SleepColors.Sky
                    )
                )
            }
        }

        SectionHeader("DATA & PRIVACY")
        GlassCard {
            Column {
                ValueRow("Export CSV", "$sessionCount nights", onShareCsv)
                RowDivider()
                ValueRow("Export JSON", "Includes stages", onShareJson)
                RowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Clear all sleep data", style = MaterialTheme.typography.bodyLarge, color = SleepColors.Rose)
                }
            }
        }
    }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SleepColors.SurfaceSolid,
            title = { Text("Delete all sleep history?") },
            text = { Text("This removes all saved nights, audio clips, moods, and notes permanently.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearDialog = false
                    }
                ) { Text("Delete", color = SleepColors.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = SleepColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = SleepColors.TextMuted,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = SleepColors.Outline, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun StatusRow(label: String, granted: Boolean, onFix: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted) { onFix() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (granted) SleepColors.Sky else SleepColors.Sunset, CircleShape)
            )
            Text(
                text = if (granted) "Ready" else "Fix",
                style = MaterialTheme.typography.labelLarge,
                color = if (granted) SleepColors.Sky else SleepColors.SunsetSoft
            )
        }
    }
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = SleepColors.TextMuted)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SleepColors.TextMuted, modifier = Modifier.size(18.dp))
        }
    }
}
