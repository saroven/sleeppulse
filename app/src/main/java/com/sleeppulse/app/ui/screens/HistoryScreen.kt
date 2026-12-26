package com.sleeppulse.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.sleeppulse.app.ui.components.WeeklyScoreBarChart
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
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
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = onBuildCsv()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                exportStatus = "CSV saved successfully"
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onBuildJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                exportStatus = "JSON saved successfully"
            }
        }
    }

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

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
        if (durs.isNotEmpty()) durs.average().toInt() else 0
    }

    // Compute average sleep score per lifestyle tag
    val tagAverages = remember(sessions) {
        val map = mutableMapOf<String, MutableList<Int>>()
        sessions.forEach { s ->
            val score = s.sleepScore ?: return@forEach
            LifestyleTags.parse(s.tags).forEach { tag ->
                map.getOrPut(tag) { mutableListOf() }.add(score)
            }
        }
        map.entries
            .map { (tag, vals) -> tag to vals.average().toInt() }
            .sortedByDescending { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Sleep Journal", style = MaterialTheme.typography.headlineMedium)

        if (sessions.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = SleepColors.Teal,
                        modifier = Modifier.size(44.dp)
                    )
                    Text("No sleep sessions yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Start tracking tonight from the Sleep tab, or load a sample week to preview charts, tag insights, and CSV/JSON exports.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SleepColors.TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onSeedSampleWeek,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SleepColors.Teal,
                            contentColor = Color(0xFF06201E)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Load Sample Week", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            // Overview card
            Card(
                colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Avg Score", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
                            Text("$avgScore", style = MaterialTheme.typography.displaySmall, color = SleepColors.Teal)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Avg Duration", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
                            Text(
                                "${avgDurationMin / 60}h ${avgDurationMin % 60}m",
                                style = MaterialTheme.typography.displaySmall,
                                color = SleepColors.Amber
                            )
                        }
                    }
                    WeeklyScoreBarChart(sessions = sessions)
                }
            }

            // Export CSV/JSON card
            Card(
                colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Sleep History", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Save to device or share your full sleep log (${sessions.size} nights).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SleepColors.TextMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveCsvLauncher.launch(ExportShareHelper.suggestedFileName("csv")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save CSV")
                        }
                        OutlinedButton(
                            onClick = { saveJsonLauncher.launch(ExportShareHelper.suggestedFileName("json")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save JSON")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onShareCsv,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SleepColors.SurfaceElevated)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = SleepColors.Amber)
                            Spacer(Modifier.width(4.dp))
                            Text("Share CSV", color = SleepColors.TextPrimary)
                        }
                        Button(
                            onClick = onShareJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SleepColors.SurfaceElevated)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = SleepColors.Teal)
                            Spacer(Modifier.width(4.dp))
                            Text("Share JSON", color = SleepColors.TextPrimary)
                        }
                    }
                    if (exportStatus != null) {
                        Text(exportStatus!!, style = MaterialTheme.typography.labelSmall, color = SleepColors.Teal)
                    }
                }
            }

            // Lifestyle tag impact insights
            if (tagAverages.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tag Impact Insights", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tagAverages.forEach { (tag, score) ->
                                val tint = when {
                                    score >= 80 -> SleepColors.Teal
                                    score >= 68 -> SleepColors.Amber
                                    else -> SleepColors.Coral
                                }
                                Surface(
                                    color = SleepColors.SurfaceElevated,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "$tag: $score",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tint,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Session List
            Text("Recent Nights", style = MaterialTheme.typography.titleMedium)
            sessions.forEach { session ->
                val durMin = if (session.endTimeMillis != null) {
                    maxOf(0L, (session.endTimeMillis - session.startTimeMillis) / 60_000L)
                } else 0L
                val score = session.sleepScore ?: 0
                val scoreColor = when {
                    score >= 80 -> SleepColors.Teal
                    score >= 60 -> SleepColors.Amber
                    else -> SleepColors.Coral
                }
                val moodLabel = MoodRating.fromValue(session.moodRating)?.label
                val parsedTags = LifestyleTags.parse(session.tags)

                Card(
                    colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSession(session.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(scoreColor.copy(alpha = 0.16f), CircleShape)
                            ) {
                                Text(
                                    "$score",
                                    fontWeight = FontWeight.Bold,
                                    color = scoreColor
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    dateFmt.format(Date(session.startTimeMillis)),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "${timeFmt.format(Date(session.startTimeMillis))} – ${session.endTimeMillis?.let { timeFmt.format(Date(it)) } ?: ""} • ${durMin / 60}h ${durMin % 60}m",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SleepColors.TextSecondary
                                )
                                val meta = buildList {
                                    if (moodLabel != null) add(moodLabel)
                                    if (parsedTags.isNotEmpty()) add(parsedTags.take(2).joinToString(", "))
                                }.joinToString(" • ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SleepColors.Amber
                                    )
                                }
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SleepColors.TextMuted)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
