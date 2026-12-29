package com.sues.campusassistant.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.appearance.ThemeMode

/**
 * 统一的容器层级。视觉权重从高到低：
 * - [PRIMARY]：每页至多一个，强调描边 + 轻微阴影 + 20dp 圆角（如首页校园卡、外观预览）。
 * - [STANDARD]：默认内容容器，平面底色 + 1dp 结构描边，无阴影，16dp 圆角。
 * - [TONAL]：分组列表/次级容器，低对比色块，无描边无阴影。
 * - [OUTLINED]：最轻的平坦描边容器，14dp 圆角，无阴影。
 *
 * 所有层级都复用用户透明度与图片背景安全下限，暗色/浅色/图片模式自动适配。
 */
enum class CardTier { PRIMARY, STANDARD, TONAL, OUTLINED }

@Immutable
data class ContainerSpec(
    val tier: CardTier,
    val brush: Brush,
    val shape: RoundedCornerShape,
    val outlineColor: Color,
    val outlineWidth: Dp,
    val ambientColor: Color,
    val spotColor: Color,
    val elevation: Dp,
    val topHighlight: Float,
    val mode: ThemeMode,
)

@Composable
@ReadOnlyComposable
fun containerSpec(tier: CardTier): ContainerSpec {
    val palette = LocalAppearancePalette.current
    val settings = LocalAppearanceSettings.current
    val mode = currentThemeMode()
    val isLight = mode == ThemeMode.LIGHT
    val opacity = effectiveSurfaceOpacity(settings, mode)
    val shadowScale = if (isLight) SuesDesignTokens.Opacity.ShadowScaleLight else 1f
    val hairline = if (isLight) palette.cardBorder else palette.outline.copy(alpha = SuesDesignTokens.Opacity.Hairline)
    val raised = palette.surfaceRaised.copy(alpha = opacity)
    val base = palette.surface.copy(alpha = opacity)
    val tonal = palette.surfaceContainerLow.copy(alpha = opacity)
    return when (tier) {
        CardTier.PRIMARY -> {
            val level = SuesDesignTokens.Elevation.Level1
            ContainerSpec(
                tier = tier,
                brush = Brush.verticalGradient(listOf(raised, tonal)),
                shape = RoundedCornerShape(20.dp),
                outlineColor = palette.accent.copy(alpha = if (isLight) 0.55f else 0.50f),
                outlineWidth = 1.5.dp,
                ambientColor = palette.scrim.copy(alpha = level.ambientAlpha * shadowScale),
                spotColor = palette.scrim.copy(alpha = level.keyAlpha * shadowScale),
                elevation = level.blur * 0.75f,
                topHighlight = if (isLight) {
                    SuesDesignTokens.Opacity.TopHighlightLight
                } else {
                    SuesDesignTokens.Opacity.TopHighlight
                },
                mode = mode,
            )
        }
        CardTier.STANDARD -> ContainerSpec(
            tier = tier,
            brush = Brush.verticalGradient(listOf(raised, base)),
            shape = RoundedCornerShape(16.dp),
            outlineColor = hairline,
            outlineWidth = 1.dp,
            ambientColor = Color.Transparent,
            spotColor = Color.Transparent,
            elevation = 0.dp,
            topHighlight = 0f,
            mode = mode,
        )
        CardTier.TONAL -> ContainerSpec(
            tier = tier,
            brush = Brush.verticalGradient(listOf(tonal, tonal)),
            shape = RoundedCornerShape(16.dp),
            outlineColor = Color.Transparent,
            outlineWidth = 0.dp,
            ambientColor = Color.Transparent,
            spotColor = Color.Transparent,
            elevation = 0.dp,
            topHighlight = 0f,
            mode = mode,
        )
        CardTier.OUTLINED -> ContainerSpec(
            tier = tier,
            brush = Brush.verticalGradient(listOf(base, base)),
            shape = RoundedCornerShape(14.dp),
            outlineColor = hairline,
            outlineWidth = 1.dp,
            ambientColor = Color.Transparent,
            spotColor = Color.Transparent,
            elevation = 0.dp,
            topHighlight = 0f,
            mode = mode,
        )
    }
}

/** 按统一层级给容器加背景、描边与（仅 PRIMARY 的）轻微阴影。 */
@Composable
fun Modifier.containerSurface(tier: CardTier): Modifier {
    val spec = containerSpec(tier)
    var result = this
    if (spec.elevation > 0.dp) {
        result = result.shadow(
            elevation = spec.elevation,
            shape = spec.shape,
            ambientColor = spec.ambientColor,
            spotColor = spec.spotColor,
        )
    }
    result = result
        .clip(spec.shape)
        .background(spec.brush, spec.shape)
    if (spec.outlineWidth > 0.dp) {
        result = result.border(spec.outlineWidth, spec.outlineColor, spec.shape)
    }
    return result
}
