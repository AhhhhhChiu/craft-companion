package com.ahhhhhchiu.craftcompanion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object LinearPalette {
    val Background = Color(0xFF0D0E10)
    val Surface = Color(0xFF15171B)
    val SurfaceElevated = Color(0xFF1C1F25)
    val Border = Color(0xFF272B33)
    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFF8C94A3)
    val TextMuted = Color(0xFF5C6370)
    val Accent = Color(0xFF7E86FF)
    val AccentSoft = Color(0x267E86FF)
    val Success = Color(0xFF3ECF8E)
    val Warning = Color(0xFFF5A623)
    val Error = Color(0xFFEF5350)
}

private val CraftDarkColors = darkColorScheme(
    primary = LinearPalette.Accent,
    onPrimary = Color(0xFF0B0C10),
    background = LinearPalette.Background,
    onBackground = LinearPalette.TextPrimary,
    surface = LinearPalette.Surface,
    onSurface = LinearPalette.TextPrimary,
    surfaceVariant = LinearPalette.SurfaceElevated,
    onSurfaceVariant = LinearPalette.TextSecondary,
    outline = LinearPalette.Border,
    error = LinearPalette.Error,
    onError = Color.White
)

private val CraftTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun CraftCompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CraftDarkColors,
        typography = CraftTypography,
        content = content
    )
}
