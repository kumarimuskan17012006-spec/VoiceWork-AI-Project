package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoiceWorkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = DeepObsidian,
    primaryContainer = DeepElectricPurple,
    onPrimaryContainer = SoftLavender,
    secondary = NeonPink,
    onSecondary = DeepObsidian,
    secondaryContainer = DeepBerry,
    onSecondaryContainer = HotMagenta,
    tertiary = MintConfirmed,
    onTertiary = DeepObsidian,
    tertiaryContainer = SoftMintContainer,
    onTertiaryContainer = MintConfirmed,
    background = DeepObsidian,
    onBackground = PureStarlight,
    surface = MidnightNavy,
    onSurface = PureStarlight,
    surfaceVariant = SurfaceNavy,
    onSurfaceVariant = MutedPeriwinkle,
    surfaceContainerLowest = DeepObsidian,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = SurfaceNavy,
    surfaceContainerHigh = SurfaceNavyElevated,
    surfaceContainerHighest = SurfaceNavyHigh,
    outline = SubtleOutline,
    outlineVariant = NeonBorderGlow,
    error = SoftCoralError,
    onError = DeepObsidian,
    errorContainer = ErrorContainerDark,
    onErrorContainer = SoftCoralError
)

val VoiceWorkShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun VoiceWorkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoiceWorkColorScheme,
        typography = Typography,
        shapes = VoiceWorkShapes,
        content = content
    )
}
