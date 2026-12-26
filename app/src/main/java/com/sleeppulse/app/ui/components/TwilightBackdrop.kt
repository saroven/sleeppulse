package com.sleeppulse.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sleeppulse.app.ui.theme.SleepColors
import kotlin.math.PI
import kotlin.math.sin

private data class StarSpec(
    val x: Float,
    val y: Float,
    val radius: Float,
    val baseAlpha: Float,
    val phaseOffset: Float
)

// Deterministic, allocation-free faint starfield for calm nighttime depth
private val TWILIGHT_STARS = listOf(
    StarSpec(0.08f, 0.07f, 1.8f, 0.18f, 0.2f),
    StarSpec(0.19f, 0.14f, 1.2f, 0.12f, 1.1f),
    StarSpec(0.28f, 0.05f, 1.6f, 0.16f, 2.3f),
    StarSpec(0.41f, 0.11f, 1.1f, 0.10f, 3.4f),
    StarSpec(0.55f, 0.06f, 2.0f, 0.19f, 4.1f),
    StarSpec(0.67f, 0.15f, 1.3f, 0.13f, 5.2f),
    StarSpec(0.79f, 0.08f, 1.7f, 0.17f, 0.8f),
    StarSpec(0.91f, 0.13f, 1.2f, 0.14f, 2.9f),
    StarSpec(0.14f, 0.24f, 1.1f, 0.09f, 4.7f),
    StarSpec(0.36f, 0.22f, 1.5f, 0.12f, 1.9f),
    StarSpec(0.62f, 0.27f, 1.1f, 0.09f, 3.8f),
    StarSpec(0.84f, 0.25f, 1.6f, 0.14f, 5.5f),
    StarSpec(0.05f, 0.36f, 1.3f, 0.08f, 0.5f),
    StarSpec(0.24f, 0.38f, 1.0f, 0.07f, 2.4f),
    StarSpec(0.74f, 0.39f, 1.4f, 0.10f, 4.2f),
    StarSpec(0.94f, 0.34f, 1.1f, 0.09f, 1.5f),
    StarSpec(0.49f, 0.18f, 1.3f, 0.11f, 2.7f),
    StarSpec(0.88f, 0.48f, 1.0f, 0.06f, 0.9f),
    StarSpec(0.11f, 0.50f, 1.1f, 0.06f, 3.1f),
    StarSpec(0.44f, 0.31f, 1.2f, 0.08f, 5.0f)
)

/**
 * Atmospheric Twilight Sunset backdrop with subtle indigo top nebula glow,
 * soft warm horizon glow near the bottom, and gently twinkling faint stars.
 */
@Composable
fun TwilightBackdrop(
    modifier: Modifier = Modifier,
    showHorizonGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "sky_twinkle")
    val twinklePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinkle_phase"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Base twilight gradient
            drawRect(brush = SleepColors.BackgroundBrush)

            // Soft upper indigo nebula glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SleepColors.Indigo.copy(alpha = 0.14f),
                        SleepColors.Sky.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.12f)
            )

            // Optional warm horizon glow behind Start Sleep / Onboarding CTA
            if (showHorizonGlow) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SleepColors.Sunset.copy(alpha = 0.13f),
                            SleepColors.Indigo.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.86f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.5f, size.height * 0.86f)
                )
            }

            // Ultra-subtle twinkling starfield
            TWILIGHT_STARS.forEach { star ->
                val pulse = 0.6f + 0.4f * sin(twinklePhase + star.phaseOffset)
                drawCircle(
                    color = Color(0xFFE6EEFF).copy(alpha = star.baseAlpha * pulse),
                    radius = star.radius * density * 0.65f,
                    center = Offset(star.x * size.width, star.y * size.height)
                )
            }
        }
        content()
    }
}
