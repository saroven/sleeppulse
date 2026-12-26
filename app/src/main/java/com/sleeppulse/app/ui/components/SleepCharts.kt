package com.sleeppulse.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Closed full-circle Sleep Quality Ring matching the mockup:
 * soft indigo/periwinkle sweeping clockwise into glowing warm sunset peach at the top-right.
 */
@Composable
fun SleepScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 186.dp,
    strokeWidth: Dp = 12.dp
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

    val verdict = SleepStatsHelper.sleepVerdict(clamped)
    val startAngle = -90f
    val maxSweep = 360f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)

            // Soft radial ambient glow behind ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x288B9EFF), Color(0x14FF8A4C), Color.Transparent),
                    center = center,
                    radius = this.size.minDimension * 0.62f
                )
            )
            // Full closed track ring
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = arcSize
            )
            // Glowing periwinkle → sunset peach arc rotated seamlessly from 12 o'clock
            val sweep = maxSweep * arcAnim.value
            val fraction = (sweep / 360f).coerceIn(0.05f, 1f)
            rotate(degrees = startAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to SleepColors.Sunset,
                        fraction * 0.30f to Color(0xFFD6948A),
                        fraction * 0.65f to Color(0xFF9EA2F8),
                        fraction to Color(0xFF7B8DF6),
                        1f to SleepColors.Sunset,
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
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleepColors.TextPrimary
                )
                Text(
                    text = "%",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SleepColors.TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp, start = 1.dp)
                )
            }
            Text(
                text = verdict,
                style = MaterialTheme.typography.bodyMedium,
                color = SleepColors.TextSecondary
            )
        }
    }
}

/**
 * Compact circular ring badge used inside Journal's Recent Nights cards.
 */
@Composable
fun MiniScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    strokeWidth: Dp = 3.5.dp
) {
    val clamped = score.coerceIn(0, 100)
    val accent = if (clamped >= 80) Color(0xFF8B9EFF) else SleepColors.Sunset
    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(stroke / 2f, stroke / 2f)
        drawArc(
            color = Color.White.copy(alpha = 0.08f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
            topLeft = topLeft,
            size = arcSize
        )
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = 360f * (clamped / 100f),
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
            topLeft = topLeft,
            size = arcSize
        )
    }
}

/**
 * Open-canvas Hypnogram matching the target mockup:
 * - No cramped left-side labels
 * - Vertical dashed scrub line + dark floating pill tooltip ("03:15 • Deep")
 * - Lavender → warm peach vertical gradient curve with soft downward glow fill
 * - Subtle right-edge translucent sunset wake-window shaded band
 * - Bottom row: start clock · "• Snore" indicator · end clock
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
                .height(160.dp),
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
    val density = LocalDensity.current
    val revealAnim = remember(smoothed) { Animatable(0f) }
    LaunchedEffect(smoothed) {
        revealAnim.snapTo(0f)
        revealAnim.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
    }

    // Default inspection pin highlights the deepest point until user scrubs
    val defaultIndex = remember(smoothed) {
        val deepIdx = smoothed.indexOfFirst { it.stage == SleepStage.DEEP }
        if (deepIdx in 2..(smoothed.lastIndex - 2)) deepIdx else smoothed.size / 2
    }
    var scrubIndex by remember(smoothed) { mutableStateOf<Int?>(defaultIndex) }

    val startMs = smoothed.first().timestampMillis
    val endMs = smoothed.last().timestampMillis
    val spanMs = (endMs - startMs).coerceAtLeast(1L)

    val startLabel = TimeFormatter.formatClock(context, startMs)
    val endLabel = TimeFormatter.formatClock(context, endMs)
    val hasSnore = clips.any { it.eventType == AudioEventType.SNORE.name }
    val activeEpoch = scrubIndex?.let { smoothed.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val totalWpx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val sIdx = scrubIndex ?: defaultIndex
            val frac = if (smoothed.size > 1) sIdx.toFloat() / (smoothed.size - 1) else 0.5f
            val tooltipWidthDp = 110.dp
            val tooltipWpx = with(density) { tooltipWidthDp.toPx() }
            val desiredLeftPx = (frac * totalWpx - tooltipWpx / 2f).coerceIn(0f, (totalWpx - tooltipWpx).coerceAtLeast(0f))

            // Vertical baseline line behind chart
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 34.dp, bottom = 4.dp)
                    .pointerInput(smoothed) {
                        detectTapGestures { offset ->
                            val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            scrubIndex = (f * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                            if (onSelectClip != null && clips.isNotEmpty()) {
                                val tapMs = startMs + (f * spanMs).toLong()
                                val closest = clips.minByOrNull { abs(it.timestampMillis - tapMs) }
                                if (closest != null && abs(closest.timestampMillis - tapMs) < (spanMs * 0.06f).toLong()) {
                                    onSelectClip(closest)
                                }
                            }
                        }
                    }
                    .pointerInput(smoothed) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            scrubIndex = (f * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topY = h * 0.14f
                val midY = h * 0.52f
                val botY = h * 0.88f

                // Shaded smart wake-up window band at the right edge
                if (wakeWindowMinutes > 0 && spanMs > 60_000L) {
                    val windowFrac = ((wakeWindowMinutes * 60_000f) / spanMs.toFloat()).coerceIn(0.08f, 0.22f)
                    val bandX = w * (1f - windowFrac)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(SleepColors.Sunset.copy(alpha = 0.04f), SleepColors.Sunset.copy(alpha = 0.22f), SleepColors.Sunset.copy(alpha = 0.04f))
                        ),
                        topLeft = Offset(bandX, 0f),
                        size = Size(w - bandX, h)
                    )
                    drawLine(
                        color = SleepColors.Sunset.copy(alpha = 0.35f),
                        start = Offset(bandX, 0f),
                        end = Offset(bandX, h),
                        strokeWidth = 1.5f
                    )
                }

                // Bottom crisp baseline
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, h),
                    end = Offset(w, h),
                    strokeWidth = 1.5f
                )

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

                clipRect(right = w * revealAnim.value) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0x408B9EFF),
                                Color(0x226F75D6),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(SleepColors.SunsetSoft, Color(0xFFB39DFF), Color(0xFF7B8DF6))
                        ),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }

                // Tappable clip dots
                if (revealAnim.value > 0.7f) {
                    clips.forEach { clip ->
                        val cFrac = ((clip.timestampMillis - startMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
                        val cx = cFrac * w
                        val epochIdx = (cFrac * (smoothed.size - 1)).roundToInt().coerceIn(0, smoothed.lastIndex)
                        val cy = stageY(smoothed[epochIdx].stage)
                        val pinColor = when (AudioEventType.fromName(clip.eventType)) {
                            AudioEventType.SNORE -> SleepColors.SunsetSoft
                            AudioEventType.SLEEP_TALK -> SleepColors.Indigo
                            AudioEventType.SOUND_EVENT -> Color(0xFFE0E7FF)
                        }
                        drawCircle(color = pinColor.copy(alpha = 0.28f), radius = 11f, center = Offset(cx, cy))
                        drawCircle(color = pinColor, radius = 4.5f, center = Offset(cx, cy))
                    }
                }

                // Active vertical scrub cursor
                val cursorX = sIdx * stepX
                val cursorY = stageY(smoothed[sIdx].stage)
                drawLine(
                    color = Color.White.copy(alpha = 0.30f),
                    start = Offset(cursorX, 0f),
                    end = Offset(cursorX, h),
                    strokeWidth = 2f
                )
                drawCircle(color = Color(0xFF8B9EFF).copy(alpha = 0.30f), radius = 12f, center = Offset(cursorX, cursorY))
                drawCircle(color = Color(0xFF0A1329), radius = 6f, center = Offset(cursorX, cursorY))
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 6f, center = Offset(cursorX, cursorY), style = Stroke(width = 2.2f))
            }

            // Floating dark pill tooltip above cursor ("03:15 • Deep")
            if (activeEpoch != null) {
                val stageText = when (activeEpoch.stage) {
                    SleepStage.AWAKE -> "Awake"
                    SleepStage.LIGHT -> "Light"
                    SleepStage.DEEP -> "Deep"
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(desiredLeftPx.roundToInt(), 0) }
                        .width(tooltipWidthDp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1A2542))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${TimeFormatter.formatClockCompact(context, activeEpoch.timestampMillis)} • $stageText",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = SleepColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            if (hasSnore) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(5.dp).background(SleepColors.TextSecondary, CircleShape))
                    Text("Snore", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextSecondary)
                }
            }
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
        }
    }
}

/**
 * Open horizontal segmented stage bar matching mockup ("Deep 24% · Light 68% · Awake 8%").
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
                .height(9.dp)
                .clip(RoundedCornerShape(4.5.dp))
                .background(Color.White.copy(alpha = 0.06f)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val dW = (pct.deepPercent / 100f * grow.value).coerceAtLeast(0f)
            val lW = (pct.lightPercent / 100f * grow.value).coerceAtLeast(0f)
            val aW = (pct.awakePercent / 100f * grow.value).coerceAtLeast(0f)
            if (dW > 0.01f) Box(modifier = Modifier.weight(dW).height(9.dp).background(Color(0xFF5D66B8)))
            if (lW > 0.01f) Box(modifier = Modifier.weight(lW).height(9.dp).background(Color(0xFF8B9EFF)))
            if (aW > 0.01f) Box(modifier = Modifier.weight(aW).height(9.dp).background(SleepColors.Sunset))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Deep ${pct.deepPercent}%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8C97F5))
            Text("·", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            Text("Light ${pct.lightPercent}%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EB0CF))
            Text("·", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextMuted)
            Text("Awake ${pct.awakePercent}%", style = MaterialTheme.typography.labelSmall, color = SleepColors.SunsetSoft)
        }
    }
}

enum class TrendMetric { QUALITY, DURATION }

/**
 * Open Journal bar chart matching the target mockup:
 * - Horizontal dashed average line
 * - Highlighted peak bar in warm sunset peach gradient with floating dark "84%" badge
 * - Right-edge compact "±10m" consistency pill resting on the dashed line
 */
@Composable
fun SleepTrendBarChart(
    sessions: List<SleepSessionEntity>,
    metric: TrendMetric,
    consistencyMinutes: Int? = null,
    modifier: Modifier = Modifier
) {
    val ordered = remember(sessions) { sessions.reversed().takeLast(7) }
    if (ordered.isEmpty()) return

    val grow = remember(ordered, metric) { Animatable(0f) }
    LaunchedEffect(ordered, metric) {
        grow.snapTo(0f)
        grow.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow))
    }

    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val values = remember(ordered, metric) {
        ordered.map { s ->
            when (metric) {
                TrendMetric.QUALITY -> (s.sleepScore ?: 0).toFloat()
                TrendMetric.DURATION -> if (s.endTimeMillis != null && s.endTimeMillis > s.startTimeMillis) {
                    (s.endTimeMillis - s.startTimeMillis) / 3_600_000f
                } else 0f
            }
        }
    }
    val maxVal = remember(values, metric) {
        if (metric == TrendMetric.QUALITY) 100f else maxOf(9f, values.maxOrNull() ?: 8f)
    }
    val avgVal = remember(values) { if (values.isNotEmpty()) values.average().toFloat() else 0f }
    val peakIndex = remember(values) { values.indices.maxByOrNull { values[it] } ?: values.lastIndex }
    val peakLabel = remember(values, peakIndex, metric) {
        if (metric == TrendMetric.QUALITY) "${values[peakIndex].roundToInt()}%"
        else String.format(Locale.US, "%.1fh", values[peakIndex])
    }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
        ) {
            val chartTopDp = 28.dp
            val chartHeightDp = 112.dp
            val chartTopPx = with(LocalDensity.current) { chartTopDp.toPx() }
            val chartHeightPx = with(LocalDensity.current) { chartHeightDp.toPx() }
            val avgFrac = (avgVal / maxVal).coerceIn(0.1f, 0.95f)
            val avgLineYdp = with(LocalDensity.current) { (chartTopPx + chartHeightPx * (1f - avgFrac)).toDp() }
            val slotW = maxWidth / ordered.size.coerceAtLeast(1)

            // Dashed horizontal average line
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = chartTopDp)
                    .height(chartHeightDp)
            ) {
                val y = size.height * (1f - avgFrac)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                drawLine(
                    color = Color.White.copy(alpha = 0.20f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.6f,
                    pathEffect = dash
                )
            }

            // Bars + Day labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = chartTopDp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ordered.forEachIndexed { idx, session ->
                    val frac = (values[idx] / maxVal).coerceIn(0.05f, 1f)
                    val isPeak = idx == peakIndex
                    val topColor = if (isPeak) SleepColors.Sunset else Color(0xFF8191F8)
                    val botColor = if (isPeak) Color(0x66FF8A4C) else Color(0x444B5BD2)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(18.dp)
                                .height(chartHeightDp)
                        ) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.05f),
                                cornerRadius = CornerRadius(10f, 10f),
                                size = size
                            )
                            val fillH = (size.height * frac * grow.value).coerceAtLeast(8f)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(topColor, botColor),
                                    startY = size.height - fillH,
                                    endY = size.height
                                ),
                                topLeft = Offset(0f, size.height - fillH),
                                size = Size(size.width, fillH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = dayFmt.format(Date(session.startTimeMillis)),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = SleepColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            // Floating dark pill over peak bar ("84%")
            val peakCenterOffset = (slotW * peakIndex) + (slotW / 2f) - 22.dp
            Surface(
                color = Color(0xFF1A2542),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .offset(x = peakCenterOffset.coerceIn(0.dp, (maxWidth - 46.dp).coerceAtLeast(0.dp)), y = 0.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = peakLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SleepColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Compact consistency badge pinned on right end of dashed average line
            if (consistencyMinutes != null) {
                Surface(
                    color = Color(0xFF28334E),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (avgLineYdp - 11.dp).coerceAtLeast(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "±${consistencyMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SleepColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
