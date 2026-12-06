package com.sautibridge.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SautiColors {
    val Background = Color(0xFF101418)
    val Surface = Color(0xFF181E24)
    val SurfaceElevated = Color(0xFF212932)
    val Border = Color(0xFF2F3A46)

    val Terracotta = Color(0xFFE67E35)
    val WarmGold = Color(0xFFF4B860)
    val Emerald = Color(0xFF2BB673)
    val CoralAlert = Color(0xFFE35D5B)

    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFFA7B1BC)
    val TextMuted = Color(0xFF7B8794)
}

private val SautiDarkScheme = darkColorScheme(
    primary = SautiColors.Terracotta,
    onPrimary = Color(0xFF1A1008),
    secondary = SautiColors.WarmGold,
    onSecondary = Color(0xFF1A1407),
    tertiary = SautiColors.Emerald,
    background = SautiColors.Background,
    onBackground = SautiColors.TextPrimary,
    surface = SautiColors.Surface,
    onSurface = SautiColors.TextPrimary,
    surfaceVariant = SautiColors.SurfaceElevated,
    onSurfaceVariant = SautiColors.TextSecondary,
    error = SautiColors.CoralAlert,
    outline = SautiColors.Border,
)

private val SautiTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun SautiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SautiDarkScheme,
        typography = SautiTypography,
        content = content,
    )
}
