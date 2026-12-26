package com.sleeppulse.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.data.export.ExportShareHelper
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.MoodRating
import com.sleeppulse.app.tracking.SleepStatsHelper
import com.sleeppulse.app.ui.components.GlassCard
import com.sleeppulse.app.ui.components.SleepTrendBarChart
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.components.TrendMetric
import com.sleeppulse.app.ui.components.TwilightBackdrop
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryRange(val label: String, val maxCount: Int?) {
    WEEK("7D", 7),
    MONTH("30D", 30),
    ALL("All", null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<SleepSessionEntity>,
    clipCountsBySession: Map<Long, Int> = emptyMap(),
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
    var range by remember { mutableStateOf(HistoryRange.WEEK) }
    var metric by remember { mutableStateOf(TrendMetric.QUALITY) }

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

    val filtered = remember(sessions, range) {
        val cap = range.maxCount
        if (cap == null) sessions else sessions.take(cap)
    }

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    val avgScore = remember(filtered) {
        val scores = filtered.mapNotNull { it.sleepScore }
        if (scores.isNotEmpty()) scores.average().toInt() else 0
    }
    val avgDurationMin = remember(filtered) {
        val durs = filtered.mapNotNull { s ->
            if (s.endTimeMillis != null && s.endTimeMillis > s.startTimeMillis) {
                (s.endTimeMillis - s.startTimeMillis) / 60_000L
            } else null
        }
        if (durs.isNotEmpty()) durs.average().toLong() else 0L
    }
    val consistencyMin = remember(filtered) {
        SleepStatsHelper.calculateConsistencyMinutes(filtered)
    }

    val tagAverages = remember(filtered) {
        val map = mutableMapOf<String, MutableList<Int>>()
        filtered.forEach { s ->
            val score = s.sleepScore ?: return@forEach
            LifestyleTags.parse(s.tags).forEach { tag ->
                map.getOrPut(tag) { mutableListOf() }.add(score)
            }
        }
        map.entries.map { (tag, vals) -> tag to vals.average().toInt() }.sortedByDescending { it.second }
    }

    TwilightBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                // Range switcher (7D | 30D | All)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SleepColors.Surface)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HistoryRange.entries.forEach { option ->
                        val selected = range == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) SleepColors.SkyDim else Color.Transparent)
                                .clickable { range = option }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SleepColors.Sky else SleepColors.TextSecondary
                            )
                        }
                    }
                }

                // Airy Trend Card with Quality | Duration toggle & Consistency badge
                GlassCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    if (metric == TrendMetric.QUALITY) "Avg Quality" else "Avg Time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.TextMuted
                                )
                                AnimatedContent(
                                    targetState = metric to (avgScore to avgDurationMin),
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "avg_metric"
                                ) { (m, vals) ->
                                    Text(
                                        text = if (m == TrendMetric.QUALITY) "${vals.first}%" else TimeFormatter.formatDuration(vals.second),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = if (m == TrendMetric.QUALITY) SleepColors.Sky else SleepColors.SunsetSoft
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Quality / Duration mini toggle
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SleepColors.SurfaceElevated)
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    listOf(TrendMetric.QUALITY to "Quality", TrendMetric.DURATION to "Time").forEach { (m, lbl) ->
                                        val sel = metric == m
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (sel) SleepColors.SurfaceSolid else Color.Transparent)
                                                .clickable { metric = m }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                lbl,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (sel) SleepColors.TextPrimary else SleepColors.TextMuted
                                            )
                                        }
                                    }
                                }
                                if (consistencyMin != null) {
                                    Surface(
                                        color = SleepColors.IndigoDim,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "±${consistencyMin}m consistency",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = SleepColors.Indigo,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                        SleepTrendBarChart(sessions = filtered, metric = metric)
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
                        filtered.forEachIndexed { idx, session ->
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
                            val clipCount = clipCountsBySession[session.id] ?: 0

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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (clipCount > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(SleepColors.IndigoDim)
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SleepColors.Indigo, modifier = Modifier.size(12.dp))
                                            Text("$clipCount", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = SleepColors.Indigo)
                                        }
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SleepColors.TextMuted)
                                }
                            }
                            if (idx < filtered.lastIndex) {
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
