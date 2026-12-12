package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val CyberDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = ObsidianBg,
    primaryContainer = CyberCyanDark,
    onPrimaryContainer = CyberCyan,
    secondary = CryptoGold,
    onSecondary = ObsidianBg,
    secondaryContainer = CryptoGoldContainer,
    onSecondaryContainer = CryptoGold,
    tertiary = MatrixGreen,
    onTertiary = ObsidianBg,
    tertiaryContainer = MatrixGreenContainer,
    onTertiaryContainer = MatrixGreen,
    error = ThermalRed,
    onError = TextPrimary,
    errorContainer = ThermalRedContainer,
    onErrorContainer = ThermalRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CircuitBorder,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun MinerGameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CyberDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
