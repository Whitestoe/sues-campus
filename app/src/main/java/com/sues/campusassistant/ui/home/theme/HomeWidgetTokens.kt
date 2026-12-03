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
    val CardPadding = 14.dp
    val CardRadius = 22.dp
    val HeaderHeight = 24.dp
    val ActionHeight = 32.dp
    val RemoveTouchSize = 32.dp
    val WidePrimaryFraction = 0.55f

    val TitleSize = 12.sp
    val BadgeSize = 10.sp
    val PrimaryValueSize = 28.sp
    val PrimaryWideValueSize = 32.sp
    val PrimaryUnitSize = 11.sp
    val SecondarySize = 11.sp
    val TertiarySize = 10.sp
    val ActionTextSize = 11.sp

    fun columnsFor(width: Dp): Int = when {
        width >= 840.dp -> 4
        width >= 600.dp -> 3
        else -> 2
    }

    fun heightForContentWidth(width: Dp, fontScale: Float): Dp {
        val base = when {
            width < 150.dp -> 216.dp
            width < 190.dp -> 204.dp
            else -> 188.dp
        }
        val extraForFontScale = ((fontScale - 1f).coerceAtLeast(0f) * 64f).dp
        return base + extraForFontScale
    }

    val CardBrush: Brush @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.cardBrush
    val CardOutline: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.overlay
    val ShadowColor: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.shadow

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
    val PlaceholderFill: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.notice.copy(alpha = 0.14f)
    val PlaceholderIdleFill: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.surface.copy(alpha = 0.12f)
    val PlaceholderBorder: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.notice
    val PlaceholderIdleBorder: Color @Composable @ReadOnlyComposable get() = LocalWidgetTheme.current.overlay
    val PillScrim: Color @Composable @ReadOnlyComposable get() = Color.Black.copy(alpha = 0.65f)
}
