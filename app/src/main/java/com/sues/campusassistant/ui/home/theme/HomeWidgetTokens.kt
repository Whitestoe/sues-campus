package com.sues.campusassistant.ui.home.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.ui.theme.SuesColors

/** 首页原子组件统一 Design Tokens，组件内不再散落硬编码尺寸和颜色。 */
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

    /** 官方 WindowSizeClass 断点的简化版：按可用宽度而不是设备型号选择列数。 */
    fun columnsFor(width: Dp): Int = when {
        width >= 840.dp -> 4
        width >= 600.dp -> 3
        else -> 2
    }

    /**
     * 按实际内容宽度和系统字体倍率计算统一卡片高度。
     *
     * 首页传入最窄的一列宽度，添加面板传入预览宽度，保证长标题、倒计时和
     * 截止时间在窄屏、平板分栏及大字体模式下不会被固定 176dp 裁切。
     */
    fun heightForContentWidth(width: Dp, fontScale: Float): Dp {
        val base = when {
            width < 150.dp -> 216.dp
            width < 190.dp -> 204.dp
            else -> 188.dp
        }
        val extraForFontScale = ((fontScale - 1f).coerceAtLeast(0f) * 64f).dp
        return base + extraForFontScale
    }

    /** 卡片视觉：浅层渐变 + 细描边 + 柔和投影，与应用整体深蓝基调一致。 */
    val CardBrush = SuesColors.CardBrush
    val CardOutline = SuesColors.CardOutline
    val ShadowColor = SuesColors.CardShadow

    /** 标题前的短强调条。 */
    val HeaderAccentWidth = 3.dp
    val HeaderAccentHeight = 11.dp

    val TitleColor = Color(0xFFA6C1D8)
    val PrimaryText = SuesColors.PrimaryText
    val SecondaryText = SuesColors.SecondaryText
    val TertiaryText = SuesColors.TertiaryText
    val Accent = SuesColors.Primary
    val Success = SuesColors.Success
    val Warning = SuesColors.Warning
    val Error = SuesColors.Error
    val Notice = SuesColors.Notice
    val PlaceholderFill = Color(0x22F5C46B)
    val PlaceholderIdleFill = Color(0x141A3550)
    val PlaceholderBorder = Color(0xFFF5C46B)
    val PlaceholderIdleBorder = Color(0xFF365571)
    val PillScrim = Color(0x99000000)
}
