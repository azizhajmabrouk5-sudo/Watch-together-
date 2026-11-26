package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SyncStageDarkColorScheme = darkColorScheme(
    primary = NeonCoral,
    onPrimary = Color.White,
    primaryContainer = NeonCoralContainer,
    onPrimaryContainer = OnNeonCoralContainer,
    secondary = CyberCyan,
    onSecondary = Color(0xFF042220),
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = OnCyberCyanContainer,
    tertiary = AmberGold,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = OnAmberGoldContainer,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = StageSurface,
    onSurface = TextPrimary,
    surfaceVariant = StageSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = StageSurfaceElevated,
    surfaceContainerHighest = StageSurfaceHighest,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1F2538),
    error = ErrorRed,
    onError = Color(0xFF2A0507),
    errorContainer = ErrorRedContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val SyncStageLightColorScheme = lightColorScheme(
    primary = LightCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E0),
    onPrimaryContainer = Color(0xFF400012),
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBDF5EE),
    onSecondaryContainer = Color(0xFF00201D),
    tertiary = Color(0xFF8C5A00),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFCBD2E3),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val SyncStageShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SyncStageTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SyncStageDarkColorScheme else SyncStageLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SyncStageTypography,
        shapes = SyncStageShapes,
        content = content
    )
}
