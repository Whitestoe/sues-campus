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
    val ActionHeight = 48.dp
    val RemoveTouchSize = 48.dp
    /** 卡片内边距 12dp 内需要让出的删除控件右上角安全宽度：4dp 外边距 + 48dp 热区 - 12dp 内边距。 */
    val EditControlSafeInset = 40.dp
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
        // 所有卡片共用同一高度，必须按内容最多的卡片留量，而不是只看单行文本：
        // 1. 标题、主值、次要信息全部是 sp，放大后原本单行的文字会折成两行；
        // 2. fontScale > 1.3 时徽标移到标题下方，标题区多占一行；
        // 3. 窄卡片每行能放的字符更少，需要更大的高度斜率。
        val extraPerScale = when {
            width < 150.dp -> 240f
            width < 190.dp -> 260f
            else -> 200f
        }
        val extraForFontScale = ((fontScale - 1f).coerceAtLeast(0f) * extraPerScale).dp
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
