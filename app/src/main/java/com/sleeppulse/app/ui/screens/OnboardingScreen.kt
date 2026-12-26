package com.sleeppulse.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sleeppulse.app.ui.components.GlowButton
import com.sleeppulse.app.ui.components.TwilightBackdrop
import com.sleeppulse.app.ui.theme.SleepColors
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class OnboardingPageData(
    val title: String,
    val subtitle: String,
    val kind: Int
)

private val PAGES = listOf(
    OnboardingPageData(
        title = "Track Without\nWearables",
        subtitle = "Rest your phone nearby. SleepPulse monitors sleep cycles using gentle sound and motion analysis.",
        kind = 0
    ),
    OnboardingPageData(
        title = "Wake Up in\nLight Sleep",
        subtitle = "Our smart alarm wakes you gently during your lightest phase inside your chosen wake-up window.",
        kind = 1
    ),
    OnboardingPageData(
        title = "Private &\n100% Offline",
        subtitle = "Your sleep history, moods, and optional snore clips stay strictly on your phone—never uploaded.",
        kind = 2
    )
)

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { PAGES.size })
    val scope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onFinished()
    }

    TwilightBackdrop(showHorizonGlow = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with subtle Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (pagerState.currentPage < PAGES.lastIndex) {
                    TextButton(onClick = onFinished) {
                        Text("Skip", color = SleepColors.TextSecondary)
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }

            // Swipeable illustrated pages with smooth parallax/scale
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { pageIndex ->
                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                val data = PAGES[pageIndex]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - absOffset * 0.55f
                            val scale = 1f - absOffset * 0.08f
                            scaleX = scale
                            scaleY = scale
                            translationX = pageOffset * 40f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    OnboardingIllustration(kind = data.kind)
                    Spacer(Modifier.height(40.dp))
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 34.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.Center,
                        color = SleepColors.TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = data.subtitle,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                        textAlign = TextAlign.Center,
                        color = SleepColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    if (pageIndex == 2) {
                        Spacer(Modifier.height(20.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SleepColors.Surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, tint = SleepColors.Sky, modifier = Modifier.size(16.dp))
                                Text("Mic & Notification permissions requested next", style = MaterialTheme.typography.labelSmall, color = SleepColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            // Animated expanding dot indicators + CTA button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(PAGES.size) { i ->
                        val active = pagerState.currentPage == i
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 7.dp,
                            animationSpec = spring(dampingRatio = 0.72f),
                            label = "dot_w"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (active) SleepColors.Sunset else Color.White.copy(alpha = 0.22f),
                            label = "dot_c"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .size(width = dotWidth, height = 7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                GlowButton(
                    text = if (pagerState.currentPage < PAGES.lastIndex) "Continue" else "Get Started",
                    onClick = {
                        if (pagerState.currentPage < PAGES.lastIndex) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    pagerState.currentPage + 1,
                                    animationSpec = tween(420, easing = FastOutSlowInEasing)
                                )
                            }
                        } else {
                            val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                perms.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            permissionLauncher.launch(perms.toTypedArray())
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun OnboardingIllustration(kind: Int) {
    val transition = rememberInfiniteTransition(label = "onboard_float")
    val floatAnim by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float"
    )

    Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * 0.44f + floatAnim)

            // Soft backdrop aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        when (kind) {
                            1 -> SleepColors.Sunset.copy(alpha = 0.22f)
                            2 -> SleepColors.Sky.copy(alpha = 0.22f)
                            else -> SleepColors.Indigo.copy(alpha = 0.24f)
                        },
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = center
            )

            when (kind) {
                0 -> {
                    // Crescent moon + gentle wave horizon
                    drawCircle(color = SleepColors.SunsetSoft, radius = 44f, center = center)
                    drawCircle(color = SleepColors.BackgroundTop, radius = 38f, center = Offset(center.x + 18f, center.y - 12f))
                    val wave = Path().apply {
                        moveTo(0f, h * 0.72f)
                        cubicTo(w * 0.3f, h * 0.60f, w * 0.65f, h * 0.80f, w, h * 0.66f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        wave,
                        brush = Brush.verticalGradient(listOf(SleepColors.Indigo.copy(alpha = 0.35f), Color.Transparent))
                    )
                }
                1 -> {
                    // Glowing sunrise wake-window arc
                    drawArc(
                        color = Color.White.copy(alpha = 0.12f),
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.14f + floatAnim * 0.5f),
                        size = Size(w * 0.68f, w * 0.68f),
                        style = Stroke(width = 14f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(SleepColors.Indigo, SleepColors.Sky, SleepColors.Sunset)),
                        startAngle = 150f,
                        sweepAngle = 185f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.14f + floatAnim * 0.5f),
                        size = Size(w * 0.68f, w * 0.68f),
                        style = Stroke(width = 14f, cap = StrokeCap.Round)
                    )
                    drawCircle(color = SleepColors.Sunset, radius = 16f, center = Offset(w * 0.72f, h * 0.25f + floatAnim * 0.5f))
                }
                else -> {
                    // Calm concentric privacy rings
                    drawCircle(
                        color = SleepColors.Sky.copy(alpha = 0.16f),
                        radius = 86f,
                        center = center,
                        style = Stroke(width = 3f)
                    )
                    drawCircle(
                        color = SleepColors.Sky.copy(alpha = 0.28f),
                        radius = 60f,
                        center = center,
                        style = Stroke(width = 4f)
                    )
                    drawCircle(color = SleepColors.SkyDim, radius = 44f, center = center)
                }
            }
        }
        if (kind == 2) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = SleepColors.Sky,
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer { translationY = -12f + floatAnim }
            )
        }
    }
}
