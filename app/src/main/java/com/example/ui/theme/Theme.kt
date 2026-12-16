package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPreset
import com.example.data.model.ThemeMode

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseMusicTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.GALAXY_VIOLET,
    dynamicAccentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val reducedMotion = LocalReducedMotion.current
    val targetPrimary = dynamicAccentOverride ?: accentPreset.primary
    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = PulseMotion.standardTween(reducedMotion, durationMs = 300),
        label = "accent_primary"
    )

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = animatedPrimary,
            onPrimary = Color.White,
            primaryContainer = animatedPrimary.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = accentPreset.secondary,
            onSecondary = Color.Black,
            background = DarkBackground,
            onBackground = DarkOnBackground,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainerLowest = DarkBackground,
            surfaceContainerLow = Color(0xFF0C0C10),
            surfaceContainer = DarkSurface,
            surfaceContainerHigh = DarkSurfaceVariant,
            surfaceContainerHighest = DarkSurfaceContainerHigh,
            outline = DarkOutline,
            outlineVariant = DarkOutline.copy(alpha = 0.55f)
        )
    } else {
        lightColorScheme(
            primary = animatedPrimary,
            onPrimary = Color.White,
            primaryContainer = animatedPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = animatedPrimary,
            secondary = accentPreset.secondary,
            onSecondary = Color.White,
            background = LightBackground,
            onBackground = LightOnBackground,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = Color(0xFFF9F9FC),
            surfaceContainer = LightSurface,
            surfaceContainerHigh = LightSurfaceVariant,
            surfaceContainerHighest = LightSurfaceContainerHigh,
            outline = LightOutline,
            outlineVariant = LightOutline.copy(alpha = 0.6f)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
