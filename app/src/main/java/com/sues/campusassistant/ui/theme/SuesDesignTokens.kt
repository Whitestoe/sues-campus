package com.sues.campusassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.ui.appearance.BackgroundMode
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.appearance.ThemeMode

/** 全局纯视觉 token；不参与业务状态、持久化或组件 ID。 */
object SuesDesignTokens {
    object Space {
        val XXS = 4.dp
        val XS = 8.dp
        val SM = 12.dp
        val MD = 16.dp
        val LG = 20.dp
        val XL = 24.dp
        val XXL = 32.dp
        val Section = 40.dp
        val GridGap = 12.dp
        val SafeAreaBottom = 24.dp

        fun pagePadding(width: Dp): Dp = when {
            width >= 600.dp -> 24.dp
            width >= 412.dp -> 20.dp
            else -> 16.dp
        }

        fun cardPadding(width: Dp): Dp = when {
            width >= 600.dp -> 20.dp
            width < 360.dp -> 12.dp
            else -> 16.dp
        }

        /**
         * v1.3 侧栏宽度（SUES_UI_FIX_AGENT_HANDOFF.md §4.1）。
         * 在侧栏容器宽度处收敛，而不是改文字或 padding。
         * 最长导航标签「便捷入口 / 外观设置」4 字 @14sp 约 56dp，
         * 加上外部与行内 padding、强调条和间距后，156dp 起即可单行显示。
         */
        fun sidebarWidth(screenWidthDp: Int): Dp = when {
            screenWidthDp < 360 -> 128.dp
            screenWidthDp < 600 -> 136.dp
            screenWidthDp < 840 -> 144.dp
            else -> 152.dp
        }
    }

    object Radius {
        val XS = 4.dp
        val SM = 8.dp
        val MD = 12.dp
        val LG = 16.dp
        val XL = 20.dp
        val Card = 24.dp
        val Sheet = 28.dp
        val Pill = 999.dp

        val AccentBar = XS
        val Chip = SM
        val Control = MD
        val SidebarItem = MD
        val EntryTile = LG
        val IconContainer = LG
        // 卡片体系收敛：普通容器不再使用 24dp 的大圆角与重阴影；
        // 强调容器（PRIMARY）由 ContainerTiers 单独控制为 20dp + 轻微阴影。
        val SectionCard = 18.dp
        val WidgetCard = 18.dp
    }

    object Type {
        val PageTitle = 19.sp
        val PageSubtitle = 12.sp
        val SectionTitle = 15.sp
        val WidgetTitle = 13.sp
        val WidgetBadge = 12.sp
        val WidgetPrimaryCompact = 30.sp
        val WidgetPrimaryWide = 34.sp
        val WidgetUnit = 13.sp
        val WidgetSecondary = 13.sp
        val WidgetTertiary = 12.sp
        val WidgetAction = 13.sp
        val EntryName = 13.sp
        val EntryStatus = 12.sp
        val MinSp = 12.sp
        const val MaxLinesEntryName = 2
        const val MaxLinesPrimaryValue = 2
        const val WidePrimarySplit = 0.60f
        val MeterHeight = 2.dp
        val WidgetPadding = 12.dp
        val TitleRowHeight = 20.dp
        val InnerGapTight = 4.dp
        val InnerGapNormal = 8.dp
    }

    object Elevation {
        data class Level(
            val ambientAlpha: Float,
            val keyAlpha: Float,
            val blur: Dp,
        )

        val Level0 = Level(0f, 0f, 0.dp)
        val Level1 = Level(0.10f, 0.06f, 6.dp)
        val Level2 = Level(0.16f, 0.10f, 14.dp)
        val Level3 = Level(0.20f, 0.14f, 24.dp)
    }

    object Opacity {
        const val WidgetMin = 0.5f
        const val WidgetMax = 1f
        const val WidgetDefault = 0.92f
        const val ImageModeFloor = WidgetMin
        const val ImageModeFloorLight = WidgetMin
        const val SectionCardDefault = 1f
        const val Hairline = 0.12f
        // v1.3：浅色描边改为不透明最终色，不再用 0.14 alpha 冲淡。
        // HairlineLight 保留为历史常量，surfaceSpec / SuesColors 已不再引用它。
        const val BorderAlphaLight = 1f
        const val HairlineLight = 0.14f
        const val TopHighlight = 0.10f
        const val TopHighlightLight = 0.70f
        const val ShadowScaleLight = 0.60f
        const val ScrimImage = 0.48f
        const val ScrimModal = 0.52f
        // IMAGE 模式背景遮罩：用户仍可通过 widgetOpacity 把卡片调到 50%，但图片
        // 本身必须先被压进「所有文字色的安全明度区」。亮色用 surfaceRaised 提亮、
        // 深色用 scrim 压暗，取值为 12 套调色板 + 纯黑/纯白最坏照片 + 半透明卡片
        // 合成后的保守值（ThemeContainerContrastTest 覆盖验证）。
        const val ImageScrimLight = 0.90f
        const val ImageScrimDark = 0.82f
        const val StatePressed = 0.12f
        const val StateDisabled = 0.38f
        const val StateDragging = 0.62f
        const val StateSelected = 0.14f
    }

    object Touch {
        // Android 无障碍基线：Material 触控目标不小于 48dp（iOS 仍为 44pt）。
        val MinTarget = 48.dp
    }
}

/**
 * Material 3 语义排版映射。应用内自定义文本仍可显式使用 [SuesDesignTokens.Type]，
 * 这里保证 Material 组件与默认文本在同一套字号/行高上缩放。
 */
val SuesMaterialTypography = Typography(
    titleLarge = TextStyle(
        fontSize = SuesDesignTokens.Type.PageTitle,
        lineHeight = SuesDesignTokens.Type.PageTitle * 1.35f,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = SuesDesignTokens.Type.SectionTitle,
        lineHeight = SuesDesignTokens.Type.SectionTitle * 1.4f,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = SuesDesignTokens.Type.WidgetTitle,
        lineHeight = SuesDesignTokens.Type.WidgetTitle * 1.4f,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontSize = SuesDesignTokens.Type.PageSubtitle,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = SuesDesignTokens.Type.WidgetBadge,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = SuesDesignTokens.Type.MinSp,
        lineHeight = 16.sp,
    ),
)

val SuesMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(SuesDesignTokens.Radius.XS),
    small = RoundedCornerShape(SuesDesignTokens.Radius.SM),
    medium = RoundedCornerShape(SuesDesignTokens.Radius.MD),
    large = RoundedCornerShape(SuesDesignTokens.Radius.LG),
    extraLarge = RoundedCornerShape(SuesDesignTokens.Radius.Card),
)

@Composable
@ReadOnlyComposable
fun currentThemeMode(): ThemeMode =
    LocalAppearanceSettings.current.appearanceMode.resolveThemeMode(isSystemInDarkTheme())

fun effectiveSurfaceOpacity(
    settings: com.sues.campusassistant.ui.appearance.AppearanceSettings,
    mode: ThemeMode,
): Float {
    val base = settings.widgetOpacity.coerceIn(
        SuesDesignTokens.Opacity.WidgetMin,
        SuesDesignTokens.Opacity.WidgetMax,
    )
    if (settings.backgroundMode != BackgroundMode.IMAGE) return base
    val floor = if (mode == ThemeMode.LIGHT) {
        SuesDesignTokens.Opacity.ImageModeFloorLight
    } else {
        SuesDesignTokens.Opacity.ImageModeFloor
    }
    return maxOf(base, floor)
}

enum class SurfaceKind {
    SECTION_CARD,
    WIDGET,
    ENTRY_TILE,
    SHEET,
}

data class SurfaceSpec(
    val brush: Brush,
    val shape: RoundedCornerShape,
    val outlineColor: Color,
    val outlineAlpha: Float,
    val ambientColor: Color,
    val spotColor: Color,
    val elevation: Dp,
    val mode: ThemeMode,
)

@Composable
@ReadOnlyComposable
fun surfaceSpec(kind: SurfaceKind): SurfaceSpec {
    val palette = LocalAppearancePalette.current
    val settings = LocalAppearanceSettings.current
    val mode = currentThemeMode()
    val componentSurface = kind == SurfaceKind.WIDGET || kind == SurfaceKind.ENTRY_TILE
    // 页面卡与组件卡统一读取用户透明度；仅弹窗保持高不透明以承载操作。
    val opacity = when (kind) {
        SurfaceKind.SHEET -> SuesDesignTokens.Opacity.SectionCardDefault
        SurfaceKind.SECTION_CARD,
        SurfaceKind.WIDGET,
        SurfaceKind.ENTRY_TILE -> effectiveSurfaceOpacity(settings, mode)
    }
    // 普通卡片/入口瓦片默认无阴影，仅保留 1dp 描边区分边界；
    // 强调层级由 containerSpec(CardTier.PRIMARY) 提供。
    val level = when (kind) {
        SurfaceKind.SECTION_CARD,
        SurfaceKind.WIDGET,
        SurfaceKind.ENTRY_TILE -> SuesDesignTokens.Elevation.Level0
        SurfaceKind.SHEET -> SuesDesignTokens.Elevation.Level3
    }
    val shape = RoundedCornerShape(
        when (kind) {
            SurfaceKind.SECTION_CARD -> SuesDesignTokens.Radius.SectionCard
            SurfaceKind.WIDGET -> SuesDesignTokens.Radius.WidgetCard
            SurfaceKind.ENTRY_TILE -> SuesDesignTokens.Radius.EntryTile
            SurfaceKind.SHEET -> SuesDesignTokens.Radius.Sheet
        },
    )
    val shadowScale = if (mode == ThemeMode.LIGHT) {
        SuesDesignTokens.Opacity.ShadowScaleLight
    } else {
        1f
    }
    val outlineAlpha = if (mode == ThemeMode.LIGHT) {
        // v1.3：浅色描边不透明；1px 边界在正常观看距离清晰可辨，
        // 且不会退化成厚重黑边（色值本身是中性的 neutral(70~76)）。
        SuesDesignTokens.Opacity.BorderAlphaLight
    } else {
        SuesDesignTokens.Opacity.Hairline
    }
    val outlineColor = if (mode == ThemeMode.LIGHT) {
        // 浅色：独立中性描边语义色，直接就是 alpha 合成后的最终色；
        // 组件卡更白，故 widgetBorder 比 cardBorder 略深一档。
        if (componentSurface) palette.widgetBorder else palette.cardBorder
    } else if (componentSurface) {
        // 结构描边使用主题的中性边框；强调色只留给选中态和指示元素。
        palette.widgetBorder
    } else {
        palette.outline
    }
    return SurfaceSpec(
        brush = Brush.verticalGradient(
            listOf(
                palette.surfaceRaised.copy(alpha = opacity),
                palette.surface.copy(alpha = opacity),
            ),
        ),
        shape = shape,
        outlineColor = outlineColor,
        outlineAlpha = outlineAlpha,
        ambientColor = palette.scrim.copy(alpha = level.ambientAlpha * shadowScale),
        spotColor = palette.scrim.copy(alpha = level.keyAlpha * shadowScale),
        elevation = level.blur,
        mode = mode,
    )
}
