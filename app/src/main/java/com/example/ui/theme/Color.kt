package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.data.ThemeConfig
import com.example.data.ThemePresets

@Immutable
data class TvResolvedPalette(
    val config: ThemeConfig,
    val isLight: Boolean,
    val background: Color,
    val backgroundDeep: Color,
    val rail: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceTranslucent: Color,
    val panelDark: Color,
    val panelOpaque: Color,
    val cardSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val borderMuted: Color,
    val pillSurface: Color,
    val toggleTrackOff: Color,
    val scrimOverlay: Color,
    val gold: Color,
    val mint: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val accentSoft: Color,
    val focusGlow: Color,
    val accentGradient: Brush,
    val accentGradientDiagonal: Brush,
    val accentGradientVertical: Brush,
    val accentFillSubtle: Brush,
    val accentFillRail: Brush,
    val focusGlowGradient: Brush,
)

fun resolveTvPalette(config: ThemeConfig): TvResolvedPalette {
    val bg = Color(config.backgroundArgb.toInt())
    val panelBase = Color(config.panelArgb.toInt())
    val isLight = config.presetId.equals("crimson_light", ignoreCase = true) ||
        panelBase.luminance() > 0.5f ||
        bg.luminance() > 0.5f
    val bgDeep = bg
    val rail = if (isLight) Color(0xFFE5E7EB) else if (bg == Color(0xFF0B0B0D)) Color(0xFF151519) else lerp(bg, panelBase, 0.45f)
    val alpha = config.panelAlpha.coerceIn(0.45f, 1.0f)
    val surface = if (isLight) Color(0xFFF0F2F5) else panelBase
    val surfaceElevated = if (isLight) Color(0xFFE5E7EB) else panelBase
    val accent = Color(config.accentArgb.toInt())
    val secondary = accent
    val glow = accent

    val textPrimary = if (isLight) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val textSecondary = if (isLight) Color(0xFF475569) else Color(0xFFB3B3BB)
    val textMuted = if (isLight) Color(0xFF64748B) else Color(0xFFB3B3BB)
    val borderSubtle = if (isLight) Color(0xFFD5DAE2) else Color(0xFF2A2A32)
    val borderMuted = if (isLight) Color(0xFFE2E6ED) else Color(0xFF24242C)
    val pillSurface = if (isLight) Color(0xFFEAECEF) else panelBase
    val toggleTrackOff = if (isLight) Color(0xFFCBD5E1) else Color(0xFF2E2E36)
    val scrimOverlay = if (isLight) Color(0x660F172A) else Color(0x990B0B0D)

    return TvResolvedPalette(
        config = config,
        isLight = isLight,
        background = bg,
        backgroundDeep = bgDeep,
        rail = rail,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceTranslucent = panelBase.copy(alpha = alpha),
        panelDark = panelBase.copy(alpha = alpha),
        panelOpaque = panelBase,
        cardSubtle = surface,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        borderSubtle = borderSubtle,
        borderMuted = borderMuted,
        pillSurface = pillSurface,
        toggleTrackOff = toggleTrackOff,
        scrimOverlay = scrimOverlay,
        gold = if (isLight) Color(0xFFD97706) else Color(0xFFFBBF24),
        mint = if (isLight) Color(0xFF059669) else Color(0xFF34D399),
        accent = accent,
        secondaryAccent = secondary,
        accentSoft = accent,
        focusGlow = glow,
        accentGradient = SolidColor(accent),
        accentGradientDiagonal = SolidColor(accent),
        accentGradientVertical = SolidColor(accent),
        accentFillSubtle = SolidColor(accent.copy(alpha = if (isLight) 0.14f else 0.18f)),
        accentFillRail = SolidColor(accent),
        focusGlowGradient = SolidColor(glow),
    )
}

/**
 * Live Compose-State backed theme holder. Updating [apply] invalidates every composable
 * and Canvas draw pass immediately with zero restart.
 */
object TvThemeController {
    var current by mutableStateOf(resolveTvPalette(ThemePresets.CRIMSON_DARK))
        private set

    fun apply(config: ThemeConfig) {
        if (current.config != config) {
            current = resolveTvPalette(config)
        }
    }
}

// Reactive core palette tokens (defaults to Crimson Dark theme)
val TvIsLightTheme: Boolean get() = TvThemeController.current.isLight
val TvBackground: Color get() = TvThemeController.current.background
val TvBackgroundDeep: Color get() = TvThemeController.current.backgroundDeep
val TvRailBackground: Color get() = TvThemeController.current.rail
val TvSurface: Color get() = TvThemeController.current.surface
val TvSurfaceElevated: Color get() = TvThemeController.current.surfaceElevated
val TvSurfaceTranslucent: Color get() = TvThemeController.current.surfaceTranslucent
val TvPanelDark: Color get() = TvThemeController.current.panelDark
val TvPanelOpaque: Color get() = TvThemeController.current.panelOpaque
val TvCardSubtle: Color get() = TvThemeController.current.cardSubtle
val TvPillSurface: Color get() = TvThemeController.current.pillSurface
val TvToggleTrackOff: Color get() = TvThemeController.current.toggleTrackOff
val TvScrimOverlay: Color get() = TvThemeController.current.scrimOverlay

// Reactive brand & focus accents
val TvCyan: Color get() = TvThemeController.current.accent
val TvViolet: Color get() = TvThemeController.current.secondaryAccent
val TvVioletSoft: Color get() = TvThemeController.current.accentSoft
val TvFocusGlow: Color get() = TvThemeController.current.focusGlow

// Reactive borders & dividers (flip dark/light automatically)
val TvBorderSubtle: Color get() = TvThemeController.current.borderSubtle
val TvBorderMuted: Color get() = TvThemeController.current.borderMuted

// Reactive typography colors (flip dark/light automatically)
val TvTextPrimary: Color get() = TvThemeController.current.textPrimary
val TvTextSecondary: Color get() = TvThemeController.current.textSecondary
val TvTextMuted: Color get() = TvThemeController.current.textMuted

// Semantic / rail / category colors
val TvLiveRed = Color(0xFFEF4444)           // Live TV rail & live dot
val TvGuideCyan: Color get() = TvThemeController.current.accent
val TvSportsGreen = Color(0xFF22C55E)       // Sports category
val TvMoviesPurple = Color(0xFFA855F7)      // Movies rail & category
val TvEntertainmentPink = Color(0xFFEC4899) // Entertainment category
val TvNewsBlue = Color(0xFF3B82F6)          // News category
val TvSeriesOrange = Color(0xFFF97316)      // Series rail & Kids category
val TvMint: Color get() = TvThemeController.current.mint
val TvGold: Color get() = TvThemeController.current.gold
val TvDotInactive = Color(0xFF64748B)       // Inactive multi-view dot
