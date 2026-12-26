package com.sleeppulse.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.ui.theme.SleepColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SleepScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 176.dp,
    strokeWidth: Dp = 13.dp
) {
    val clamped = score.coerceIn(0, 100)
    val animated = remember { Animatable(0f) }

    LaunchedEffect(clamped) {
        animated.animateTo(
            targetValue = clamped / 100f,
            animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
        )
    }

    val accent = when {
        clamped >= 75 -> SleepColors.Sky
        clamped >= 55 -> SleepColors.Sunset
        else -> SleepColors.Rose
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            // Soft outer glow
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
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(this.size.width - stroke, this.size.height - stroke)
            )
            // Value arc
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(SleepColors.Indigo, accent, SleepColors.SunsetSoft)
                ),
                startAngle = 140f,
                sweepAngle = 260f * animated.value,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(this.size.width - stroke, this.size.height - stroke)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "$clamped",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleepColors.TextPrimary
                )
                Text(
                    text = "%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Text(
                text = "Sleep Quality",
                style = MaterialTheme.typography.labelSmall,
                color = SleepColors.TextSecondary
            )
        }
    }
}

@Composable
fun HypnogramChart(
    epochs: List<SleepEpochEntity>,
    modifier: Modifier = Modifier
) {
    if (epochs.isEmpty()) {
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
    val startLabel = TimeFormatter.formatClock(context, epochs.first().timestampMillis)
    val midLabel = TimeFormatter.formatClock(context, epochs[epochs.size / 2].timestampMillis)
    val endLabel = TimeFormatter.formatClock(context, epochs.last().timestampMillis)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .height(146.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Awake", style = MaterialTheme.typography.labelSmall, color = SleepColors.SunsetSoft)
                Text("Light", style = MaterialTheme.typography.labelSmall, color = SleepColors.Sky)
                Text("Deep", style = MaterialTheme.typography.labelSmall, color = SleepColors.Indigo)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(158.dp)
            ) {
                val w = size.width
                val h = size.height
                val topY = h * 0.14f
                val midY = h * 0.50f
                val botY = h * 0.86f
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)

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

                val stepX = if (epochs.size > 1) w / (epochs.size - 1) else w
                val linePath = Path()
                val fillPath = Path()

                val firstY = stageY(epochs.first().stage)
                linePath.moveTo(0f, firstY)
                fillPath.moveTo(0f, h)
                fillPath.lineTo(0f, firstY)

                for (i in 1 until epochs.size) {
                    val prevX = (i - 1) * stepX
                    val currX = i * stepX
                    val prevY = stageY(epochs[i - 1].stage)
                    val currY = stageY(epochs[i].stage)
                    val ctrlX = (prevX + currX) / 2f
                    linePath.cubicTo(ctrlX, prevY, ctrlX, currY, currX, currY)
                    fillPath.cubicTo(ctrlX, prevY, ctrlX, currY, currX, currY)
                }
                fillPath.lineTo((epochs.size - 1) * stepX, h)
                fillPath.close()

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

                // Soft glowing wake marker dot
                val lastX = (epochs.size - 1) * stepX
                val lastY = stageY(epochs.last().stage)
                drawCircle(color = SleepColors.Sunset.copy(alpha = 0.30f), radius = 14f, center = Offset(lastX, lastY))
                drawCircle(color = SleepColors.Sunset, radius = 6.5f, center = Offset(lastX, lastY))
            }
        }
        Spacer(Modifier.height(4.dp))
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

@Composable
fun WeeklyScoreBarChart(
    sessions: List<SleepSessionEntity>,
    modifier: Modifier = Modifier
) {
    val recent = sessions.take(7).reversed()
    if (recent.isEmpty()) return
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        recent.forEach { session ->
            val score = (session.sleepScore ?: 0).coerceIn(0, 100)
            val topColor = when {
                score >= 78 -> SleepColors.Sky
                score >= 58 -> SleepColors.Sunset
                else -> SleepColors.Rose
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextSecondary
                )
                Spacer(Modifier.height(5.dp))
                Canvas(
                    modifier = Modifier
                        .width(20.dp)
                        .height(84.dp)
                ) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.06f),
                        cornerRadius = CornerRadius(14f, 14f),
                        size = size
                    )
                    val fillH = (size.height * (score / 100f)).coerceAtLeast(10f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, topColor.copy(alpha = 0.40f))
                        ),
                        topLeft = Offset(0f, size.height - fillH),
                        size = Size(size.width, fillH),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dayFmt.format(Date(session.startTimeMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.TextMuted
                )
            }
        }
    }
}
