package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CutieDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidNavy,
    primaryContainer = CardNavyElevated,
    onPrimaryContainer = SoftCyan,
    secondary = NeonPink,
    onSecondary = VoidNavy,
    secondaryContainer = CardNavyElevated,
    onSecondaryContainer = SoftPink,
    tertiary = CyberViolet,
    onTertiary = TextPrimary,
    background = VoidNavy,
    onBackground = TextPrimary,
    surface = DeepSpace,
    onSurface = TextPrimary,
    surfaceVariant = CardNavy,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = DeepSpace,
    surfaceContainer = CardNavy,
    surfaceContainerHigh = CardNavyElevated,
    outline = BorderGlow,
    outlineVariant = BorderGlow.copy(alpha = 0.55f),
    error = AlertRed,
    onError = TextPrimary
)

val CutieShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CutieTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CutieDarkColorScheme,
        typography = CutieTypography,
        shapes = CutieShapes,
        content = content
    )
}
