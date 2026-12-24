package com.ahhhhhchiu.craftcompanion.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ahhhhhchiu.craftcompanion.data.local.ThemeMode

@Immutable
data class CraftPalette(
    val isDark: Boolean,
    val canvas: Color,
    val paper: Color,
    val callout: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val navInactive: Color,
    val coreBg: Color,
    val coreFg: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val error: Color,
    val errorSoft: Color
)

private val LightCraftPalette = CraftPalette(
    isDark = false,
    canvas = Color(0xFFF3F4F6),
    paper = Color(0xFFFFFFFF),
    callout = Color(0xFFF2F3F5),
    border = Color(0x11000000),
    divider = Color(0x0F000000),
    textPrimary = Color(0xFF1C1C1E),
    textSecondary = Color(0xFF6E6E73),
    textMuted = Color(0xFF9A9AA2),
    accent = Color(0xFF1677FF),
    accentSoft = Color(0x1C1677FF),
    navInactive = Color(0xFF3A3A3C),
    coreBg = Color(0xFF1C1C1E),
    coreFg = Color(0xFFFFFFFF),
    success = Color(0xFF34C759),
    successSoft = Color(0x1A34C759),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0x1AF59E0B),
    error = Color(0xFFEF4444),
    errorSoft = Color(0x1AEF4444)
)

private val DarkCraftPalette = CraftPalette(
    isDark = true,
    canvas = Color(0xFF18181B),
    paper = Color(0xFF242428),
    callout = Color(0xFF2E2E33),
    border = Color(0x14FFFFFF),
    divider = Color(0x12FFFFFF),
    textPrimary = Color(0xFFF4F4F6),
    textSecondary = Color(0xFFA2A2AC),
    textMuted = Color(0xFF6C6C75),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2638BDF8),
    navInactive = Color(0xFF9A9AA3),
    coreBg = Color(0xFFF5F5F7),
    coreFg = Color(0xFF18181B),
    success = Color(0xFF34C759),
    successSoft = Color(0x2234C759),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0x22F59E0B),
    error = Color(0xFFF87171),
    errorSoft = Color(0x22F87171)
)

val LocalCraftPalette = staticCompositionLocalOf { LightCraftPalette }

object CraftTheme {
    val palette: CraftPalette
        @Composable get() = LocalCraftPalette.current
}

private val CraftTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 18.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.5.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.5.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun CraftCompanionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (isDark) DarkCraftPalette else LightCraftPalette

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF0A141E),
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.paper,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.callout,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.paper,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.callout,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalCraftPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CraftTypography,
            content = content
        )
    }
}
