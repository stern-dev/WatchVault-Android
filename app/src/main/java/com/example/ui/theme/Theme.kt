package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun VaultPalette.toColorScheme(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = textPrimary,
    primaryContainer = primaryDark,
    onPrimaryContainer = textPrimary,
    secondary = secondary,
    onSecondary = textPrimary,
    secondaryContainer = surfaceElevated,
    onSecondaryContainer = secondarySoft,
    tertiary = emerald,
    onTertiary = background,
    background = background,
    onBackground = textPrimary,
    surface = surface,
    onSurface = textPrimary,
    surfaceVariant = surfaceElevated,
    onSurfaceVariant = textSecondary,
    surfaceContainerLowest = background,
    surfaceContainerLow = surfaceContainer,
    surfaceContainer = surface,
    surfaceContainerHigh = surfaceElevated,
    outline = border,
    outlineVariant = border,
    error = primary,
    onError = textPrimary
)

val WatchVaultShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animatedPalette(target: VaultPalette): VaultPalette {
    val spec = tween<Color>(durationMillis = 280)
    val background by animateColorAsState(target.background, spec, label = "bg")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, spec, label = "surfaceElevated")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer")
    val border by animateColorAsState(target.border, spec, label = "border")
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val primaryDark by animateColorAsState(target.primaryDark, spec, label = "primaryDark")
    val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
    val secondarySoft by animateColorAsState(target.secondarySoft, spec, label = "secondarySoft")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "textSecondary")
    val textMuted by animateColorAsState(target.textMuted, spec, label = "textMuted")
    val glassFillTop by animateColorAsState(target.glassFillTop, spec, label = "glassFillTop")
    val glassFillBottom by animateColorAsState(target.glassFillBottom, spec, label = "glassFillBottom")
    val glassElevatedTop by animateColorAsState(target.glassElevatedTop, spec, label = "glassElevatedTop")
    val glassElevatedBottom by animateColorAsState(target.glassElevatedBottom, spec, label = "glassElevatedBottom")
    val glassSpecularStart by animateColorAsState(target.glassSpecularStart, spec, label = "glassSpecularStart")
    val glassSpecularEnd by animateColorAsState(target.glassSpecularEnd, spec, label = "glassSpecularEnd")
    val ambientOrbPrimary by animateColorAsState(target.ambientOrbPrimary, spec, label = "ambientOrbPrimary")
    val ambientOrbSecondary by animateColorAsState(target.ambientOrbSecondary, spec, label = "ambientOrbSecondary")

    return VaultPalette(
        background = background,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceContainer = surfaceContainer,
        border = border,
        primary = primary,
        primaryDark = primaryDark,
        secondary = secondary,
        secondarySoft = secondarySoft,
        emerald = target.emerald,
        amber = target.amber,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        glassFillTop = glassFillTop,
        glassFillBottom = glassFillBottom,
        glassElevatedTop = glassElevatedTop,
        glassElevatedBottom = glassElevatedBottom,
        glassSpecularStart = glassSpecularStart,
        glassSpecularEnd = glassSpecularEnd,
        ambientOrbPrimary = ambientOrbPrimary,
        ambientOrbSecondary = ambientOrbSecondary
    )
}

@Composable
fun WatchVaultTheme(
    themePreset: VaultThemePreset = VaultThemePreset.DARK_SLATE,
    content: @Composable () -> Unit
) {
    val resolvedPalette = animatedPalette(paletteForPreset(themePreset))

    CompositionLocalProvider(LocalVaultPalette provides resolvedPalette) {
        MaterialTheme(
            colorScheme = resolvedPalette.toColorScheme(),
            typography = Typography,
            shapes = WatchVaultShapes,
            content = content
        )
    }
}
