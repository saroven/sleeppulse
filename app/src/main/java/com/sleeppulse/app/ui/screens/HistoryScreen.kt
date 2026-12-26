package com.sleeppulse.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleeppulse.app.data.export.ExportShareHelper
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.MoodRating
import com.sleeppulse.app.ui.components.GlassCard
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.components.WeeklyScoreBarChart
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<SleepSessionEntity>,
    onOpenSession: (Long) -> Unit,
    onShareCsv: () -> Unit,
    onShareJson: () -> Unit,
    onBuildCsv: suspend () -> String,
    onBuildJson: suspend () -> String,
    onSeedSampleWeek: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExportSheet by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = onBuildCsv()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                exportStatus = "CSV saved"
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onBuildJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                exportStatus = "JSON saved"
            }
        }
    }

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    val avgScore = remember(sessions) {
        val scores = sessions.mapNotNull { it.sleepScore }
        if (scores.isNotEmpty()) scores.average().toInt() else 0
    }
    val avgDurationMin = remember(sessions) {
        val durs = sessions.mapNotNull { s ->
            if (s.endTimeMillis != null && s.endTimeMillis > s.startTimeMillis) {
                (s.endTimeMillis - s.startTimeMillis) / 60_000L
            } else null
        }
        if (durs.isNotEmpty()) durs.average().toLong() else 0L
    }

    val tagAverages = remember(sessions) {
        val map = mutableMapOf<String, MutableList<Int>>()
        sessions.forEach { s ->
            val score = s.sleepScore ?: return@forEach
            LifestyleTags.parse(s.tags).forEach { tag ->
                map.getOrPut(tag) { mutableListOf() }.add(score)
            }
        }
        map.entries.map { (tag, vals) -> tag to vals.average().toInt() }.sortedByDescending { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.BackgroundBrush)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(top = 18.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Minimal header with compact Export action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Journal", style = MaterialTheme.typography.headlineMedium)
            if (sessions.isNotEmpty()) {
                IconButton(
                    onClick = { showExportSheet = true },
                    modifier = Modifier
                        .size(40.dp)
                        .background(SleepColors.Surface, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.IosShare,
                        contentDescription = "Export",
                        tint = SleepColors.Sky,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (exportStatus != null) {
            Text(exportStatus!!, style = MaterialTheme.typography.labelSmall, color = SleepColors.Sky)
        }

        if (sessions.isEmpty()) {
            GlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(SleepColors.SkyDim, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = SleepColors.Sky, modifier = Modifier.size(30.dp))
                    }
                    Text("No nights logged yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Track tonight on the Sleep tab, or load a sample week to preview trends and exports.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SleepColors.TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onSeedSampleWeek,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SleepColors.Sunset,
                            contentColor = Color(0xFF1A0D05)
                        )
                    ) {
                        Text("Load Sample Week", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            // Airy weekly trend card
            GlassCard {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Avg Quality", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
                            Text("$avgScore%", style = MaterialTheme.typography.displaySmall, color = SleepColors.Sky)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Avg Time", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
                            Text(TimeFormatter.formatDuration(avgDurationMin), style = MaterialTheme.typography.displaySmall, color = SleepColors.TextPrimary)
                        }
                    }
                    WeeklyScoreBarChart(sessions = sessions)
                }
            }

            // Compact horizontal Tag Impact strip
            if (tagAverages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tagAverages.forEach { (tag, score) ->
                        val tint = when {
                            score >= 78 -> SleepColors.Sky
                            score >= 60 -> SleepColors.SunsetSoft
                            else -> SleepColors.Rose
                        }
                        Surface(
                            color = SleepColors.Surface,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tag, style = MaterialTheme.typography.labelLarge, color = SleepColors.TextPrimary)
                                Text("$score%", style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                        }
                    }
                }
            }

            // Slim borderless Nights list
            Text("Recent Nights", style = MaterialTheme.typography.titleMedium, color = SleepColors.TextSecondary)
            GlassCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    sessions.forEachIndexed { idx, session ->
                        val durMin = if (session.endTimeMillis != null) {
                            maxOf(0L, (session.endTimeMillis - session.startTimeMillis) / 60_000L)
                        } else 0L
                        val score = session.sleepScore ?: 0
                        val scoreColor = when {
                            score >= 78 -> SleepColors.Sky
                            score >= 58 -> SleepColors.Sunset
                            else -> SleepColors.Rose
                        }
                        val moodLabel = MoodRating.fromValue(session.moodRating)?.label

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSession(session.id) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(scoreColor.copy(alpha = 0.14f), CircleShape)
                                ) {
                                    Text(
                                        "$score",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = scoreColor
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        dateFmt.format(Date(session.startTimeMillis)),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val sub = buildList {
                                        add(TimeFormatter.formatDuration(durMin))
                                        if (moodLabel != null) add(moodLabel)
                                    }.joinToString(" • ")
                                    Text(
                                        sub,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SleepColors.TextMuted
                                    )
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SleepColors.TextMuted)
                        }
                        if (idx < sessions.lastIndex) {
                            HorizontalDivider(
                                color = SleepColors.Outline,
                                modifier = Modifier.padding(start = 74.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SleepColors.SurfaceSolid,
            contentColor = SleepColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Export Sleep History", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Export all ${sessions.size} nights in CSV or JSON format.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SleepColors.TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                ExportRow(Icons.Rounded.Download, "Save CSV to device") {
                    showExportSheet = false
                    saveCsvLauncher.launch(ExportShareHelper.suggestedFileName("csv"))
                }
                ExportRow(Icons.Rounded.Download, "Save JSON to device (with sleep stages)") {
                    showExportSheet = false
                    saveJsonLauncher.launch(ExportShareHelper.suggestedFileName("json"))
                }
                ExportRow(Icons.Rounded.Share, "Share CSV") {
                    showExportSheet = false
                    onShareCsv()
                }
                ExportRow(Icons.Rounded.Share, "Share JSON") {
                    showExportSheet = false
                    onShareJson()
                }
            }
        }
    }
}

@Composable
private fun ExportRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = SleepColors.Surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = SleepColors.Sky, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
