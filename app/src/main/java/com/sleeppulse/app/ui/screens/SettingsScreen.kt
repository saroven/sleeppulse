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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.data.preferences.UserSettings
import com.sleeppulse.app.ui.theme.SleepColors
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: UserSettings,
    sessionCount: Int,
    onUpdateSleepGoal: (Float) -> Unit,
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

    val micGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        // Permissions Reliability Checklist
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Reliability & Permissions", style = MaterialTheme.typography.titleMedium)
                PermissionRow("Microphone (sound tracking)", micGranted) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }
                PermissionRow("Notifications (tracking status)", notifGranted) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    )
                }
                PermissionRow("Exact Alarms", exactAlarmGranted) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    }
                }
                PermissionRow("Unrestricted Battery", batteryUnrestricted) {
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

        // Alarm preferences
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Alarm Preferences", style = MaterialTheme.typography.titleMedium)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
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
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SleepColors.Amber)
                        Column {
                            Text("Alarm Tone", style = MaterialTheme.typography.bodyLarge)
                            Text(toneTitle, style = MaterialTheme.typography.bodyMedium, color = SleepColors.TextMuted)
                        }
                    }
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = SleepColors.Amber)
                }

                Column {
                    Text(
                        "Gentle volume fade-in: ${settings.fadeInSeconds}s",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 30, 60, 120).forEach { sec ->
                            FilterChip(
                                selected = settings.fadeInSeconds == sec,
                                onClick = { onUpdateFadeInSeconds(sec) },
                                label = { Text(if (sec == 0) "Off" else "${sec}s") }
                            )
                        }
                    }
                }

                Column {
                    Text(
                        "Snooze duration: ${settings.snoozeMinutes} min",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 9, 10, 15).forEach { min ->
                            FilterChip(
                                selected = settings.snoozeMinutes == min,
                                onClick = { onUpdateSnoozeMinutes(min) },
                                label = { Text("${min}m") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibrate with alarm", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.vibrateOnAlarm,
                        onCheckedChange = onUpdateVibrate
                    )
                }
            }
        }

        // Sleep goal card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    String.format(Locale.US, "Nightly Sleep Goal: %.1f hours", settings.sleepGoalHours),
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = settings.sleepGoalHours,
                    onValueChange = { onUpdateSleepGoal((it * 2).toInt() / 2f) },
                    valueRange = 5f..11f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = SleepColors.Teal,
                        activeTrackColor = SleepColors.Teal
                    )
                )
            }
        }

        // Snore & Sleep-Talk Audio Clips card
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Snore & Sleep-Talk Clips", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Save short WAV clips only on loud sound events",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SleepColors.TextMuted
                        )
                    }
                    Switch(
                        checked = settings.recordAudioClips,
                        onCheckedChange = onUpdateRecordAudioClips
                    )
                }

                if (settings.recordAudioClips) {
                    Column {
                        Text("Detection Sensitivity", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Low", 1 to "Medium", 2 to "High").forEach { (lvl, label) ->
                                FilterChip(
                                    selected = settings.clipSensitivity == lvl,
                                    onClick = { onUpdateClipSensitivity(lvl) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Column {
                        Text("Auto-delete clips older than:", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 14, 30).forEach { days ->
                                FilterChip(
                                    selected = settings.clipRetentionDays == days,
                                    onClick = { onUpdateClipRetentionDays(days) },
                                    label = { Text("${days}d") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Data & Privacy Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Data & Privacy", style = MaterialTheme.typography.titleMedium)
                Text(
                    "100% offline. No data is ever uploaded. When clip recording is enabled, short event clips are stored strictly in private app storage and auto-deleted after ${settings.clipRetentionDays} days. $sessionCount sessions stored locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.TextMuted
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onShareCsv, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Export CSV")
                    }
                    OutlinedButton(onClick = onShareJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Export JSON")
                    }
                }
                OutlinedButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = SleepColors.Coral, modifier = Modifier.size(18.dp))
                    Text("  Clear All Sleep Data", color = SleepColors.Coral)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SleepColors.Surface,
            title = { Text("Delete all sleep history?") },
            text = { Text("This removes all saved sessions, epochs, mood ratings, and notes permanently.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearDialog = false
                    }
                ) {
                    Text("Delete", color = SleepColors.Coral)
                }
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
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted) { onFix() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) SleepColors.Teal else SleepColors.Amber,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            text = if (granted) "Ready" else "Grant",
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) SleepColors.Teal else SleepColors.Amber
        )
    }
}
