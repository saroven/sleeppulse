package com.sleeppulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Twilight Sunset palette — serene oceanic twilight blue paired with restrained
 * warm sunset peach-orange and calm sky-blue sleep curves (inspired by Sleep Cycle).
 */
object SleepColors {
    // Backgrounds
    val Background = Color(0xFF091124)
    val BackgroundTop = Color(0xFF0A1329)
    val BackgroundBottom = Color(0xFF132247)
    val NightBlack = Color(0xFF000000)

    // Translucent glass surfaces (no harsh bordered boxes)
    val Surface = Color(0x12FFFFFF)          // ~7% white
    val SurfaceSolid = Color(0xFF121D38)     // solid fallback for dialogs/sheets
    val SurfaceElevated = Color(0x1AFFFFFF)  // ~10% white
    val Outline = Color(0x14FFFFFF)          // subtle ~8% white hairline

    // Typography hierarchy
    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9EB0CF)
    val TextMuted = Color(0xFF687A9B)

    // Primary warm sunset accent (Start Sleep CTA, Wake-up dial, Awake markers)
    val Sunset = Color(0xFFFF8A4C)
    val SunsetSoft = Color(0xFFFFA574)
    val SunsetDim = Color(0x2EFF8A4C)        // ~18% alpha

    // Calm sky-blue & twilight indigo (Sleep score, graphs, light/deep phases)
    val Sky = Color(0xFF60A5FA)
    val SkyDim = Color(0x2660A5FA)
    val Indigo = Color(0xFF818CF8)
    val IndigoDim = Color(0x29818CF8)
    val DeepBlue = Color(0xFF3B5BDB)

    // Soft muted rose for snore/destructive actions
    val Rose = Color(0xFFFB7185)
    val RoseDim = Color(0x24FB7185)

    // Backward-compatible semantic aliases used by existing components
    val Amber = Sunset
    val AmberDim = SunsetDim
    val Teal = Sky
    val TealDim = SkyDim
    val Violet = Indigo
    val VioletDim = IndigoDim
    val Coral = Rose
    val Green = Sky

    val BackgroundBrush = Brush.verticalGradient(
        colors = listOf(BackgroundTop, Color(0xFF0D1935), BackgroundBottom)
    )

    val SunriseBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF2B1A1F), BackgroundTop, Color(0xFF060B18))
    )
}

private val SleepDarkColorScheme = darkColorScheme(
    primary = SleepColors.Sunset,
    onPrimary = Color(0xFF1F0D04),
    primaryContainer = SleepColors.SunsetDim,
    onPrimaryContainer = SleepColors.SunsetSoft,
    secondary = SleepColors.Sky,
    onSecondary = Color(0xFF061A33),
    secondaryContainer = SleepColors.SkyDim,
    onSecondaryContainer = SleepColors.Sky,
    tertiary = SleepColors.Indigo,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = SleepColors.IndigoDim,
    onTertiaryContainer = SleepColors.Indigo,
    background = SleepColors.Background,
    onBackground = SleepColors.TextPrimary,
    surface = SleepColors.SurfaceSolid,
    onSurface = SleepColors.TextPrimary,
    surfaceVariant = SleepColors.SurfaceElevated,
    onSurfaceVariant = SleepColors.TextSecondary,
    outline = SleepColors.Outline,
    error = SleepColors.Rose
)

private val SleepTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 54.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum",
        color = SleepColors.TextPrimary
    ),
    displaySmall = TextStyle(
        fontSize = 34.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
        color = SleepColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        color = SleepColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = SleepColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = SleepColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = SleepColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = SleepColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = SleepColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = SleepColors.TextSecondary
    )
)

@Composable
fun SleepPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SleepDarkColorScheme,
        typography = SleepTypography,
        content = content
    )
}
