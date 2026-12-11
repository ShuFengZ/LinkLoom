package com.example.linkloom.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = Blue600,
    onPrimary = Color.White,
    primaryContainer = Blue50,
    onPrimaryContainer = Blue700,
    secondary = Teal600,
    onSecondary = Color.White,
    secondaryContainer = Teal50,
    onSecondaryContainer = Teal600,
    tertiary = SourceNote,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    background = PaperBg,
    onBackground = Ink900,
    surface = PaperCard,
    onSurface = Ink900,
    surfaceVariant = PaperMuted,
    onSurfaceVariant = Ink500,
    outline = HairLine,
    outlineVariant = HairLine,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF6C9BFF),
    onPrimary = Color(0xFF07152E),
    primaryContainer = Color(0xFF1B3357),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Teal500,
    onSecondary = Color(0xFF04201D),
    secondaryContainer = Color(0xFF123B36),
    onSecondaryContainer = Color(0xFFB8F2E9),
    tertiary = SourceNote,
    onTertiary = Color(0xFF2A1B00),
    tertiaryContainer = Color(0xFF3A2A08),
    onTertiaryContainer = Color(0xFFFCD34D),
    background = NightBg,
    onBackground = NightInk,
    surface = NightCard,
    onSurface = NightInk,
    surfaceVariant = NightMuted,
    onSurfaceVariant = NightInkMuted,
    outline = NightHairLine,
    outlineVariant = NightHairLine,
    error = Color(0xFFF87171),
    onError = Color(0xFF2A0505),
)

/**
 * 固定品牌色，不跟随系统动态取色 —— 否则蓝绿双色调会被系统主题冲掉。
 */
@Composable
fun LinkLoomTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = LinkLoomTypography,
        content = content,
    )
}
