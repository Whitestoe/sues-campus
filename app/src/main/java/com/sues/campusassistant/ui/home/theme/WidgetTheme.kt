package com.sues.campusassistant.ui.home.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.AppearanceSettings
import com.sues.campusassistant.ui.appearance.SemanticPalette

@Immutable
data class WidgetTheme(
    val surface: Color,
    val surfaceRaised: Color,
    val overlay: Color,
    val shadow: Color,
    val title: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val notice: Color,
) {
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(surfaceRaised, surface))
}

val LocalWidgetTheme = compositionLocalOf {
    widgetTheme(AppearancePalettes.AmoledBlack, AppearanceSettings())
}

fun widgetTheme(
    palette: SemanticPalette,
    settings: AppearanceSettings,
): WidgetTheme {
    val opacity = effectiveWidgetOpacity(settings)
    return WidgetTheme(
        surface = palette.widgetSurface.copy(alpha = opacity),
        surfaceRaised = palette.surfaceRaised.copy(alpha = opacity),
        overlay = palette.widgetOverlay,
        shadow = Color.Black.copy(alpha = 0.55f),
        title = palette.secondaryText,
        primaryText = palette.primaryText,
        secondaryText = palette.secondaryText,
        tertiaryText = palette.tertiaryText,
        accent = palette.accent,
        success = palette.success,
        warning = palette.warning,
        error = palette.error,
        notice = palette.accentSecondary,
    )
}

fun effectiveWidgetOpacity(settings: AppearanceSettings): Float {
    return settings.widgetOpacity.coerceIn(0.65f, 1f)
}

@Composable
@ReadOnlyComposable
fun currentWidgetTheme(): WidgetTheme = LocalWidgetTheme.current
