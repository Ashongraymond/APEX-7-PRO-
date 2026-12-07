package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val ApexDarkColorScheme = darkColorScheme(
    primary = ApexGold,
    onPrimary = ObsidianBg,
    primaryContainer = ApexGoldDim,
    onPrimaryContainer = ApexGold,
    secondary = NeonGreen,
    onSecondary = ObsidianBg,
    secondaryContainer = NeonGreenDim,
    onSecondaryContainer = NeonGreen,
    tertiary = WarningAmber,
    error = CrimsonRed,
    onError = TextPrimary,
    errorContainer = CrimsonRedDim,
    onErrorContainer = CrimsonRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianElevated,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder
)

val ApexShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun Apex7ProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}
