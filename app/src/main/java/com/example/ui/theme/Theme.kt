package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AsiacellDarkColorScheme = darkColorScheme(
    primary = AsiacellCrimsonBright,
    onPrimary = TextPrimary,
    primaryContainer = AsiacellCrimsonContainer,
    onPrimaryContainer = TextPrimary,
    secondary = SignalGood,
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianSurfaceHighest,
    onSecondaryContainer = TextPrimary,
    tertiary = SignalFair,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = SignalPoor,
    onError = TextPrimary,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AsiacellSignalTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AsiacellDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
