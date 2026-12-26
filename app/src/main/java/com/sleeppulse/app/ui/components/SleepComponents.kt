package com.sleeppulse.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive circular Wake-Up Arc Dial showing target alarm time and glowing
 * smart wake-up window segment. Drag the handle around the circle in 5-minute steps
 * or tap the center time to open an exact picker.
 */
@Composable
fun WakeUpArcDial(
    alarmHour: Int,
    alarmMinute: Int,
    wakeWindowMinutes: Int,
    targetAlarmMillis: Long,
    onTimeChanged: (hour: Int, minute: Int) -> Unit,
    onTapCenter: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 264.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var lastHapticMinutes by remember { mutableIntStateOf(-1) }

    val timeMain = remember(targetAlarmMillis) { TimeFormatter.formatClockCompact(context, targetAlarmMillis) }
    val amPm = remember(targetAlarmMillis) { TimeFormatter.formatAmPm(context, targetAlarmMillis) }
    val windowText = remember(targetAlarmMillis, wakeWindowMinutes) {
        if (wakeWindowMinutes > 0) {
            TimeFormatter.formatWindowRange(context, targetAlarmMillis, wakeWindowMinutes)
        } else {
            "Exact alarm"
        }
    }

    // Map 24h day onto full 360-degree dial (00:00 at top = -90 deg)
    val totalMin = (alarmHour * 60 + alarmMinute).coerceIn(0, 1439)
    val angleDeg = (totalMin / 1440f) * 360f - 90f
    val windowSweepDeg = if (wakeWindowMinutes > 0) (wakeWindowMinutes / 1440f) * 360f * 2.2f else 0f // subtle visual prominence
    val dialStroke = 10.dp

    // Gentle glowing arc spanning 8h sleep estimate leading into target alarm
    val sleepArcSweep = 120f

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(alarmHour, alarmMinute) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                detectDragGestures { change, _ ->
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
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val strokePx = dialStroke.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = arcSize.width / 2f

            // Subtle ambient outer glow behind sunset arc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SleepColors.Sunset.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = radius + 28f
                )
            )

            // Full track ring
            drawArc(
                color = Color.White.copy(alpha = 0.07f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Main serene sleep-to-wake arc ending at target alarm
            val mainStart = angleDeg - sleepArcSweep
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        SleepColors.Indigo.copy(alpha = 0.35f),
                        SleepColors.Sky,
                        SleepColors.Sunset
                    )
                ),
                startAngle = mainStart,
                sweepAngle = sleepArcSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Smart wake-up window highlight segment right before alarm
            if (wakeWindowMinutes > 0) {
                val safeSweep = windowSweepDeg.coerceIn(10f, 45f)
                drawArc(
                    color = SleepColors.Sunset.copy(alpha = 0.35f),
                    startAngle = angleDeg - safeSweep,
                    sweepAngle = safeSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx + 14f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = SleepColors.Sunset,
                    startAngle = angleDeg - safeSweep,
                    sweepAngle = safeSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Draggable sunset handle dot
            val rad = angleDeg * (PI / 180.0)
            val handleCenter = Offset(
                center.x + (radius * cos(rad)).toFloat(),
                center.y + (radius * sin(rad)).toFloat()
            )
            drawCircle(
                color = SleepColors.Sunset.copy(alpha = 0.28f),
                radius = 22f,
                center = handleCenter
            )
            drawCircle(
                color = SleepColors.Sunset,
                radius = 12f,
                center = handleCenter
            )
            drawCircle(
                color = Color(0xFFFFE4D1),
                radius = 5f,
                center = handleCenter
            )
        }

        // Center clickable readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onTapCenter() }
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Text(
                text = "WAKE UP",
                style = MaterialTheme.typography.labelSmall,
                color = SleepColors.SunsetSoft,
                letterSpacing = 1.6.sp
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeMain,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp),
                    color = SleepColors.TextPrimary
                )
                if (amPm.isNotEmpty()) {
                    Text(
                        text = " $amPm",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = SleepColors.TextSecondary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SleepColors.SunsetDim
            ) {
                Text(
                    text = windowText,
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.SunsetSoft,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Compact translucent quick-action pill for progressive disclosure sheets on the Sleep screen.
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
    val bg by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.16f) else SleepColors.Surface,
        label = "pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) accent else SleepColors.TextSecondary,
        label = "pill_fg"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (active) accent.copy(alpha = 0.35f) else SleepColors.Outline,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = if (active) SleepColors.TextPrimary else SleepColors.TextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Accidental-tap-proof Slide to Wake Up / Slide to Dismiss bar for OLED Night Monitor and Alarm screens.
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
        // Subtle label fading as thumb slides right
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = (0.72f * (1f - progress * 1.25f)).coerceAtLeast(0f)),
            modifier = Modifier.align(Alignment.Center)
        )

        // Progressive glow trail
        if (progress > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = ((offsetX.value + thumbSizePx) / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                    .height(thumbSizeDp)
                    .background(accent.copy(alpha = 0.18f), CircleShape)
            )
        }

        // Draggable thumb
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
                                    offsetX.animateTo(
                                        0f,
                                        spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val next = (offsetX.value + dragAmount.x).coerceIn(0f, maxDragPx)
                            offsetX.snapTo(next)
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

/**
 * Calm animated breathing orb for the OLED Night Monitor screen.
 */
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

    Canvas(modifier = modifier.size(116.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseR = size.minDimension * 0.27f
        val outerR = baseR + breath * 18f + level * 14f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.22f + level * 0.18f), Color.Transparent),
                center = center,
                radius = outerR + 18f
            ),
            radius = outerR + 18f,
            center = center
        )
        drawCircle(
            color = color.copy(alpha = 0.20f + breath * 0.12f),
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
 * Sleek centered floating translucent pill navigation bar inspired by modern wellness apps.
 */
@Composable
fun FloatingBottomBar(
    items: List<FloatingNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 42.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Color(0xE6101B36))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(31.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = selectedRoute == item.route
                val bg by animateColorAsState(
                    if (selected) SleepColors.SkyDim else Color.Transparent,
                    label = "nav_bg"
                )
                val tint by animateColorAsState(
                    if (selected) SleepColors.Sky else SleepColors.TextMuted,
                    label = "nav_tint"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(bg)
                        .clickable { onSelect(item.route) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Borderless grouped translucent container used for clean inset lists in Settings & Journal.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SleepColors.Surface,
        content = content
    )
}
