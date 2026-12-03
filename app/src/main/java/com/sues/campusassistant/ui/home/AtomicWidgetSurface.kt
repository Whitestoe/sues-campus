package com.sues.campusassistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

data class WidgetBadge(
    val text: String,
    val color: Color = Color.Unspecified,
)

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
    val shape = RoundedCornerShape(HomeWidgetTokens.CardRadius)
    Box(
        modifier = modifier
            .fillMaxSize()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = HomeWidgetTokens.ShadowColor,
                spotColor = HomeWidgetTokens.ShadowColor,
            )
            .clip(shape)
            .background(HomeWidgetTokens.CardBrush)
            .border(1.dp, HomeWidgetTokens.CardOutline, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(HomeWidgetTokens.CardPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HomeWidgetTokens.HeaderHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(HomeWidgetTokens.HeaderAccentWidth)
                        .height(HomeWidgetTokens.HeaderAccentHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .background(HomeWidgetTokens.Accent),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    color = HomeWidgetTokens.TitleColor,
                    fontSize = HomeWidgetTokens.TitleSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                if (badge != null) {
                    Text(
                        badge.text,
                        color = badge.color.takeIf { it != Color.Unspecified } ?: HomeWidgetTokens.Accent,
                        fontSize = HomeWidgetTokens.BadgeSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp),
                content = content,
            )
        }
    }
}
