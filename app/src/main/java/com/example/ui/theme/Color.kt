package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class VaultThemePreset(
    val storageKey: String,
    val displayName: String,
    val subtitle: String
) {
    DARK_SLATE(
        storageKey = "dark_slate",
        displayName = "Dark Slate",
        subtitle = "Cinema zinc"
    ),
    OLED_BLACK(
        storageKey = "oled_black",
        displayName = "OLED Black",
        subtitle = "Pure #000000"
    ),
    CRIMSON_ACCENT(
        storageKey = "crimson_accent",
        displayName = "Crimson",
        subtitle = "Warm velvet"
    );

    companion object {
        fun fromKey(raw: String?): VaultThemePreset =
            entries.firstOrNull { it.storageKey == raw } ?: DARK_SLATE
    }
}

@Immutable
data class VaultPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceContainer: Color,
    val border: Color,
    val primary: Color,
    val primaryDark: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val emerald: Color,
    val amber: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassElevatedTop: Color,
    val glassElevatedBottom: Color,
    val glassSpecularStart: Color,
    val glassSpecularEnd: Color,
    val ambientOrbPrimary: Color,
    val ambientOrbSecondary: Color
)

val DarkSlatePalette = VaultPalette(
    background = Color(0xFF09090B),
    surface = Color(0xFF18181B),
    surfaceElevated = Color(0xFF222228),
    surfaceContainer = Color(0xFF121215),
    border = Color(0xFF27272A),
    primary = Color(0xFFE50914),
    primaryDark = Color(0xFFB20710),
    secondary = Color(0xFF6366F1),
    secondarySoft = Color(0xFF818CF8),
    emerald = Color(0xFF10B981),
    amber = Color(0xFFF59E0B),
    textPrimary = Color(0xFFFAFAFA),
    textSecondary = Color(0xFFA1A1AA),
    textMuted = Color(0xFF71717A),
    glassFillTop = Color(0xCC24242E),
    glassFillBottom = Color(0xB314141A),
    glassElevatedTop = Color(0xD930303D),
    glassElevatedBottom = Color(0xBF1C1C24),
    glassSpecularStart = Color(0x59FFFFFF),
    glassSpecularEnd = Color(0x474B4B5E),
    ambientOrbPrimary = Color(0x3DE50914),
    ambientOrbSecondary = Color(0x386366F1)
)

val OledBlackPalette = VaultPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0A0D),
    surfaceElevated = Color(0xFF141419),
    surfaceContainer = Color(0xFF000000),
    border = Color(0xFF22222A),
    primary = Color(0xFFE50914),
    primaryDark = Color(0xFFB20710),
    secondary = Color(0xFF6366F1),
    secondarySoft = Color(0xFF939BFF),
    emerald = Color(0xFF10B981),
    amber = Color(0xFFF59E0B),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB4B4BD),
    textMuted = Color(0xFF7B7B86),
    glassFillTop = Color(0xBF16161E),
    glassFillBottom = Color(0xAD07070A),
    glassElevatedTop = Color(0xCC20202B),
    glassElevatedBottom = Color(0xB80E0E14),
    glassSpecularStart = Color(0x66FFFFFF),
    glassSpecularEnd = Color(0x473D3D4D),
    ambientOrbPrimary = Color(0x21E50914),
    ambientOrbSecondary = Color(0x1F6366F1)
)

val CrimsonAccentPalette = VaultPalette(
    background = Color(0xFF0D0608),
    surface = Color(0xFF1B0E12),
    surfaceElevated = Color(0xFF28151B),
    surfaceContainer = Color(0xFF14090C),
    border = Color(0xFF3F1D27),
    primary = Color(0xFFFF1E2D),
    primaryDark = Color(0xFFC80B1A),
    secondary = Color(0xFFE11D48),
    secondarySoft = Color(0xFFFB7185),
    emerald = Color(0xFF10B981),
    amber = Color(0xFFF59E0B),
    textPrimary = Color(0xFFFFF5F6),
    textSecondary = Color(0xFFD1B3BA),
    textMuted = Color(0xFF947078),
    glassFillTop = Color(0xCC2E141C),
    glassFillBottom = Color(0xB516080D),
    glassElevatedTop = Color(0xD93C1A25),
    glassElevatedBottom = Color(0xBF220D14),
    glassSpecularStart = Color(0x61FFD8DF),
    glassSpecularEnd = Color(0x52752B3C),
    ambientOrbPrimary = Color(0x42FF1E2D),
    ambientOrbSecondary = Color(0x38E11D48)
)

fun paletteForPreset(preset: VaultThemePreset): VaultPalette = when (preset) {
    VaultThemePreset.DARK_SLATE -> DarkSlatePalette
    VaultThemePreset.OLED_BLACK -> OledBlackPalette
    VaultThemePreset.CRIMSON_ACCENT -> CrimsonAccentPalette
}

val LocalVaultPalette = staticCompositionLocalOf { DarkSlatePalette }

val VaultBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.background

val VaultSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.surface

val VaultSurfaceElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.surfaceElevated

val VaultSurfaceContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.surfaceContainer

val VaultBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.border

val VaultCrimson: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.primary

val VaultCrimsonDark: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.primaryDark

val VaultIndigo: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.secondary

val VaultIndigoSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.secondarySoft

val VaultEmerald: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.emerald

val VaultAmber: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.amber

val VaultTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.textPrimary

val VaultTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.textSecondary

val VaultTextMuted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.textMuted

val VaultGlassFillTop: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassFillTop

val VaultGlassFillBottom: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassFillBottom

val VaultGlassElevatedTop: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassElevatedTop

val VaultGlassElevatedBottom: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassElevatedBottom

val VaultGlassSpecularStart: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassSpecularStart

val VaultGlassSpecularEnd: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.glassSpecularEnd

val VaultAmbientOrbPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.ambientOrbPrimary

val VaultAmbientOrbSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultPalette.current.ambientOrbSecondary
