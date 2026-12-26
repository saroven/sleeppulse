package com.sleeppulse.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.sleeppulse.app.ui.components.MiniScoreRing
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

    val dateFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val consistencyMin = remember(filtered) { SleepStatsHelper.calculateConsistencyMinutes(filtered) }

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
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Clean header: bold Journal + bare Export icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Journal", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp))
                if (sessions.isNotEmpty()) {
                    IconButton(onClick = { showExportSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = "Export",
                            tint = SleepColors.TextSecondary,
                            modifier = Modifier.size(21.dp)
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
                                .background(SleepColors.IndigoDim, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = Color(0xFF91A0FF), modifier = Modifier.size(30.dp))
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
                // Slim 7D | 30D | All pill bar matching mockup
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(Color(0xFF141D35))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(19.dp))
                        .padding(3.dp)
                ) {
                    HistoryRange.entries.forEach { option ->
                        val selected = range == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color(0xFF2E3B5E) else Color.Transparent)
                                .clickable { range = option },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = if (selected) SleepColors.TextPrimary else SleepColors.TextMuted
                            )
                        }
                    }
                }

                // Open Bar Chart (tap chart header to flip Quality / Duration)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            metric = if (metric == TrendMetric.QUALITY) TrendMetric.DURATION else TrendMetric.QUALITY
                        }
                ) {
                    SleepTrendBarChart(
                        sessions = filtered,
                        metric = metric,
                        consistencyMinutes = consistencyMin
                    )
                }

                // Impact Factors cards matching mockup (rounded bordered cards w/ thin progress bar)
                if (tagAverages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Impact Factors", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            tagAverages.forEach { (tag, score) ->
                                val isPositive = score >= 75
                                val accent = if (isPositive) Color(0xFF8B9EFF) else SleepColors.Sunset
                                Surface(
                                    modifier = Modifier
                                        .width(108.dp)
                                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xD9111B33)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SleepColors.TextSecondary,
                                            maxLines = 1
                                        )
                                        Text(
                                            "$score%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth((score / 100f).coerceIn(0.08f, 1f))
                                                    .height(4.dp)
                                                    .background(accent, RoundedCornerShape(2.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Nights — individual separated bordered cards with mini circular ring
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recent Nights", style = MaterialTheme.typography.titleMedium)
                    filtered.forEachIndexed { idx, session ->
                        val durMin = if (session.endTimeMillis != null) {
                            maxOf(0L, (session.endTimeMillis - session.startTimeMillis) / 60_000L)
                        } else 0L
                        val score = session.sleepScore ?: 0
                        val dayLabel = if (idx == 0) "Last Night" else dateFmt.format(Date(session.startTimeMillis))
                        val moodLabel = MoodRating.fromValue(session.moodRating)?.label
                        val clipCount = clipCountsBySession[session.id] ?: 0
                        val sub = buildList {
                            add(TimeFormatter.formatDuration(durMin))
                            if (moodLabel != null) add(moodLabel)
                            if (clipCount > 0) add("$clipCount clip${if (clipCount > 1) "s" else ""}")
                        }.joinToString(" • ")

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .clickable { onOpenSession(session.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xD9111B33)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "$dayLabel • $score%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SleepColors.TextPrimary
                                    )
                                    Text(
                                        sub,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SleepColors.TextMuted
                                    )
                                }
                                MiniScoreRing(score = score)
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
