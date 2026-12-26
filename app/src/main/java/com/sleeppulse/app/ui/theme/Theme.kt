package com.sleeppulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SleepColors {
    val Background = Color(0xFF0A0F1F)
    val Surface = Color(0xFF131B33)
    val SurfaceElevated = Color(0xFF1C2747)
    val Outline = Color(0xFF28355C)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Amber = Color(0xFFF5B971)
    val AmberDim = Color(0xFF3A2C1D)
    val Teal = Color(0xFF4FD1C5)
    val TealDim = Color(0xFF143536)
    val Violet = Color(0xFF8B7CF6)
    val VioletDim = Color(0xFF231F48)
    val Coral = Color(0xFFF87171)
    val Green = Color(0xFF4ADE80)
}

private val SleepDarkColorScheme = darkColorScheme(
    primary = SleepColors.Amber,
    onPrimary = Color(0xFF1B1306),
    primaryContainer = SleepColors.AmberDim,
    onPrimaryContainer = SleepColors.Amber,
    secondary = SleepColors.Teal,
    onSecondary = Color(0xFF05201F),
    secondaryContainer = SleepColors.TealDim,
    onSecondaryContainer = SleepColors.Teal,
    tertiary = SleepColors.Violet,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = SleepColors.VioletDim,
    onTertiaryContainer = SleepColors.Violet,
    background = SleepColors.Background,
    onBackground = SleepColors.TextPrimary,
    surface = SleepColors.Surface,
    onSurface = SleepColors.TextPrimary,
    surfaceVariant = SleepColors.SurfaceElevated,
    onSurfaceVariant = SleepColors.TextSecondary,
    outline = SleepColors.Outline,
    error = SleepColors.Coral
)

private val SleepTypography = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp, color = SleepColors.TextPrimary),
    displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.SemiBold, color = SleepColors.TextPrimary),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = SleepColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = SleepColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = SleepColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = SleepColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = SleepColors.TextSecondary),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SleepColors.TextPrimary),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SleepColors.TextSecondary)
)

@Composable
fun SleepPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SleepDarkColorScheme,
        typography = SleepTypography,
        content = content
    )
}
