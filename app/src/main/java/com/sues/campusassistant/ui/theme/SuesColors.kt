package com.sues.campusassistant.ui.theme

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 应用统一色板与视觉基调。
 *
 * 深空蓝夜间主题：页面自上而下由雾蓝沉入近黑蓝，卡片用同色系浅层渐变
 * 叠加细描边与柔和投影形成层次；主色为 SUES 校徽蓝，辅色为暖金，
 * 文字分为主/次/三级灰蓝，保证暗底上的清晰对比。
 */
object SuesColors {
    /** 页面渐变：顶部雾蓝 → 底部深空蓝。 */
    val BackgroundTop = Color(0xFF0B1B2E)
    val Background = Color(0xFF050B13)
    val BackgroundBrush = Brush.verticalGradient(
        0f to BackgroundTop,
        0.45f to Color(0xFF081321),
        1f to Background,
    )

    val Surface = Color(0xFF0F1E2E)
    val SurfaceTop = Color(0xFF17293E)
    val SurfaceVariant = Color(0xFF1D3752)
    val CardAlt = Color(0xFF0A1622)

    /** 卡片渐变、细描边与投影。 */
    val CardBrush = Brush.verticalGradient(0f to SurfaceTop, 1f to Surface)
    val CardOutline = Color(0x268FB8D9)
    val CardShadow = Color(0x99000000)

    /** 主色（SUES 蓝）与容器色。 */
    val Primary = Color(0xFF5CB8FF)
    val PrimaryDim = Color(0xFF3B93D8)
    val PrimaryContainer = Color(0xFF14354F)
    val OnPrimary = Color(0xFF00212F)

    /** 辅色（暖金），用于强调与提醒。 */
    val Secondary = Color(0xFFFFC978)
    val SecondaryContainer = Color(0xFF3A2A14)

    /** 文字层级。 */
    val PrimaryText = Color(0xFFF1F7FD)
    val SecondaryText = Color(0xFFA5BACC)
    val TertiaryText = Color(0xFF7A91A6)
    val MutedText = Color(0xFFC3D5E4)
    val MutedText2 = Color(0xFF9BB5C9)

    val Success = Color(0xFF63D6B2)
    val Notice = Color(0xFFFFC978)
    val Warning = Color(0xFFFFC978)
    val Error = Color(0xFFFF7F70)

    val Divider = Color(0xFF1E3448)
    val Outline = Color(0xFF2A455E)
    val OutlineVariant = Color(0xFF1E3448)

    val NavItem = Color(0xFF0D1C2A)
    val NavItemDragging = Color(0xFF274E69)
    val NavActive = Color(0xFF14354F)

    val AccentPurple = Color(0xFFC9A6FF)
    val AccentRed = Color(0xFFFF9A8C)

    /** 未选中导航文字。 */
    val NavInactive = Color(0xFF8EA6BA)
}

/** 页面根容器统一背景：竖向雾蓝渐变，替代纯色平铺。 */
fun Modifier.suesScreenBackground(): Modifier = background(SuesColors.BackgroundBrush)
