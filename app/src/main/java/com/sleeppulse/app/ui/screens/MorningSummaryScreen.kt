package com.sleeppulse.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.MoodRating
import com.sleeppulse.app.tracking.AudioEventType
import com.sleeppulse.app.tracking.ClipPlaybackState
import com.sleeppulse.app.ui.components.GlassCard
import com.sleeppulse.app.ui.components.HypnogramChart
import com.sleeppulse.app.ui.components.SleepScoreRing
import com.sleeppulse.app.ui.components.StageProportionBar
import com.sleeppulse.app.ui.components.TimeFormatter
import com.sleeppulse.app.ui.components.TwilightBackdrop
import com.sleeppulse.app.ui.theme.SleepColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    val context = LocalContext.current

    DisposableEffect(Unit) {
        onDispose { onStopClipPlayback() }
    }

    TwilightBackdrop {
        if (session == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Session not found", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onBack) { Text("Back") }
                }
            }
            return@TwilightBackdrop
        }

        var mood by remember(session.id) { mutableStateOf(session.moodRating) }
        var tags by remember(session.id) { mutableStateOf(LifestyleTags.parse(session.tags)) }
        var notes by remember(session.id) { mutableStateOf(session.notes) }
        var showReflectSheet by remember { mutableStateOf(false) }

        LaunchedEffect(session.id, session.moodRating, session.tags, session.notes) {
            mood = session.moodRating
            tags = LifestyleTags.parse(session.tags)
            notes = session.notes
        }

        val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
        val asleepMinutes = (session.deepSleepMinutes + session.lightSleepMinutes).toLong()
        val totalMinutes = if (session.endTimeMillis != null) {
            maxOf(0L, (session.endTimeMillis - session.startTimeMillis) / 60_000L)
        } else asleepMinutes + session.awakeMinutes

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Minimal Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = SleepColors.TextPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Morning Summary", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${dateFmt.format(Date(session.startTimeMillis))}, ${session.endTimeMillis?.let { TimeFormatter.formatClock(context, it) } ?: "Now"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SleepColors.TextMuted
                    )
                }
                IconButton(onClick = {
                    onDeleteSession()
                    onBack()
                }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete session", tint = SleepColors.TextMuted)
                }
            }

            // Hero Full-Circle Sleep Score Ring
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                SleepScoreRing(score = session.sleepScore ?: 0, size = 186.dp)
            }

            // Open Hypnogram & Stage Proportion Bar (no card wrapper, matches mockup)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HypnogramChart(
                    epochs = epochs,
                    clips = clips,
                    wakeWindowMinutes = session.wakeWindowMinutes,
                    onSelectClip = { onTogglePlayClip(it) }
                )
                StageProportionBar(
                    deepMinutes = session.deepSleepMinutes,
                    lightMinutes = session.lightSleepMinutes,
                    awakeMinutes = session.awakeMinutes
                )
            }

            // Single bordered 3-column stats card with vertical dividers (matches mockup)
            val asleepMin = asleepMinutes.takeIf { it > 0 } ?: totalMinutes
            val debtMin = asleepMin - 480L
            val debtText = if (debtMin >= 0) "+${debtMin}m" else "${debtMin}m"
            GlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryStat(
                        label = "Sleep Duration",
                        value = TimeFormatter.formatDuration(asleepMin),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    SummaryStat(
                        label = "vs 8h Goal",
                        value = debtText,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    SummaryStat(
                        label = if (clips.isNotEmpty()) "Sounds" else "Deep Sleep",
                        value = if (clips.isNotEmpty()) "${clips.size} Clips" else TimeFormatter.formatDuration(session.deepSleepMinutes.toLong()),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Compact Recorded Audio Clips section
            if (clips.isNotEmpty()) {
                var clipFilter by remember { mutableStateOf<AudioEventType?>(null) }
                val hasMultipleTypes = remember(clips) { clips.map { it.eventType }.distinct().size > 1 }
                val filteredClips = remember(clips, clipFilter) {
                    if (clipFilter == null) clips else clips.filter { it.eventType == clipFilter?.name }
                }

                GlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Captured Sounds", style = MaterialTheme.typography.titleMedium)
                        if (hasMultipleTypes) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = clipFilter == null,
                                    onClick = { clipFilter = null },
                                    label = { Text("All") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.SkyDim,
                                        selectedLabelColor = SleepColors.Sky
                                    )
                                )
                                FilterChip(
                                    selected = clipFilter == AudioEventType.SNORE,
                                    onClick = { clipFilter = AudioEventType.SNORE },
                                    label = { Text("Snore") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.RoseDim,
                                        selectedLabelColor = SleepColors.Rose
                                    )
                                )
                                FilterChip(
                                    selected = clipFilter == AudioEventType.SLEEP_TALK,
                                    onClick = { clipFilter = AudioEventType.SLEEP_TALK },
                                    label = { Text("Talk") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SleepColors.IndigoDim,
                                        selectedLabelColor = SleepColors.Indigo
                                    )
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = filteredClips,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "clips_filter"
                        ) { list ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                list.forEachIndexed { idx, clip ->
                                    val type = AudioEventType.fromName(clip.eventType)
                                    val accent = when (type) {
                                        AudioEventType.SNORE -> SleepColors.SunsetSoft
                                        AudioEventType.SLEEP_TALK -> SleepColors.Indigo
                                        AudioEventType.SOUND_EVENT -> SleepColors.Sky
                                    }
                                    val isPlayingThis = clipPlaybackState.isPlaying && clipPlaybackState.clipId == clip.id
                                    val progress = if (isPlayingThis && clipPlaybackState.durationMs > 0) {
                                        (clipPlaybackState.positionMs.toFloat() / clipPlaybackState.durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(accent.copy(alpha = 0.16f))
                                                        .clickable { onTogglePlayClip(clip) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (isPlayingThis) "Stop" else "Play",
                                                        tint = accent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        "${type.label} • ${TimeFormatter.formatClock(context, clip.timestampMillis)}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = SleepColors.TextPrimary
                                                    )
                                                    Text(
                                                        String.format(Locale.US, "%.1fs • %d dB", clip.durationMillis / 1000.0, clip.peakDb.toInt()),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = SleepColors.TextMuted
                                                    )
                                                }
                                            }
                                            Row {
                                                IconButton(onClick = { onShareClip(clip) }, modifier = Modifier.size(36.dp)) {
                                                    Icon(Icons.Rounded.Share, contentDescription = "Share clip", tint = SleepColors.TextSecondary, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { onDeleteClip(clip) }, modifier = Modifier.size(36.dp)) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete clip", tint = SleepColors.TextMuted, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                        if (isPlayingThis) {
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                                color = accent,
                                                trackColor = SleepColors.Outline
                                            )
                                        }
                                    }
                                    if (idx < list.lastIndex) {
                                        HorizontalDivider(color = SleepColors.Outline)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1-Tap Mood Check-in + Compact Notes Pill with spring bounce
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Morning Mood", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            color = SleepColors.SurfaceElevated,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.clickable { showReflectSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = SleepColors.Sky, modifier = Modifier.size(16.dp))
                                Text(
                                    if (tags.isNotEmpty() || notes.isNotBlank()) "Edit notes" else "Add notes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SleepColors.TextPrimary
                                )
                            }
                        }
                    }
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
                            val scale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                                label = "mood_scale"
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .scale(scale)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) SleepColors.SunsetDim else Color.Transparent)
                                    .clickable {
                                        val newMood = if (selected) null else rating.value
                                        mood = newMood
                                        onSaveReflection(newMood, tags, notes)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = icons[idx],
                                    contentDescription = rating.label,
                                    tint = if (selected) SleepColors.Sunset else SleepColors.TextMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    rating.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) SleepColors.SunsetSoft else SleepColors.TextMuted
                                )
                            }
                        }
                    }
                    if (tags.isNotEmpty() || notes.isNotBlank()) {
                        HorizontalDivider(color = SleepColors.Outline)
                        if (tags.isNotEmpty()) {
                            Text(
                                tags.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = SleepColors.Sky
                            )
                        }
                        if (notes.isNotBlank()) {
                            Text(
                                notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SleepColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        if (showReflectSheet) {
            ModalBottomSheet(
                onDismissRequest = { showReflectSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = SleepColors.SurfaceSolid,
                contentColor = SleepColors.TextPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Tags & Morning Note", style = MaterialTheme.typography.titleLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LifestyleTags.ALL.forEach { tag ->
                            val selected = tag in tags
                            FilterChip(
                                selected = selected,
                                onClick = { tags = if (selected) tags - tag else tags + tag },
                                label = { Text(tag) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepColors.SkyDim,
                                    selectedLabelColor = SleepColors.Sky
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Note") },
                        placeholder = { Text("How did you sleep? Dreams, interruptions...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SleepColors.Sky,
                            unfocusedBorderColor = SleepColors.Outline,
                            focusedLabelColor = SleepColors.Sky
                        )
                    )
                    Button(
                        onClick = {
                            onSaveReflection(mood, tags, notes)
                            showReflectSheet = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SleepColors.Sunset,
                            contentColor = Color(0xFF1A0D05)
                        )
                    ) {
                        Text("Save Note", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SleepColors.TextMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = SleepColors.TextPrimary,
            maxLines = 1
        )
    }
}
