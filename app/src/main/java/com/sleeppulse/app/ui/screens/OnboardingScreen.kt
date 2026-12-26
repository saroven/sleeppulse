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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
        title = "Wake Up in\nLight Sleep",
        subtitle = "Smart alarm wakes you gently during your lightest sleep phase within your set window.",
        kind = 0
    ),
    OnboardingPageData(
        title = "Track Without\nWearables",
        subtitle = "Rest your phone nearby. SleepPulse tracks cycles and captures optional snore or sleep-talk clips.",
        kind = 1
    ),
    OnboardingPageData(
        title = "Private &\n100% Offline",
        subtitle = "Your sleep history, moods, and audio clips stay strictly on your device—never uploaded.",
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

    TwilightBackdrop(showHorizonGlow = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))

            // Full-bleed atmospheric moon-over-waves artwork + crisp typography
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
                            val scale = 1f - absOffset * 0.06f
                            scaleX = scale
                            scaleY = scale
                            translationX = pageOffset * 36f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    MoonOverWavesArtwork(kind = data.kind)
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        textAlign = TextAlign.Center,
                        color = SleepColors.TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = data.subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        ),
                        textAlign = TextAlign.Center,
                        color = SleepColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Minimal pagination dots + full-width rounded orange button (matches mockup)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(PAGES.size) { i ->
                        val active = pagerState.currentPage == i
                        val dotSize by animateDpAsState(
                            targetValue = if (active) 7.dp else 6.dp,
                            animationSpec = spring(dampingRatio = 0.7f),
                            label = "dot_s"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (active) SleepColors.TextPrimary else Color.White.copy(alpha = 0.25f),
                            label = "dot_c"
                        )
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                GlowButton(
                    text = if (pagerState.currentPage < PAGES.lastIndex) "Continue" else "Get Started",
                    fillWidth = true,
                    cornerRadius = 14.dp,
                    height = 54.dp,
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

/**
 * Atmospheric crescent moon rising behind layered glowing silk waves with 4-point sparkles,
 * faithfully matching Screen 4 of the target UI mockup.
 */
@Composable
private fun MoonOverWavesArtwork(kind: Int) {
    val transition = rememberInfiniteTransition(label = "moon_float")
    val drift by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "drift"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp)
    ) {
        val w = size.width
        val h = size.height
        val moonCenter = Offset(w * 0.50f, h * 0.42f + drift)

        // Radiant warm-to-indigo sky aura behind moon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x66FFB77A),
                    Color(0x3891A0FF),
                    Color(0x183B4580),
                    Color.Transparent
                ),
                center = moonCenter,
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = moonCenter
        )

        // Golden-cream luminous crescent moon
        val moonR = 112f
        val crescentPath = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(center = moonCenter, radius = moonR))
        }
        val cutoutPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center = Offset(moonCenter.x + moonR * 0.36f, moonCenter.y - moonR * 0.28f),
                    radius = moonR * 0.88f
                )
            )
        }
        val finalMoon = Path.combine(
            operation = androidx.compose.ui.graphics.PathOperation.Difference,
            path1 = crescentPath,
            path2 = cutoutPath
        )
        drawPath(
            path = finalMoon,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF4D6), Color(0xFFFFCF93), Color(0xFFF7A876)),
                start = Offset(moonCenter.x - moonR, moonCenter.y - moonR),
                end = Offset(moonCenter.x + moonR, moonCenter.y + moonR)
            )
        )

        // Crisp 4-point sparkle stars around the moon
        fun drawSparkle(cx: Float, cy: Float, r: Float, alpha: Float) {
            val p = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx, cy, cx + r, cy)
                quadraticTo(cx, cy, cx, cy + r)
                quadraticTo(cx, cy, cx - r, cy)
                quadraticTo(cx, cy, cx, cy - r)
                close()
            }
            drawPath(p, Color(0xFFFFF1D6).copy(alpha = alpha))
        }
        drawSparkle(w * 0.64f, h * 0.22f + drift * 0.6f, 16f, 0.90f)
        drawSparkle(w * 0.69f, h * 0.36f - drift * 0.4f, 10f, 0.72f)
        drawSparkle(w * 0.34f, h * 0.30f + drift * 0.3f, 8f, 0.55f)

        // Layered glowing horizon mist/silk wave hills across bottom half
        val horizonY = h * 0.60f
        val waveBack = Path().apply {
            moveTo(0f, horizonY + 18f)
            cubicTo(w * 0.24f, horizonY - 46f, w * 0.58f, horizonY + 42f, w, horizonY - 12f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            waveBack,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF4D588A).copy(alpha = 0.72f),
                    Color(0xFF222D54).copy(alpha = 0.62f),
                    Color.Transparent
                ),
                startY = horizonY - 40f,
                endY = h
            )
        )

        val waveMid = Path().apply {
            moveTo(0f, horizonY + 44f)
            cubicTo(w * 0.30f, horizonY - 16f, w * 0.66f, horizonY + 62f, w, horizonY + 12f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            waveMid,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF8C7BA8).copy(alpha = 0.52f),
                    Color(0xFF283459).copy(alpha = 0.75f),
                    Color.Transparent
                ),
                startY = horizonY - 10f,
                endY = h
            )
        )

        val waveFront = Path().apply {
            moveTo(0f, horizonY + 56f)
            cubicTo(w * 0.36f, horizonY + 86f, w * 0.68f, horizonY + 2f, w, horizonY + 34f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            waveFront,
            brush = Brush.verticalGradient(
                colors = listOf(
                    when (kind) {
                        1 -> SleepColors.Sky.copy(alpha = 0.25f)
                        2 -> SleepColors.Indigo.copy(alpha = 0.30f)
                        else -> Color(0xFFFFC599).copy(alpha = 0.28f)
                    },
                    Color(0xFF0A1329).copy(alpha = 0.92f),
                    Color.Transparent
                ),
                startY = horizonY,
                endY = h
            )
        )

        // Subtle luminous rim highlight along the wave crest
        val rimPath = Path().apply {
            moveTo(0f, horizonY + 56f)
            cubicTo(w * 0.36f, horizonY + 86f, w * 0.68f, horizonY + 2f, w, horizonY + 34f)
        }
        drawPath(
            rimPath,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0x66FFE2BF), Color.Transparent)
            ),
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )
    }
}
