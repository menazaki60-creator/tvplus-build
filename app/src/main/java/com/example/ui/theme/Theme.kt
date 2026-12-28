package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.data.ThemeConfig

// Reactive reusable gradient brushes driven by TvThemeController
val TvAccentGradient: Brush get() = TvThemeController.current.accentGradient
val TvAccentGradientDiagonal: Brush get() = TvThemeController.current.accentGradientDiagonal
val TvAccentGradientVertical: Brush get() = TvThemeController.current.accentGradientVertical
val TvAccentFillSubtle: Brush get() = TvThemeController.current.accentFillSubtle
val TvAccentFillRail: Brush get() = TvThemeController.current.accentFillRail
val TvFocusGlowGradient: Brush get() = TvThemeController.current.focusGlowGradient

@Composable
fun TvPlusTheme(
    themeConfig: ThemeConfig = TvThemeController.current.config,
    content: @Composable () -> Unit,
) {
    // Keep Compose snapshot state synchronized with persisted ThemeConfig
    TvThemeController.apply(themeConfig)
    val palette = TvThemeController.current

    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.accent.copy(alpha = 0.14f),
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = palette.secondaryAccent.copy(alpha = 0.16f),
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.mint,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle,
            outlineVariant = palette.borderMuted,
            error = TvLiveRed,
            onError = Color.White,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.accent.copy(alpha = 0.24f),
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.secondaryAccent,
            onSecondary = palette.textPrimary,
            secondaryContainer = palette.secondaryAccent.copy(alpha = 0.26f),
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.mint,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle,
            outlineVariant = palette.borderMuted,
            error = TvLiveRed,
            onError = Color.White,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TvTypography,
        content = content,
    )
}
