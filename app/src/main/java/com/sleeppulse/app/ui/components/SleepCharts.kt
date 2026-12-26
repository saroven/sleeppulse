package com.sleeppulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    size: Dp = 148.dp,
    strokeWidth: Dp = 12.dp
) {
    val clamped = score.coerceIn(0, 100)
    val accentColor = when {
        clamped >= 80 -> SleepColors.Teal
        clamped >= 60 -> SleepColors.Amber
        else -> SleepColors.Coral
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            drawArc(
                color = SleepColors.SurfaceElevated,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(this.size.width - stroke, this.size.height - stroke)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(SleepColors.Violet, accentColor, SleepColors.Amber)
                ),
                startAngle = 135f,
                sweepAngle = 270f * (clamped / 100f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(this.size.width - stroke, this.size.height - stroke)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                color = SleepColors.TextPrimary
            )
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
                "No detailed stage data recorded for this session.",
                style = MaterialTheme.typography.bodyMedium,
                color = SleepColors.TextMuted
            )
        }
        return
    }

    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val startLabel = timeFmt.format(Date(epochs.first().timestampMillis))
    val midLabel = timeFmt.format(Date(epochs[epochs.size / 2].timestampMillis))
    val endLabel = timeFmt.format(Date(epochs.last().timestampMillis))

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .height(150.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Awake", style = MaterialTheme.typography.labelSmall, color = SleepColors.Amber)
                Text("Light", style = MaterialTheme.typography.labelSmall, color = SleepColors.Teal)
                Text("Deep", style = MaterialTheme.typography.labelSmall, color = SleepColors.Violet)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(156.dp)
            ) {
                val w = size.width
                val h = size.height
                val topY = h * 0.14f
                val midY = h * 0.50f
                val botY = h * 0.86f

                // Subtle horizontal guide lines
                listOf(topY, midY, botY).forEach { y ->
                    drawLine(
                        color = SleepColors.Outline.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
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
                            SleepColors.Amber.copy(alpha = 0.25f),
                            SleepColors.Teal.copy(alpha = 0.18f),
                            SleepColors.Violet.copy(alpha = 0.30f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(SleepColors.Amber, SleepColors.Teal, SleepColors.Violet)
                    ),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )

                // Wake marker dot at end
                val lastX = (epochs.size - 1) * stepX
                val lastY = stageY(epochs.last().stage)
                drawCircle(color = SleepColors.Amber, radius = 8f, center = Offset(lastX, lastY))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.width(46.dp))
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

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            recent.forEach { session ->
                val score = (session.sleepScore ?: 0).coerceIn(0, 100)
                val barColor = when {
                    score >= 80 -> SleepColors.Teal
                    score >= 60 -> SleepColors.Amber
                    else -> SleepColors.Coral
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
                    Spacer(Modifier.height(4.dp))
                    Canvas(
                        modifier = Modifier
                            .width(22.dp)
                            .height(82.dp)
                    ) {
                        drawRoundRect(
                            color = SleepColors.SurfaceElevated,
                            cornerRadius = CornerRadius(10f, 10f),
                            size = size
                        )
                        val fillH = size.height * (score / 100f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(0f, size.height - fillH),
                            size = Size(size.width, fillH),
                            cornerRadius = CornerRadius(10f, 10f)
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
}

@Composable
fun LiveSignalSparkline(
    signals: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(54.dp)) {
        val w = size.width
        val h = size.height
        val bars = 36
        val gap = 4f
        val barWidth = ((w - gap * (bars - 1)) / bars).coerceAtLeast(3f)
        val startIdx = maxOf(0, bars - signals.size)
        for (i in 0 until bars) {
            val v = if (i >= startIdx) signals[i - startIdx].coerceIn(0.05f, 1f) else 0.05f
            val bh = h * v
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (v > 0.65f) SleepColors.Amber else SleepColors.Teal.copy(alpha = 0.78f),
                topLeft = Offset(x, (h - bh) / 2f),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}
