package com.sleeppulse.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.tracking.AudioEventType
import com.sleeppulse.app.tracking.SleepStatsHelper
import com.sleeppulse.app.ui.theme.SleepColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Animated Sleep Quality ring with seam-free rotated sweep gradient, count-up numeral,
 * and qualitative sleep verdict label ("Restorative", "Good", "Fair", "Needs rest").
 */
@Composable
fun SleepScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 186.dp,
    strokeWidth: Dp = 13.dp
) {
    val clamped = score.coerceIn(0, 100)
    val arcAnim = remember { Animatable(0f) }
    val displayScore by animateIntAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "score_count"
    )

    LaunchedEffect(clamped) {
        arcAnim.animateTo(
            targetValue = clamped / 100f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }

    val accent = when {
        clamped >= 75 -> SleepColors.Sky
        clamped >= 55 -> SleepColors.Sunset
        else -> SleepColors.Rose
    }
    val verdict = SleepStatsHelper.sleepVerdict(clamped)
    val startAngle = 140f
    val maxSweep = 260f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)

            // Soft radial inner glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                    center = center,
                    radius = this.size.minDimension * 0.56f
                )
            )
            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = arcSize
            )
            // Seam-free rotated sweep gradient arc
            val sweep = maxSweep * arcAnim.value
            val fraction = (sweep / 360f).coerceIn(0.02f, 0.9f)
            rotate(degrees = startAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to SleepColors.Indigo,
                        fraction * 0.6f to accent,
                        fraction to SleepColors.SunsetSoft,
                        1f to SleepColors.SunsetSoft,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = arcSize
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$displayScore",
                    fontSize = 50.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleepColors.TextPrimary
                )
                Text(
                    text = "%",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(bottom = 10.dp, start = 2.dp)
                )
            }
            Text(
                text = verdict,
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
        }
    }
}

/**
 * Interactive, animated Hypnogram chart with:
 * - Downsampled smoothed cubic spline curve
 * - Smooth left-to-right entrance reveal animation
 * - Touch scrubbing cursor & floating tooltip pill (e.g. "03:15 • Deep")
 * - Subtle shaded smart wake-up window band at the right edge
 * - Overlaid event pin dots where snore / sleep-talk clips occurred
 */
@Composable
fun HypnogramChart(
    epochs: List<SleepEpochEntity>,
    modifier: Modifier = Modifier,
    clips: List<AudioClipEntity> = emptyList(),
    wakeWindowMinutes: Int = 0,
    onSelectClip: ((AudioClipEntity) -> Unit)? = null
) {
    val smoothed = remember(epochs) { SleepStatsHelper.smoothEpochs(epochs, maxPoints = 48) }

    if (smoothed.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "No detailed stage data recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = SleepColors.TextMuted
            )
        }
        return
    }

    val context = LocalContext.current
    val revealAnim = remember(smoothed) { Animatable(0f) }
    LaunchedEffect(smoothed) {
        revealAnim.snapTo(0f)
        revealAnim.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
    }

    var scrubIndex by remember(smoothed) { mutableStateOf<Int?>(null) }

    val startMs = smoothed.first().timestampMillis
    val endMs = smoothed.last().timestampMillis
    val spanMs = (endMs - startMs).coerceAtLeast(1L)

    val startLabel = TimeFormatter.formatClock(context, startMs)
    val midLabel = TimeFormatter.formatClock(context, smoothed[smoothed.size / 2].timestampMillis)
    val endLabel = TimeFormatter.formatClock(context, endMs)

    val activeEpoch = scrubIndex?.let { smoothed.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Floating tooltip bar above chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            if (activeEpoch != null) {
                val stageText = when (activeEpoch.stage) {
                    SleepStage.AWAKE -> "Awake"
                    SleepStage.LIGHT -> "Light Sleep"
                    SleepStage.DEEP -> "Deep Sleep"
                }
                val stageColor = when (activeEpoch.stage) {
                    SleepStage.AWAKE -> SleepColors.SunsetSoft
                    SleepStage.LIGHT -> SleepColors.Sky
                    SleepStage.DEEP -> SleepColors.Indigo
                }
                Surface(
                    color = SleepColors.SurfaceSolid,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "${TimeFormatter.formatClock(context, activeEpoch.timestampMillis)} • $stageText",
                        style = MaterialTheme.typography.labelSmall,
                        color = stageColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = "Drag graph to inspect sleep phases",
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextMuted
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .height(142.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Awake", style = MaterialTheme.typography.labelSmall, color = SleepColors.SunsetSoft)
                Text("Light", style = MaterialTheme.typography.labelSmall, color = SleepColors.Sky)
                Text("Deep", style = MaterialTheme.typography.labelSmall, color = SleepColors.Indigo)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(152.dp)
                    .pointerInput(smoothed) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (frac * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                            scrubIndex = if (scrubIndex == idx) null else idx

                            // Also trigger nearest clip playback if tapped close to a clip marker
                            if (onSelectClip != null && clips.isNotEmpty()) {
                                val tapMs = startMs + (frac * spanMs).toLong()
                                val closest = clips.minByOrNull { kotlin.math.abs(it.timestampMillis - tapMs) }
                                if (closest != null && kotlin.math.abs(closest.timestampMillis - tapMs) < (spanMs * 0.05f).toLong()) {
                                    onSelectClip(closest)
                                }
                            }
                        }
                    }
                    .pointerInput(smoothed) {
                        detectHorizontalDragGestures(
                            onDragEnd = { },
                            onDragCancel = { scrubIndex = null }
                        ) { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            scrubIndex = (frac * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topY = h * 0.14f
                val midY = h * 0.50f
                val botY = h * 0.86f
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)

                // Shaded smart wake-up window band at the right edge
                if (wakeWindowMinutes > 0 && spanMs > 60_000L) {
                    val windowFrac = ((wakeWindowMinutes * 60_000f) / spanMs.toFloat()).coerceIn(0.05f, 0.25f)
                    val bandX = w * (1f - windowFrac)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, SleepColors.Sunset.copy(alpha = 0.16f)),
                            startX = bandX,
                            endX = w
                        ),
                        topLeft = Offset(bandX, 0f),
                        size = Size(w - bandX, h)
                    )
                }

                // Dashed guide lines
                listOf(topY, midY, botY).forEach { y ->
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f,
                        pathEffect = dash
                    )
                }

                fun stageY(stage: SleepStage): Float = when (stage) {
                    SleepStage.AWAKE -> topY
                    SleepStage.LIGHT -> midY
                    SleepStage.DEEP -> botY
                }

                val stepX = if (smoothed.size > 1) w / (smoothed.size - 1) else w
                val linePath = Path()
                val fillPath = Path()

                val firstY = stageY(smoothed.first().stage)
                linePath.moveTo(0f, firstY)
                fillPath.moveTo(0f, h)
                fillPath.lineTo(0f, firstY)

                for (i in 1 until smoothed.size) {
                    val prevX = (i - 1) * stepX
                    val currX = i * stepX
                    val prevY = stageY(smoothed[i - 1].stage)
                    val currY = stageY(smoothed[i].stage)
                    val ctrlX = (prevX + currX) / 2f
                    linePath.cubicTo(ctrlX, prevY, ctrlX, currY, currX, currY)
                    fillPath.cubicTo(ctrlX, prevY, ctrlX, currY, currX, currY)
                }
                fillPath.lineTo((smoothed.size - 1) * stepX, h)
                fillPath.close()

                // Reveal curve smoothly left to right
                clipRect(right = w * revealAnim.value) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                SleepColors.Sky.copy(alpha = 0.28f),
                                SleepColors.Indigo.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(SleepColors.SunsetSoft, SleepColors.Sky, SleepColors.Indigo)
                        ),
                        style = Stroke(width = 5.5f, cap = StrokeCap.Round)
                    )
                }

                // Event pin dots for recorded snore / sleep-talk clips
                if (revealAnim.value > 0.7f) {
                    clips.forEach { clip ->
                        val frac = ((clip.timestampMillis - startMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
                        val x = frac * w
                        val epochIdx = (frac * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                        val y = stageY(smoothed[epochIdx].stage)
                        val pinColor = when (AudioEventType.fromName(clip.eventType)) {
                            AudioEventType.SNORE -> SleepColors.Rose
                            AudioEventType.SLEEP_TALK -> SleepColors.Indigo
                            AudioEventType.SOUND_EVENT -> SleepColors.SunsetSoft
                        }
                        drawCircle(color = pinColor.copy(alpha = 0.32f), radius = 10f, center = Offset(x, y))
                        drawCircle(color = pinColor, radius = 4.5f, center = Offset(x, y))
                    }
                }

                // Active scrubbing cursor
                val sIdx = scrubIndex
                if (sIdx != null) {
                    val x = sIdx * stepX
                    val y = stageY(smoothed[sIdx].stage)
                    drawLine(
                        color = Color.White.copy(alpha = 0.38f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 2f
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.26f), radius = 13f, center = Offset(x, y))
                    drawCircle(color = Color.White, radius = 5.5f, center = Offset(x, y))
                } else if (revealAnim.value > 0.95f) {
                    // Glowing wake marker dot at end
                    val lastX = (smoothed.size - 1) * stepX
                    val lastY = stageY(smoothed.last().stage)
                    drawCircle(color = SleepColors.Sunset.copy(alpha = 0.30f), radius = 14f, center = Offset(lastX, lastY))
                    drawCircle(color = SleepColors.Sunset, radius = 6.5f, center = Offset(lastX, lastY))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.width(44.dp))
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            Spacer(Modifier.weight(1f))
            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            Spacer(Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
        }
    }
}

/**
 * Animated horizontal stacked proportion bar for Deep / Light / Awake sleep phases.
 */
@Composable
fun StageProportionBar(
    deepMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int,
    modifier: Modifier = Modifier
) {
    val pct = remember(deepMinutes, lightMinutes, awakeMinutes) {
        SleepStatsHelper.calculateStagePercentages(deepMinutes, lightMinutes, awakeMinutes)
    }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(deepMinutes, lightMinutes, awakeMinutes) {
        grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.06f)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val dW = (pct.deepPercent / 100f * grow.value).coerceAtLeast(0f)
            val lW = (pct.lightPercent / 100f * grow.value).coerceAtLeast(0f)
            val aW = (pct.awakePercent / 100f * grow.value).coerceAtLeast(0f)
            if (dW > 0.01f) {
                Box(modifier = Modifier.weight(dW).height(10.dp).background(SleepColors.Indigo))
            }
            if (lW > 0.01f) {
                Box(modifier = Modifier.weight(lW).height(10.dp).background(SleepColors.Sky))
            }
            if (aW > 0.01f) {
                Box(modifier = Modifier.weight(aW).height(10.dp).background(SleepColors.SunsetSoft))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StageLegendDot("Deep ${pct.deepPercent}%", SleepColors.Indigo)
            StageLegendDot("Light ${pct.lightPercent}%", SleepColors.Sky)
            StageLegendDot("Awake ${pct.awakePercent}%", SleepColors.SunsetSoft)
        }
    }
}

@Composable
private fun StageLegendDot(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(7.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextSecondary)
    }
}

enum class TrendMetric { QUALITY, DURATION }

/**
 * Animated rounded gradient bar chart supporting 7D / 30D / All slices and Quality / Duration mode.
 */
@Composable
fun SleepTrendBarChart(
    sessions: List<SleepSessionEntity>,
    metric: TrendMetric,
    modifier: Modifier = Modifier
) {
    val ordered = remember(sessions) { sessions.reversed().takeLast(14) }
    if (ordered.isEmpty()) return

    val grow = remember(ordered, metric) { Animatable(0f) }
    LaunchedEffect(ordered, metric) {
        grow.snapTo(0f)
        grow.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow))
    }

    val dayFmt = SimpleDateFormat(if (ordered.size <= 7) "EEE" else "d", Locale.getDefault())
    val maxHours = remember(ordered) {
        val maxDur = ordered.maxOfOrNull { s ->
            if (s.endTimeMillis != null && s.endTimeMillis > s.startTimeMillis) {
                (s.endTimeMillis - s.startTimeMillis) / 3_600_000f
            } else 8f
        } ?: 8f
        maxOf(8f, maxDur)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(136.dp),
        horizontalArrangement = Arrangement.spacedBy(if (ordered.size <= 7) 12.dp else 5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ordered.forEach { session ->
            val score = (session.sleepScore ?: 0).coerceIn(0, 100)
            val durHours = if (session.endTimeMillis != null && session.endTimeMillis > session.startTimeMillis) {
                (session.endTimeMillis - session.startTimeMillis) / 3_600_000f
            } else 0f

            val frac = when (metric) {
                TrendMetric.QUALITY -> score / 100f
                TrendMetric.DURATION -> (durHours / maxHours).coerceIn(0f, 1f)
            }
            val valueLabel = when (metric) {
                TrendMetric.QUALITY -> "$score"
                TrendMetric.DURATION -> String.format(Locale.US, "%.1f", durHours)
            }
            val topColor = when {
                metric == TrendMetric.DURATION && durHours >= 7f -> SleepColors.Sky
                metric == TrendMetric.DURATION -> SleepColors.SunsetSoft
                score >= 78 -> SleepColors.Sky
                score >= 58 -> SleepColors.Sunset
                else -> SleepColors.Rose
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (ordered.size <= 8) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SleepColors.TextSecondary
                    )
                    Spacer(Modifier.height(5.dp))
                }
                Canvas(
                    modifier = Modifier
                        .width(if (ordered.size <= 7) 20.dp else 10.dp)
                        .height(86.dp)
                ) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.06f),
                        cornerRadius = CornerRadius(14f, 14f),
                        size = size
                    )
                    val fillH = (size.height * frac * grow.value).coerceAtLeast(8f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, topColor.copy(alpha = 0.35f))
                        ),
                        topLeft = Offset(0f, size.height - fillH),
                        size = Size(size.width, fillH),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dayFmt.format(Date(session.startTimeMillis)),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = SleepColors.TextMuted
                )
            }
        }
    }
}
