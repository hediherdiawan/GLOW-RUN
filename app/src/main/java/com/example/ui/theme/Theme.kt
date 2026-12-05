package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GlowDarkScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepSpace,
    primaryContainer = ObsidianPanel,
    onPrimaryContainer = FrostWhite,
    secondary = PlasmaAmber,
    onSecondary = DeepSpace,
    secondaryContainer = MidnightHull,
    onSecondaryContainer = SolarGold,
    tertiary = CyberMagenta,
    onTertiary = FrostWhite,
    background = DeepSpace,
    onBackground = FrostWhite,
    surface = MidnightHull,
    onSurface = FrostWhite,
    surfaceVariant = ObsidianPanel,
    onSurfaceVariant = SlateMuted,
    error = CrimsonAlert,
    onError = FrostWhite
)

private val GlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun GlowRunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GlowDarkScheme,
        typography = GlowTypography,
        shapes = GlowShapes,
        content = content
    )
}
