package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val YouVideoDarkColorScheme = darkColorScheme(
    primary = CrimsonSignal,
    onPrimary = Color.White,
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = CrimsonGlow,
    secondary = AmberSpotlight,
    onSecondary = Color(0xFF1A1200),
    secondaryContainer = Color(0xFF33250B),
    onSecondaryContainer = AmberSpotlight,
    tertiary = CyanTech,
    onTertiary = Color(0xFF001A26),
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = Color(0xFF282C3A),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF222532),
    error = Color(0xFFFF5E73),
    onError = Color(0xFF3D000D)
)

private val YouVideoLightColorScheme = lightColorScheme(
    primary = CrimsonSignal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1E6),
    onPrimaryContainer = Color(0xFF4A0010),
    secondary = AmberSpotlight,
    onSecondary = Color(0xFF1F1600),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline
)

val YouVideoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun YouVideoTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) YouVideoDarkColorScheme else YouVideoLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = YouVideoTypography,
        shapes = YouVideoShapes,
        content = content
    )
}
