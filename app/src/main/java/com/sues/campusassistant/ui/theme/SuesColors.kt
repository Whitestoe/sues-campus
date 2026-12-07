package com.sues.campusassistant.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette

/** 兼容现有页面的语义色入口；实际颜色由应用级 Appearance CompositionLocal 提供。 */
object SuesColors {
    val BackgroundTop: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.backgroundTop
    val Background: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.backgroundBottom
    val BackgroundBrush: Brush @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.backgroundBrush

    val Surface: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.surface
    val SurfaceTop: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.surfaceRaised
    val SurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.surfaceVariant
    val CardAlt: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.cardAlt
    val SurfaceContainerLowest: Color @Composable @ReadOnlyComposable
        get() = LocalAppearancePalette.current.surfaceContainerLowest
    val SurfaceContainerLow: Color @Composable @ReadOnlyComposable
        get() = LocalAppearancePalette.current.surfaceContainerLow
    val SurfaceContainer: Color @Composable @ReadOnlyComposable
        get() = LocalAppearancePalette.current.surfaceContainer
    val SurfaceContainerHigh: Color @Composable @ReadOnlyComposable
        get() = LocalAppearancePalette.current.surfaceContainerHigh
    val SurfaceContainerHighest: Color @Composable @ReadOnlyComposable
        get() = LocalAppearancePalette.current.surfaceContainerHighest
    val SurfaceDim: Color @Composable @ReadOnlyComposable get() = Background
    val SurfaceBright: Color @Composable @ReadOnlyComposable get() = SurfaceTop

    val CardBrush: Brush @Composable @ReadOnlyComposable get() =
        surfaceSpec(SurfaceKind.SECTION_CARD).brush
    val CardOutline: Color @Composable @ReadOnlyComposable get() {
        val spec = surfaceSpec(SurfaceKind.SECTION_CARD)
        return spec.outlineColor.copy(alpha = spec.outlineAlpha)
    }
    val EntryBrush: Brush @Composable @ReadOnlyComposable get() =
        surfaceSpec(SurfaceKind.ENTRY_TILE).brush
    val EntryOutline: Color @Composable @ReadOnlyComposable get() {
        val spec = surfaceSpec(SurfaceKind.ENTRY_TILE)
        return spec.outlineColor.copy(alpha = spec.outlineAlpha)
    }

    val Primary: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.accent
    val PrimaryDim: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.primaryDim
    val PrimaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.primaryContainer
    val OnPrimary: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.onAccent

    val Secondary: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.accentSecondary
    val SecondaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.secondaryContainer

    val PrimaryText: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.primaryText
    val SecondaryText: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.secondaryText
    val TertiaryText: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.tertiaryText
    val MutedText: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.mutedText

    val Success: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.success
    val Notice: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.notice
    val Warning: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.warning
    val Error: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.error

    val Divider: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.divider
    val Outline: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.outline
    val OutlineVariant: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.divider
    val Scrim: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.scrim

    val NavItem: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.navItem
    val NavItemDragging: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.surfaceVariant
    val NavActive: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.navActive

    val AccentRed: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.error
    val NavInactive: Color @Composable @ReadOnlyComposable get() = LocalAppearancePalette.current.navInactive
}

/** 背景由应用根容器统一绘制，页面保持透明以支持主题、纯色和图片模式。 */
@Composable
@ReadOnlyComposable
fun Modifier.suesScreenBackground(): Modifier = this
