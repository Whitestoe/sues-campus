package com.sues.campusassistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.home.theme.LocalWidgetTier
import com.sues.campusassistant.ui.theme.containerSpec

data class WidgetBadge(
    val text: String,
    val color: Color = Color.Unspecified,
)

/**
 * 首页布局编辑时，卡片右上角会叠放 48dp 删除控件（视觉圆 26dp）。
 * 由首页通过 [HomeWidgetRenderer] 打开后，组件隐藏右上角徽标并在标题行右侧让出安全区，
 * 避免删除圆压住徽标或文字；拖拽与删除手势本身仍由首页负责。
 */
val LocalWidgetReserveEditControlSpace = staticCompositionLocalOf { false }

@Composable
private fun HeaderAccentBar() {
    Box(
        modifier = Modifier
            .width(HomeWidgetTokens.HeaderAccentWidth)
            .height(HomeWidgetTokens.HeaderAccentHeight)
            .clip(RoundedCornerShape(2.dp))
            .background(HomeWidgetTokens.Accent),
    )
}

/**
 * 原子组件通用外壳：只负责卡片尺寸、圆角、渐变背景、整卡点击、标题与状态徽标。
 * 不判断业务类型、不计算倒计时、不发起刷新；布局模式的拖拽与删除由首页处理。
 */
@Composable
fun AtomicWidgetSurface(
    title: String,
    badge: WidgetBadge?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tier = LocalWidgetTier.current
    val spec = containerSpec(tier)
    val reserveEditControlSpace = LocalWidgetReserveEditControlSpace.current
    // 编辑态只保留标题与正文：徽标位置与删除控件冲突，且不属于编辑所需信息。
    val visibleBadge = badge.takeUnless { reserveEditControlSpace }
    // 标题行高度跟随真实系统字号（不再封顶到 2 倍），用最小高度而不是固定高度，字体继续放大也不会截断。
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val headerMinHeight = HomeWidgetTokens.HeaderHeight * fontScale
    // 字号较大时标题与徽标纵向排列，避免徽标把标题挤成省略号。
    val stackBadgeBelowTitle = fontScale > 1.3f
    val openCardLabel = stringResource(R.string.widget_open_card)
    val headerSafeAreaModifier = if (reserveEditControlSpace) {
        Modifier.padding(end = HomeWidgetTokens.EditControlSafeInset)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (spec.elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = spec.elevation,
                        shape = spec.shape,
                        ambientColor = spec.ambientColor,
                        spotColor = spec.spotColor,
                    )
                } else {
                    Modifier
                },
            )
            .clip(spec.shape)
            .background(spec.brush)
            .then(
                if (spec.outlineWidth > 0.dp) {
                    Modifier.border(
                        width = spec.outlineWidth,
                        color = spec.outlineColor,
                        shape = spec.shape,
                    )
                } else {
                    Modifier
                },
            )
            .then(if (onClick != null) Modifier.clickable(onClickLabel = openCardLabel, onClick = onClick) else Modifier),
    ) {
        if (spec.topHighlight > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = spec.topHighlight),
                                Color.Transparent,
                            )
                        )
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HomeWidgetTokens.CardPadding),
        ) {
            if (stackBadgeBelowTitle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = headerMinHeight)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(headerSafeAreaModifier),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderAccentBar()
                        Spacer(Modifier.width(6.dp))
                        Text(
                            title,
                            modifier = Modifier.weight(1f),
                            color = HomeWidgetTokens.TitleColor,
                            fontSize = HomeWidgetTokens.TitleSize,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (visibleBadge != null) {
                        Text(
                            visibleBadge.text,
                            modifier = Modifier.padding(start = HomeWidgetTokens.HeaderAccentWidth + 6.dp),
                            color = visibleBadge.color.takeIf { it != Color.Unspecified } ?: HomeWidgetTokens.Accent,
                            fontSize = HomeWidgetTokens.BadgeSize,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = headerMinHeight)
                        .then(headerSafeAreaModifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderAccentBar()
                    Spacer(Modifier.width(6.dp))
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        color = HomeWidgetTokens.TitleColor,
                        fontSize = HomeWidgetTokens.TitleSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (visibleBadge != null) {
                        Text(
                            visibleBadge.text,
                            color = visibleBadge.color.takeIf { it != Color.Unspecified } ?: HomeWidgetTokens.Accent,
                            fontSize = HomeWidgetTokens.BadgeSize,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                content = content,
            )
        }
    }
}
