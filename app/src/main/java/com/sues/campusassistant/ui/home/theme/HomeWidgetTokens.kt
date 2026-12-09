package com.sues.campusassistant.ui.home.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 尺寸保持静态，颜色统一从当前组件的 CompositionLocal 主题读取。 */
object HomeWidgetTokens {
    val ScreenPadding = 16.dp
    val GridGap = 12.dp
    val CardPadding = 12.dp
    val CardRadius = 24.dp
    val HeaderHeight = 20.dp
    val ActionHeight = 44.dp
    val RemoveTouchSize = 44.dp
    val WidePrimaryFraction = 0.60f

    val TitleSize = 13.sp
    val BadgeSize = 12.sp
    val PrimaryValueSize = 30.sp
    val PrimaryWideValueSize = 34.sp
    val PrimaryUnitSize = 13.sp
    val SecondarySize = 13.sp
    val TertiarySize = 12.sp
    val ActionTextSize = 13.sp

    fun columnsFor(width: Dp): Int = when {
        width >= 840.dp -> 4
        width >= 600.dp -> 3
        else -> 2
    }

    fun heightForContentWidth(width: Dp, fontScale: Float): Dp {
        val base = when {
            width < 150.dp -> 224.dp
            width < 190.dp -> 212.dp
            else -> 196.dp
        }
        // 卡片里的字号全部是 sp，1.5~2.0 号字体时每号至少多出 110dp 才放得下
        // 主数值 + 标题 + 两行次要信息，取 120dp 留一点余量。
        val extraForFontScale = ((fontScale - 1f).coerceAtLeast(0f) * 120f).dp
        return base + extraForFontScale
    }

    val CardBrush: Brush @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.cardBrush
    val CardOutline: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.overlay

    val HeaderAccentWidth = 3.dp
    val HeaderAccentHeight = 11.dp

    val TitleColor: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.title
    val PrimaryText: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.primaryText
    val SecondaryText: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.secondaryText
    val TertiaryText: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.tertiaryText
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.accent
    val Success: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.success
    val Warning: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.warning
    val Error: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.error
    val Notice: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.notice
    val topHighlightColor: Color @Composable @ReadOnlyComposable get() =
        LocalWidgetTheme.current.topHighlight
    val PlaceholderFill: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.notice.copy(alpha = 0.14f)
    val PlaceholderIdleFill: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.surface.copy(alpha = 0.12f)
    val PlaceholderBorder: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.notice
    val PlaceholderIdleBorder: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.overlay
    val PillScrim: Color @Composable @ReadOnlyComposable get() = Color.Black.copy(alpha = 0.65f)
}
