package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBlendLight = androidx.compose.ui.graphics.Color(0xFFE7E6E0)

private val LightColorScheme = lightColorScheme(
    primary = KwanzaGold,
    onPrimary = ObsidianBlack,
    primaryContainer = KwanzaGoldContainerLight,
    onPrimaryContainer = ObsidianBlack,
    secondary = ObsidianBlack,
    onSecondary = CrispWhite,
    secondaryContainer = WarmSurface,
    onSecondaryContainer = InkPrimary,
    tertiary = KwanzaGoldDeep,
    onTertiary = ObsidianBlack,
    background = WarmPaper,
    onBackground = InkPrimary,
    surface = CrispWhite,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = WarmPaper,
    surfaceContainer = WarmSurface,
    surfaceContainerHigh = ColorBlendLight,
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = WarmSurface,
    error = StatusDanger,
    onError = CrispWhite,
    errorContainer = StatusDangerBgLight,
    onErrorContainer = StatusDanger
)

private val DarkColorScheme = darkColorScheme(
    primary = KwanzaGold,
    onPrimary = ObsidianBlack,
    primaryContainer = KwanzaGoldContainerDark,
    onPrimaryContainer = KwanzaGoldBright,
    secondary = CrispWhite,
    onSecondary = ObsidianBlack,
    secondaryContainer = ObsidianCardHigh,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = KwanzaGoldBright,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = DarkInkPrimary,
    surface = ObsidianElevated,
    onSurface = DarkInkPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = ObsidianElevated,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianCardHigh,
    error = StatusDanger,
    onError = CrispWhite,
    errorContainer = StatusDangerBgDark,
    onErrorContainer = CrispWhite
)

val KwanzaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Composable
fun KwanzaMarketTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = KwanzaShapes,
        content = content
    )
}
