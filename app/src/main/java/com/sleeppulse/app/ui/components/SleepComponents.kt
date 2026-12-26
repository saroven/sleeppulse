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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
 * Interactive 24-hour circular Wake-Up Arc Dial:
 * - Rotated sweep gradient seamlessly runs indigo → sky → sunset with zero seam
 * - Subtle 24-hour tick marks and cardinal labels
 * - Real arc sweep from current time → target alarm (clamped 30°..300°)
 * - Ring-only drag hit-testing so tapping the center time never jumps the dial
 * - Clickable wake-window pill right inside the dial center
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
    modifier: Modifier = Modifier,
    size: Dp = 280.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var lastHapticMinutes by remember { mutableIntStateOf(-1) }
    var isDragging by remember { mutableStateOf(false) }

    val handleScale by animateFloatAsState(
        targetValue = if (isDragging) 1.32f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dial_handle_scale"
    )

    val timeMain = remember(targetAlarmMillis) { TimeFormatter.formatClockCompact(context, targetAlarmMillis) }
    val amPm = remember(targetAlarmMillis) { TimeFormatter.formatAmPm(context, targetAlarmMillis) }
    val windowText = remember(targetAlarmMillis, wakeWindowMinutes) {
        if (wakeWindowMinutes > 0) {
            "${TimeFormatter.formatWindowRange(context, targetAlarmMillis, wakeWindowMinutes)} • ${wakeWindowMinutes}m"
        } else {
            "Exact alarm"
        }
    }

    // Current time angle on 24h dial (00:00 at top = -90 deg)
    val nowCal = remember(targetAlarmMillis / 60_000L) { Calendar.getInstance() }
    val nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
    val totalMin = (alarmHour * 60 + alarmMinute).coerceIn(0, 1439)
    val alarmAngleDeg = (totalMin / 1440f) * 360f - 90f

    val minutesAhead = ((totalMin - nowMin + 1440) % 1440).let { if (it == 0) 1440 else it }
    val sleepArcSweep = ((minutesAhead / 1440f) * 360f).coerceIn(30f, 300f)
    val arcStartDeg = alarmAngleDeg - sleepArcSweep

    val windowSweepDeg = if (wakeWindowMinutes > 0) {
        ((wakeWindowMinutes / 1440f) * 360f * 2.2f).coerceIn(10f, 40f)
    } else 0f

    val dialStroke = 11.dp

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(alarmHour, alarmMinute) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val ringRadius = minOf(this.size.width, this.size.height) / 2f - 24.dp.toPx()
                var dragAccepted = false
                detectDragGestures(
                    onDragStart = { startPos ->
                        val dist = hypot(startPos.x - center.x, startPos.y - center.y)
                        dragAccepted = dist >= ringRadius * 0.58f && dist <= ringRadius * 1.28f
                        if (dragAccepted) {
                            isDragging = true
                        }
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
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val strokePx = dialStroke.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = arcSize.width / 2f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SleepColors.Indigo.copy(alpha = 0.08f),
                        SleepColors.Sunset.copy(alpha = if (isDragging) 0.12f else 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius + 34f
                )
            )

            // Full subtle track
            drawArc(
                color = Color.White.copy(alpha = 0.07f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Subtle 24-hour clock tick marks inside the ring
            for (hour in 0 until 24) {
                val deg = (hour / 24f) * 360f - 90f
                val rad = deg * (PI / 180.0)
                val isMajor = hour % 6 == 0
                val innerR = radius - strokePx * 1.1f - (if (isMajor) 10f else 5f)
                val outerR = radius - strokePx * 0.9f
                drawLine(
                    color = Color.White.copy(alpha = if (isMajor) 0.24f else 0.09f),
                    start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                    end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                    strokeWidth = if (isMajor) 2.5f else 1.4f,
                    cap = StrokeCap.Round
                )
            }

            // Seam-free rotated sweep gradient arc from now → target alarm
            val sweepFraction = (sleepArcSweep / 360f).coerceIn(0.05f, 0.95f)
            rotate(degrees = arcStartDeg, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to SleepColors.Indigo.copy(alpha = 0.55f),
                        sweepFraction * 0.55f to SleepColors.Sky,
                        sweepFraction to SleepColors.Sunset,
                        1f to SleepColors.Sunset,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = sleepArcSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Soft glowing smart wake-up window segment right before alarm
            if (wakeWindowMinutes > 0) {
                drawArc(
                    color = SleepColors.Sunset.copy(alpha = 0.28f),
                    startAngle = alarmAngleDeg - windowSweepDeg,
                    sweepAngle = windowSweepDeg,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx + 14f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = SleepColors.Sunset,
                    startAngle = alarmAngleDeg - windowSweepDeg,
                    sweepAngle = windowSweepDeg,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Moon start indicator dot
            val startRad = arcStartDeg * (PI / 180.0)
            val startPt = Offset(
                center.x + (radius * cos(startRad)).toFloat(),
                center.y + (radius * sin(startRad)).toFloat()
            )
            drawCircle(color = SleepColors.Indigo.copy(alpha = 0.35f), radius = 12f, center = startPt)
            drawCircle(color = SleepColors.Indigo, radius = 6f, center = startPt)

            // Draggable sunset wake handle with smooth scale animation
            val rad = alarmAngleDeg * (PI / 180.0)
            val handleCenter = Offset(
                center.x + (radius * cos(rad)).toFloat(),
                center.y + (radius * sin(rad)).toFloat()
            )
            drawCircle(
                color = SleepColors.Sunset.copy(alpha = if (isDragging) 0.38f else 0.26f),
                radius = 23f * handleScale,
                center = handleCenter
            )
            drawCircle(
                color = SleepColors.Sunset,
                radius = 12f * handleScale,
                center = handleCenter
            )
            drawCircle(
                color = Color(0xFFFFEAD9),
                radius = 4.8f * handleScale,
                center = handleCenter
            )
        }

        // Center clickable readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onTapCenter() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "WAKE UP",
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.SunsetSoft,
                    letterSpacing = 1.6.sp
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeMain,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 50.sp),
                        color = SleepColors.TextPrimary
                    )
                    if (amPm.isNotEmpty()) {
                        Text(
                            text = " $amPm",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SleepColors.TextSecondary,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SleepColors.SunsetDim,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onTapWindowPill() }
            ) {
                Text(
                    text = windowText,
                    style = MaterialTheme.typography.labelSmall,
                    color = SleepColors.SunsetSoft,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Primary glowing pill button with soft ambient halo and spring press scale animation.
 */
@Composable
fun GlowButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = SleepColors.Sunset,
    contentColor: Color = Color(0xFF1A0D05),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glow_btn_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient glow behind pill
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .height(62.dp)
                .offset(y = 6.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(containerColor.copy(alpha = 0.34f), Color.Transparent)
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(29.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            shape = RoundedCornerShape(29.dp),
            color = containerColor
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = contentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Compact translucent quick-action pill with ellipsis protection and press spring feedback.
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
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (active) accent.copy(alpha = 0.32f) else SleepColors.Outline,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = if (active) SleepColors.TextPrimary else SleepColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
 * Floating translucent pill nav bar with smooth sliding active capsule and compact micro-labels.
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
            .padding(horizontal = 32.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(33.dp))
                .background(Color(0xE80F1A36))
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(33.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val itemWidth = maxWidth / items.size.coerceAtLeast(1)
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                label = "nav_indicator_offset"
            )

            // Smooth sliding capsule indicator
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(27.dp))
                    .background(SleepColors.SkyDim)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val selected = selectedRoute == item.route
                    val tint by animateColorAsState(
                        if (selected) SleepColors.Sky else SleepColors.TextMuted,
                        animationSpec = tween(220),
                        label = "nav_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(27.dp))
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
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SleepColors.Surface,
        content = content
    )
}
