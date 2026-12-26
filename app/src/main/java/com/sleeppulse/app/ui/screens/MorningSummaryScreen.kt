package com.sleeppulse.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.MoodRating
import com.sleeppulse.app.tracking.AudioEventType
import com.sleeppulse.app.tracking.ClipPlaybackState
import com.sleeppulse.app.ui.components.HypnogramChart
import com.sleeppulse.app.ui.components.SleepScoreRing
import com.sleeppulse.app.ui.theme.SleepColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorningSummaryScreen(
    session: SleepSessionEntity?,
    epochs: List<SleepEpochEntity>,
    clips: List<AudioClipEntity>,
    clipPlaybackState: ClipPlaybackState,
    onTogglePlayClip: (AudioClipEntity) -> Unit,
    onStopClipPlayback: () -> Unit,
    onShareClip: (AudioClipEntity) -> Unit,
    onDeleteClip: (AudioClipEntity) -> Unit,
    onSaveReflection: (Int?, Set<String>, String) -> Unit,
    onDeleteSession: () -> Unit,
    onBack: () -> Unit
) {
    DisposableEffect(Unit) {
        onDispose { onStopClipPlayback() }
    }
    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SleepColors.Background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Session not found", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    var mood by remember(session.id) { mutableStateOf(session.moodRating) }
    var tags by remember(session.id) { mutableStateOf(LifestyleTags.parse(session.tags)) }
    var notes by remember(session.id) { mutableStateOf(session.notes) }
    var savedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(session.id, session.moodRating, session.tags, session.notes) {
        mood = session.moodRating
        tags = LifestyleTags.parse(session.tags)
        notes = session.notes
    }

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val durationMin = if (session.endTimeMillis != null) {
        maxOf(0L, (session.endTimeMillis - session.startTimeMillis) / 60_000L)
    } else {
        (session.deepSleepMinutes + session.lightSleepMinutes + session.awakeMinutes).toLong()
    }
    val durStr = "${durationMin / 60}h ${durationMin % 60}m"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SleepColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = SleepColors.TextPrimary)
                }
                Column {
                    Text("Sleep Summary", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${dateFmt.format(Date(session.startTimeMillis))} • ${timeFmt.format(Date(session.startTimeMillis))} – ${session.endTimeMillis?.let { timeFmt.format(Date(it)) } ?: "Now"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.TextSecondary
                    )
                }
            }
            IconButton(onClick = {
                onDeleteSession()
                onBack()
            }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete session", tint = SleepColors.TextMuted)
            }
        }

        // Score & wake reason card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SleepScoreRing(score = session.sleepScore ?: 0)
                if (session.wakeReason.isNotBlank()) {
                    Surface(
                        color = SleepColors.TealDim,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = session.wakeReason,
                            style = MaterialTheme.typography.labelLarge,
                            color = SleepColors.Teal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Metrics Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("In Bed", durStr, SleepColors.TextPrimary, Modifier.weight(1f))
            MetricTile("Deep", "${session.deepSleepMinutes}m", SleepColors.Violet, Modifier.weight(1f))
            MetricTile("Light", "${session.lightSleepMinutes}m", SleepColors.Teal, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Awake", "${session.awakeMinutes}m", SleepColors.Amber, Modifier.weight(1f))
            MetricTile("Snore Events", "${session.snoreEventsCount}", SleepColors.Coral, Modifier.weight(1f))
            MetricTile("Mode", session.trackingMode.lowercase().replaceFirstChar { it.uppercase() }, SleepColors.TextSecondary, Modifier.weight(1f))
        }

        // Hypnogram Chart Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sleep Stages", style = MaterialTheme.typography.titleMedium)
                HypnogramChart(epochs = epochs)
            }
        }

        // Recorded Snore & Sleep-Talk Clips Card
        if (clips.isNotEmpty()) {
            var clipFilter by remember { mutableStateOf<AudioEventType?>(null) }
            val filteredClips = remember(clips, clipFilter) {
                if (clipFilter == null) clips else clips.filter { it.eventType == clipFilter?.name }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recorded Clips (${clips.size})", style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SleepColors.Amber, modifier = Modifier.size(18.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = clipFilter == null,
                            onClick = { clipFilter = null },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = clipFilter == AudioEventType.SNORE,
                            onClick = { clipFilter = AudioEventType.SNORE },
                            label = { Text("Snore") }
                        )
                        FilterChip(
                            selected = clipFilter == AudioEventType.SLEEP_TALK,
                            onClick = { clipFilter = AudioEventType.SLEEP_TALK },
                            label = { Text("Sleep Talk") }
                        )
                    }

                    if (filteredClips.isEmpty()) {
                        Text(
                            "No ${clipFilter?.label?.lowercase() ?: ""} clips in this night.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SleepColors.TextMuted
                        )
                    } else {
                        filteredClips.forEach { clip ->
                            val type = AudioEventType.fromName(clip.eventType)
                            val badgeColor = when (type) {
                                AudioEventType.SNORE -> SleepColors.Coral
                                AudioEventType.SLEEP_TALK -> SleepColors.Violet
                                AudioEventType.SOUND_EVENT -> SleepColors.Amber
                            }
                            val isPlayingThis = clipPlaybackState.isPlaying && clipPlaybackState.clipId == clip.id
                            val progress = if (isPlayingThis && clipPlaybackState.durationMs > 0) {
                                (clipPlaybackState.positionMs.toFloat() / clipPlaybackState.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            Surface(
                                color = SleepColors.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            IconButton(
                                                onClick = { onTogglePlayClip(clip) },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .background(badgeColor.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isPlayingThis) "Stop" else "Play",
                                                    tint = badgeColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "${type.label} • ${timeFmt.format(Date(clip.timestampMillis))}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = badgeColor
                                                )
                                                Text(
                                                    text = "${(clip.durationMillis / 1000.0).let { String.format(Locale.US, "%.1fs", it) }} • Peak ${clip.peakDb.toInt()} dB",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SleepColors.TextSecondary
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { onShareClip(clip) }) {
                                                Icon(
                                                    Icons.Rounded.Share,
                                                    contentDescription = "Share clip",
                                                    tint = SleepColors.TextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteClip(clip) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete clip",
                                                    tint = SleepColors.TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isPlayingThis) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth().height(4.dp),
                                            color = badgeColor,
                                            trackColor = SleepColors.Outline
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Morning Mood Rating & Lifestyle Tags Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How did you wake up?", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val icons = listOf(
                        Icons.Rounded.SentimentVeryDissatisfied,
                        Icons.Rounded.SentimentDissatisfied,
                        Icons.Rounded.SentimentNeutral,
                        Icons.Rounded.SentimentSatisfied,
                        Icons.Rounded.SentimentVerySatisfied
                    )
                    MoodRating.entries.forEachIndexed { idx, rating ->
                        val selected = mood == rating.value
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SleepColors.AmberDim else Color.Transparent)
                                .clickable {
                                    mood = if (selected) null else rating.value
                                    savedFeedback = false
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = icons[idx],
                                contentDescription = rating.label,
                                tint = if (selected) SleepColors.Amber else SleepColors.TextMuted,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                rating.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) SleepColors.Amber else SleepColors.TextMuted
                            )
                        }
                    }
                }

                Text("Lifestyle Tags", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LifestyleTags.ALL.forEach { tag ->
                        val selected = tag in tags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                tags = if (selected) tags - tag else tags + tag
                                savedFeedback = false
                            },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SleepColors.TealDim,
                                selectedLabelColor = SleepColors.Teal
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        savedFeedback = false
                    },
                    label = { Text("Morning notes") },
                    placeholder = { Text("Dreams, interruptions, room temperature...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SleepColors.Amber,
                        unfocusedBorderColor = SleepColors.Outline,
                        focusedLabelColor = SleepColors.Amber
                    )
                )

                Button(
                    onClick = {
                        onSaveReflection(mood, tags, notes)
                        savedFeedback = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (savedFeedback) SleepColors.Teal else SleepColors.Amber,
                        contentColor = Color(0xFF14110A)
                    )
                ) {
                    if (savedFeedback) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Saved", fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Save Mood, Tags & Note", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SleepColors.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = accent)
        }
    }
}
