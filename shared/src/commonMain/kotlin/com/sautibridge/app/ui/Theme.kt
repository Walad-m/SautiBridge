package com.sautibridge.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Apple-inspired calm light palette built for focus, clarity, and zero visual noise.
 */
object SautiColors {
    val Canvas = Color(0xFFF5F5F7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF0F0F5)
    val SurfaceHover = Color(0xFFE8E8ED)

    val Hairline = Color(0xFFE5E5EA)
    val HairlineSoft = Color(0xFFECECF1)

    val InkPrimary = Color(0xFF1D1D1F)
    val InkSecondary = Color(0xFF6E6E73)
    val InkTertiary = Color(0xFF8E8E93)

    val AccentBlue = Color(0xFF0071E3)
    val AccentBlueSoft = Color(0xFFEAF3FF)

    val RecordRed = Color(0xFFFF3B30)
    val RecordRedSoft = Color(0xFFFFECEB)

    val ReadyGreen = Color(0xFF28A745)
    val ReadyGreenSoft = Color(0xFFEAF9EE)

    val AccentIndigo = Color(0xFF5856D6)
    val AccentIndigoSoft = Color(0xFFF1F0FF)
}

private val SautiLightScheme = lightColorScheme(
    primary = SautiColors.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = SautiColors.AccentBlueSoft,
    onPrimaryContainer = SautiColors.AccentBlue,
    secondary = SautiColors.AccentIndigo,
    onSecondary = Color.White,
    secondaryContainer = SautiColors.AccentIndigoSoft,
    onSecondaryContainer = SautiColors.AccentIndigo,
    tertiary = SautiColors.ReadyGreen,
    onTertiary = Color.White,
    background = SautiColors.Canvas,
    onBackground = SautiColors.InkPrimary,
    surface = SautiColors.Surface,
    onSurface = SautiColors.InkPrimary,
    surfaceVariant = SautiColors.SurfaceSubtle,
    onSurfaceVariant = SautiColors.InkSecondary,
    error = SautiColors.RecordRed,
    onError = Color.White,
    outline = SautiColors.Hairline,
    outlineVariant = SautiColors.HairlineSoft,
)

private val SautiTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        lineHeight = 27.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun SautiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SautiLightScheme,
        typography = SautiTypography,
        content = content,
    )
}
