package com.sues.campusassistant.ui.theme

// AUTO-GENERATED from shared/design-tokens.json. Do not edit by hand.
// Change the value in the JSON, then run tools/generate-design-tokens.ps1 (Android is the baseline).

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object GeneratedDesignTokens {
    object Space {
        val Xxs = 4.dp
        val Xs = 8.dp
        val Sm = 12.dp
        val Md = 16.dp
        val Lg = 20.dp
        val Xl = 24.dp
        val Xxl = 32.dp
        val Section = 40.dp
        val GridGap = 12.dp
        val SafeAreaBottom = 24.dp
        const val PagePaddingWide = 24
        const val PagePaddingMedium = 20
        const val PagePaddingCompact = 16
        const val PagePaddingWideThreshold = 600
        const val PagePaddingMediumThreshold = 412

        fun pagePadding(widthDp: Float): Float = when {
            widthDp >= 600 -> 24f
            widthDp >= 412 -> 20f
            else -> 16f
        }
    }
    object Radius {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 12.dp
        val Lg = 16.dp
        val Xl = 20.dp
        val Card = 24.dp
        val Sheet = 28.dp
        val Pill = 999.dp
        val AccentBar = 2.dp
        val Chip = 8.dp
        val Control = 12.dp
        val SidebarItem = 12.dp
        val EntryTile = 16.dp
        val IconContainer = 16.dp
        val SectionCard = 24.dp
        val WidgetCard = 24.dp
    }
    object Typography {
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
        val SidebarItem = 13.sp
        val SidebarHeaderTitle = 20.sp
        val SidebarHeaderSubtitle = 11.sp
        val TopBarTitle = 19.sp
        val TopBarSubtitle = 12.sp
        val TopBarAction = 12.sp
        val MinPointSize = 12.sp
    }
    object Elevation {
        data class Level(
            val ambientAlpha: Float,
            val keyAlpha: Float,
            val blur: androidx.compose.ui.unit.Dp,
        )

        val Level0 = Level(0f, 0f, 0.dp)
        val Level1 = Level(0.1f, 0.06f, 6.dp)
        val Level2 = Level(0.16f, 0.1f, 14.dp)
        val Level3 = Level(0.2f, 0.14f, 24.dp)
    }
    object Opacity {
        const val WidgetMin = 0.5f
        const val WidgetMax = 1f
        const val WidgetDefault = 0.92f
        const val ImageModeFloor = 0.5f
        const val ImageModeFloorLight = 0.5f
        const val SectionCardDefault = 1f
        const val Hairline = 0.12f
        const val BorderAlphaLight = 1f
        const val HairlineLight = 0.14f
        const val TopHighlight = 0.1f
        const val TopHighlightLight = 0.7f
        const val ShadowScaleLight = 0.6f
        const val ScrimImage = 0.48f
        const val ScrimImageLight = 0.24f
        const val ScrimModal = 0.52f
        const val StatePressed = 0.12f
        const val StateDisabled = 0.38f
        const val StateDragging = 0.62f
        const val StateSelected = 0.14f
    }
    object Touch {
        val MinTarget = 44.dp
    }
    object Layout {
        const val SidebarBreakpoint = 840
        const val SidebarWidthNarrow = 128
        const val SidebarWidthCompact = 136
        const val SidebarWidthMedium = 144
        const val SidebarWidthWide = 152
        const val SidebarWidthNarrowMax = 360
        const val SidebarWidthCompactMax = 600
        const val SidebarWidthMediumMax = 840
        const val SidebarPanelCorner = 28
        const val SidebarItemSpacing = 6
        const val SidebarListPadding = 12
        const val SidebarHeaderPadding = 20
        const val GridBreakpoint4 = 840
        const val GridBreakpoint3 = 600

        fun sidebarWidth(screenWidthDp: Int): Int = when {
            screenWidthDp < 360 -> 128
            screenWidthDp < 600 -> 136
            screenWidthDp < 840 -> 144
            else -> 152
        }

        fun homeColumns(contentWidthDp: Float): Int = when {
            contentWidthDp >= 840 -> 4
            contentWidthDp >= 600 -> 3
            else -> 2
        }
    }
    object Widget {
        val ScreenPadding = 16.dp
        val CardPadding = 12.dp
        val TitleRowHeight = 20.dp
        val AccentBarWidth = 3.dp
        val AccentBarHeight = 11.dp
        val MeterHeight = 2.dp
        val DeleteButtonSize = 26.dp
        val WidePrimaryFraction = 0.6.dp
        val HeightCompactMax = 150.dp
        val HeightCompact = 224.dp
        val HeightMediumMax = 190.dp
        val HeightMedium = 212.dp
        val HeightDefault = 196.dp
    }
}
