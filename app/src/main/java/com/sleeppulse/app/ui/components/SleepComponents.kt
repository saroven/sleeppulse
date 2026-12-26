package com.sleeppulse.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 24-hour numbered circular Wake-Up Arc Dial matching the SleepPulse concept mockup:
 * - Inner dark circular dial face with numbered 24h ring (24, 1..23) & major ticks (24, 6, 12, 18)
 * - Seam-free glowing periwinkle-indigo → warm sunset peach arc
 * - Moon icon badge at bedtime start (with time label) & Sun icon badge at wake end (with time label)
 * - Clean center readout: "7:00 AM" + clickable "6:30–7:00 • 30m" pill
 */
@Composable
fun WakeUpArcDial(
    alarmHour: Int,
    alarmMinute: Int,
    wakeWindowMinutes: Int,
    targetAlarmMillis: Long,
    onTimeChanged: (hour: Int, minute: Int) -> Unit,
    onTapCenter: () -> Unit,
    onTapWindowPill: () -> Unit,
    sleepGoalHours: Float = 7.5f,
    modifier: Modifier = Modifier,
    size: Dp = 308.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var lastHapticMinutes by remember { mutableIntStateOf(-1) }
    var isDragging by remember { mutableStateOf(false) }

    val handleScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dial_handle_scale"
    )

    val timeMain = remember(targetAlarmMillis) { TimeFormatter.formatClockCompact(context, targetAlarmMillis) }
    val amPm = remember(targetAlarmMillis) { TimeFormatter.formatAmPm(context, targetAlarmMillis) }
    val wakeShort = remember(targetAlarmMillis) { TimeFormatter.formatClockCompact(context, targetAlarmMillis) }
    val windowText = remember(targetAlarmMillis, wakeWindowMinutes) {
        if (wakeWindowMinutes > 0) {
            "${TimeFormatter.formatWindowRange(context, targetAlarmMillis, wakeWindowMinutes)} • ${wakeWindowMinutes}m"
        } else {
            "Exact alarm"
        }
    }

    // Bedtime derived from target alarm minus sleep goal (clamped cleanly for visual 24h arc)
    val totalWakeMin = (alarmHour * 60 + alarmMinute).coerceIn(0, 1439)
    val goalMin = (sleepGoalHours * 60f).roundToInt().coerceIn(240, 660)
    val bedtimeMin = (totalWakeMin - goalMin + 1440) % 1440
    val bedtimeCal = remember(bedtimeMin) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, bedtimeMin / 60)
            set(Calendar.MINUTE, bedtimeMin % 60)
        }
    }
    val bedtimeLabel = remember(bedtimeMin) { TimeFormatter.formatClockCompact(context, bedtimeCal.timeInMillis) }

    // 24h clock mapping: 24/00:00 at top (-90°), clockwise
    val alarmAngleDeg = (totalWakeMin / 1440f) * 360f - 90f
    val sleepArcSweep = (goalMin / 1440f) * 360f
    val arcStartDeg = alarmAngleDeg - sleepArcSweep

    val windowSweepDeg = if (wakeWindowMinutes > 0) {
        ((wakeWindowMinutes / 1440f) * 360f * 2.1f).coerceIn(10f, 34f)
    } else 0f

    val majorLabelPaint = remember(density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 12.sp.toPx() }
            color = android.graphics.Color.parseColor("#E8EEF9")
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }
    val minorLabelPaint = remember(density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 9.5.sp.toPx() }
            color = android.graphics.Color.parseColor("#7E90B2")
        }
    }
    val bedtimePaint = remember(density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 11.5.sp.toPx() }
            color = android.graphics.Color.parseColor("#9BA8F8")
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }
    val wakePaint = remember(density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 11.5.sp.toPx() }
            color = android.graphics.Color.parseColor("#FF9E64")
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .size(size)
            .pointerInput(alarmHour, alarmMinute) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val ringRadius = minOf(this.size.width, this.size.height) / 2f - 30.dp.toPx()
                var dragAccepted = false
                detectDragGestures(
                    onDragStart = { startPos ->
                        val dist = hypot(startPos.x - center.x, startPos.y - center.y)
                        dragAccepted = dist >= ringRadius * 0.62f && dist <= ringRadius * 1.32f
                        if (dragAccepted) isDragging = true
                    },
                    onDragEnd = {
                        dragAccepted = false
                        isDragging = false
                    },
                    onDragCancel = {
                        dragAccepted = false
                        isDragging = false
                    }
                ) { change, _ ->
                    if (!dragAccepted) return@detectDragGestures
                    change.consume()
                    val pos = change.position
                    val dx = pos.x - center.x
                    val dy = pos.y - center.y
                    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (deg < 0f) deg += 360f
                    val rawMin = ((deg / 360f) * 1440f).roundToInt()
                    val snapped = ((rawMin + 2) / 5 * 5) % 1440
                    if (snapped != lastHapticMinutes) {
                        lastHapticMinutes = snapped
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTimeChanged(snapped / 60, snapped % 60)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val boxPx = with(density) { minOf(maxWidth, maxHeight).toPx() }
        val ringPadPx = with(density) { 28.dp.toPx() }
        val strokePx = with(density) { 10.dp.toPx() }
        val radiusPx = (boxPx - ringPadPx * 2 - strokePx) / 2f

        val startRad = arcStartDeg * (PI / 180.0)
        val endRad = alarmAngleDeg * (PI / 180.0)
        val moonXdp = with(density) { (radiusPx * cos(startRad)).toFloat().toDp() }
        val moonYdp = with(density) { (radiusPx * sin(startRad)).toFloat().toDp() }
        val sunXdp = with(density) { (radiusPx * cos(endRad)).toFloat().toDp() }
        val sunYdp = with(density) { (radiusPx * sin(endRad)).toFloat().toDp() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcSize = Size(radiusPx * 2f, radiusPx * 2f)
            val topLeft = Offset(center.x - radiusPx, center.y - radiusPx)

            // Soft radial glow behind sunset side of dial
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SleepColors.Indigo.copy(alpha = 0.14f),
                        SleepColors.Sunset.copy(alpha = if (isDragging) 0.16f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(
                        center.x + (radiusPx * 0.45f * cos(endRad)).toFloat(),
                        center.y + (radiusPx * 0.45f * sin(endRad)).toFloat()
                    ),
                    radius = radiusPx * 1.15f
                ),
                radius = radiusPx * 1.15f,
                center = center
            )

            // Dark circular inner dial plate (matches mockup's soft raised disc)
            drawCircle(
                color = Color(0xFF0E172E).copy(alpha = 0.85f),
                radius = radiusPx - strokePx * 0.45f,
                center = center
            )

            // Subtle base track around 24h ring
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 6f, cap = StrokeCap.Round)
            )

            // Seam-free rotated sleep arc (periwinkle-indigo → soft violet → warm sunset peach)
            val sweepFraction = (sleepArcSweep / 360f).coerceIn(0.08f, 0.90f)
            rotate(degrees = arcStartDeg, pivot = center) {
                // Soft outer aura
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color(0x558B9EFF),
                        sweepFraction * 0.65f to Color(0x44A78BFA),
                        sweepFraction to Color(0x66FF8A4C),
                        1f to Color(0x66FF8A4C),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = sleepArcSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 14f, cap = StrokeCap.Round)
                )
                // Crisp inner gradient arc
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color(0xFF8191F8),
                        sweepFraction * 0.55f to Color(0xFF9EA0F5),
                        sweepFraction to SleepColors.Sunset,
                        1f to SleepColors.Sunset,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = sleepArcSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Bright sunset smart wake-up window cap
            if (wakeWindowMinutes > 0) {
                drawArc(
                    color = SleepColors.Sunset,
                    startAngle = alarmAngleDeg - windowSweepDeg,
                    sweepAngle = windowSweepDeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 2f, cap = StrokeCap.Round)
                )
            }

            // 24-hour clock ticks and numbers inside the ring (matches mockup exactly)
            val tickOuterR = radiusPx - strokePx - 6f
            val numR = radiusPx - strokePx - 26f
            drawIntoCanvas { canvas ->
                for (hour in 0 until 24) {
                    val deg = (hour / 24f) * 360f - 90f
                    val r = deg * (PI / 180.0)
                    val isMajor = hour % 6 == 0
                    val innerR = tickOuterR - (if (isMajor) 10f else 5f)
                    drawLine(
                        color = Color.White.copy(alpha = if (isMajor) 0.50f else 0.16f),
                        start = Offset(center.x + (innerR * cos(r)).toFloat(), center.y + (innerR * sin(r)).toFloat()),
                        end = Offset(center.x + (tickOuterR * cos(r)).toFloat(), center.y + (tickOuterR * sin(r)).toFloat()),
                        strokeWidth = if (isMajor) 2.5f else 1.2f,
                        cap = StrokeCap.Round
                    )
                    val label = if (hour == 0) "24" else "$hour"
                    val paint = if (isMajor) majorLabelPaint else minorLabelPaint
                    val tx = center.x + (numR * cos(r)).toFloat()
                    val ty = center.y + (numR * sin(r)).toFloat() + (paint.textSize * 0.36f)
                    canvas.nativeCanvas.drawText(label, tx, ty, paint)
                }

                // External bedtime & wake time labels right outside Moon/Sun badges
                val outerLabelR = radiusPx + strokePx + 26f
                val bx = center.x + (outerLabelR * cos(startRad)).toFloat()
                val by = center.y + (outerLabelR * sin(startRad)).toFloat() + 4f
                canvas.nativeCanvas.drawText(bedtimeLabel, bx, by, bedtimePaint)

                val wx = center.x + (outerLabelR * cos(endRad)).toFloat()
                val wy = center.y + (outerLabelR * sin(endRad)).toFloat() + 4f
                canvas.nativeCanvas.drawText(wakeShort, wx, wy, wakePaint)
            }
        }

        // Moon badge on bedtime start of arc
        Box(
            modifier = Modifier
                .offset(x = moonXdp, y = moonYdp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0xFF152042))
                .border(1.5.dp, Color(0xFF91A0FF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Bedtime",
                tint = Color(0xFFE0E7FF),
                modifier = Modifier.size(14.dp)
            )
        }

        // Sun badge on draggable wake end of arc
        Box(
            modifier = Modifier
                .offset(x = sunXdp, y = sunYdp)
                .scale(handleScale)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0xFF28191B))
                .border(1.8.dp, SleepColors.Sunset, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.WbSunny,
                contentDescription = "Wake up",
                tint = SleepColors.SunsetSoft,
                modifier = Modifier.size(15.dp)
            )
        }

        // Clean centered readout matching mockup ("7:00 AM" + "6:30–7:00 • 30m" pill)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onTapCenter() }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = timeMain,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 48.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.0).sp
                    ),
                    color = SleepColors.TextPrimary
                )
                if (amPm.isNotEmpty()) {
                    Text(
                        text = " $amPm",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = SleepColors.TextSecondary,
                        modifier = Modifier.padding(bottom = 9.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1F2B48),
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                    .clickable { onTapWindowPill() }
            ) {
                Text(
                    text = windowText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = SleepColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Glowing Sunset pill button — supports compact centered width (mockup Sleep screen)
 * or full-width (Onboarding CTA), with subtle diffused orange glow and press spring scale.
 */
@Composable
fun GlowButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = SleepColors.Sunset,
    contentColor: Color = Color(0xFF1A0D05),
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
    cornerRadius: Dp = 28.dp,
    height: Dp = 54.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glow_btn_scale"
    )

    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        // Diffused warm glow underneath
        Box(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth(0.84f) else Modifier.width(156.dp))
                .height(height + 10.dp)
                .offset(y = 5.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(containerColor.copy(alpha = 0.36f), Color.Transparent)
                    ),
                    shape = RoundedCornerShape(cornerRadius + 6.dp)
                )
        )
        Surface(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(164.dp))
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = text,
                    color = contentColor,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Sleek dark frosted quick-action pill matching the mockup ('Rain 30m', 'Notes', 'Hybrid').
 */
@Composable
fun QuickActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color = SleepColors.Sky,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pill_scale"
    )
    Row(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xD915203A))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (active) 0.14f else 0.08f),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else SleepColors.TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = SleepColors.TextPrimary.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Accidental-tap-proof Slide to Wake Up / Slide to Dismiss bar.
 */
@Composable
fun SlideToWakeBar(
    label: String,
    accent: Color = SleepColors.Sky,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableStateOf(0f) }
    val thumbSizeDp = 52.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val paddingPx = with(density) { 6.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    val maxDragPx = (trackWidthPx - thumbSizePx - paddingPx * 2).coerceAtLeast(1f)
    val progress = (offsetX.value / maxDragPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(32.dp))
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .padding(6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = (0.76f * (1f - progress * 1.25f)).coerceAtLeast(0f)),
            modifier = Modifier.align(Alignment.Center)
        )

        if (progress > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = ((offsetX.value + thumbSizePx) / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                    .height(thumbSizeDp)
                    .background(accent.copy(alpha = 0.20f), CircleShape)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(accent)
                .pointerInput(maxDragPx) {
                    detectDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (offsetX.value >= maxDragPx * 0.80f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetX.animateTo(maxDragPx, tween(120))
                                    onConfirmed()
                                    offsetX.snapTo(0f)
                                } else {
                                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offsetX.snapTo((offsetX.value + dragAmount.x).coerceIn(0f, maxDragPx))
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = label,
                tint = Color(0xFF0A1329),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun BreathingPulseOrb(
    signalLevel: Float,
    color: Color = SleepColors.Sky,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "breath_orb")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val level = signalLevel.coerceIn(0f, 1f)

    Canvas(modifier = modifier.size(124.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseR = size.minDimension * 0.27f
        val outerR = baseR + breath * 18f + level * 14f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.24f + level * 0.18f), Color.Transparent),
                center = center,
                radius = outerR + 20f
            ),
            radius = outerR + 20f,
            center = center
        )
        drawCircle(
            color = color.copy(alpha = 0.20f + breath * 0.14f),
            radius = outerR,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = color.copy(alpha = 0.65f + breath * 0.25f),
            radius = baseR + breath * 5f,
            center = center,
            style = Stroke(width = 4.5f)
        )
    }
}

data class FloatingNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating translucent pill nav bar matching the mockup:
 * compact rounded dome capsule strictly sliding behind active tab, crisp white active icon + label.
 */
@Composable
fun FloatingBottomBar(
    items: List<FloatingNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 46.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Color(0xEB151F36))
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(31.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp)
        ) {
            val itemWidth = maxWidth / items.size.coerceAtLeast(1)
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                label = "nav_indicator_offset"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF283556))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val selected = selectedRoute == item.route
                    val tint by animateColorAsState(
                        if (selected) Color(0xFFF3F6FC) else Color(0xFF7B8CA9),
                        animationSpec = tween(220),
                        label = "nav_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(item.route) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xD9111B33),
        content = content
    )
}
