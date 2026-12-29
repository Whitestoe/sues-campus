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
import com.sues.campusassistant.ui.appearance.ThemeMode
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.CardTier
import com.sues.campusassistant.ui.theme.effectiveSurfaceOpacity

@Immutable
data class WidgetTheme(
    val surface: Color,
    val surfaceRaised: Color,
    val overlay: Color,
    val title: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val notice: Color,
    val hairline: Color,
    val topHighlight: Color,
) {
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(surfaceRaised, surface))
}

val LocalWidgetTheme = compositionLocalOf {
    widgetTheme(AppearancePalettes.AmoledBlack, AppearanceSettings())
}

/** 当前首页组件使用的卡片层级：校园卡为每页仅有的 PRIMARY，其余为 STANDARD。 */
val LocalWidgetTier = compositionLocalOf { CardTier.STANDARD }

fun widgetTheme(
    palette: SemanticPalette,
    settings: AppearanceSettings,
): WidgetTheme {
    val opacity = effectiveSurfaceOpacity(settings, palette.mode)
    val isLight = palette.mode == ThemeMode.LIGHT
    // 结构描边始终使用中性边框，避免石墨主题出现蓝色组件边框。
    val overlay = if (isLight) {
        palette.widgetBorder
    } else {
        palette.widgetBorder.copy(alpha = SuesDesignTokens.Opacity.Hairline)
    }
    return WidgetTheme(
        surface = palette.widgetSurface.copy(alpha = opacity),
        surfaceRaised = palette.surfaceRaised.copy(alpha = opacity),
        overlay = overlay,
        title = palette.secondaryText,
        primaryText = palette.primaryText,
        secondaryText = palette.secondaryText,
        tertiaryText = palette.tertiaryText,
        accent = palette.accent,
        success = palette.success,
        warning = palette.warning,
        error = palette.error,
        notice = palette.notice,
        hairline = palette.hairline,
        topHighlight = Color.White.copy(
            alpha = if (isLight) {
                SuesDesignTokens.Opacity.TopHighlightLight
            } else {
                SuesDesignTokens.Opacity.TopHighlight
            },
        ),
    )
}

@Composable
@ReadOnlyComposable
fun currentWidgetTheme(): WidgetTheme = LocalWidgetTheme.current
