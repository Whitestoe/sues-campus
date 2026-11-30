package com.sues.campusassistant.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sues.campusassistant.ui.home.model.HomeWidgetCategory
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRegistry
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderState
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan
import com.sues.campusassistant.ui.home.model.isAvailable
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.theme.DialogDismissButton

/**
 * 添加组件面板：同一业务的紧凑版与宽版合并成一张卡片，左右滑动切换预览，
 * 点击添加当前显示的版本。首页本身不合并，添加后各版本独立占位、独立排序。
 *
 * 缩略图使用示意性演示数据（见 [HomeWidgetPreviewSamples]），不读取用户真实缓存，
 * 因此未登录时也能完整预览；预览上方明确标注小组件或大组件。
 */
@Composable
fun HomeWidgetPicker(
    state: HomeWidgetRenderState,
    added: Set<HomeWidgetId>,
    onAdd: (HomeWidgetId) -> Unit,
    onDismiss: () -> Unit,
) {
    val previewState = HomeWidgetPreviewSamples.state(rememberHomeNowMillis())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("添加首页模块")
                Text(
                    "同一模块的大小两种样式合在一张卡片，左右滑动切换，点击添加当前样式。",
                    color = HomeWidgetTokens.TertiaryText,
                    fontSize = HomeWidgetTokens.TertiarySize,
                    fontWeight = FontWeight.Normal,
                )
            }
        },
        text = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cardHeight = HomeWidgetTokens.heightForContentWidth(
                    maxWidth,
                    LocalDensity.current.fontScale,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.heightIn(max = 560.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                    verticalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                ) {
                    HomeWidgetCategory.entries.forEach { category ->
                        item(key = "category-${category.name}", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                category.label,
                                color = HomeWidgetTokens.Accent,
                                fontSize = HomeWidgetTokens.TitleSize,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(
                            items = HomeWidgetRegistry.variantsByBusiness(category),
                            key = { group -> "group-${group.first().id.business.name}" },
                            span = { group ->
                                GridItemSpan(
                                    if (group.any { it.span == HomeWidgetSpan.WIDE }) maxLineSpan else 1
                                )
                            },
                        ) { variants ->
                            val ids = variants.map { it.id }
                            val available = ids.any {
                                it.isAvailable(
                                    electricityEnabled = state.electricityFeatureEnabled,
                                    deliveryEnabled = state.expressFeatureEnabled,
                                )
                            }
                            val pagerState = rememberPagerState(pageCount = { ids.size })
                            Column(Modifier.fillMaxWidth()) {
                                val selectedId = ids[pagerState.currentPage.coerceIn(ids.indices)]
                                Text(
                                    if (selectedId.span == HomeWidgetSpan.COMPACT) {
                                        "小组件 · 1×1"
                                    } else {
                                        "大组件 · 2×1"
                                    },
                                    color = if (available) HomeWidgetTokens.Accent
                                    else HomeWidgetTokens.TertiaryText,
                                    fontSize = HomeWidgetTokens.BadgeSize,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 5.dp),
                                )
                                Box(Modifier.fillMaxWidth()) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(cardHeight)
                                            .alpha(if (available) 1f else 0.4f),
                                        key = { index -> ids[index].name },
                                        userScrollEnabled = available && ids.size > 1,
                                    ) { page ->
                                        val id = ids[page]
                                        val isAdded = id in added
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .alpha(if (isAdded) 0.55f else 1f)
                                                .clickable(enabled = available && !isAdded) { onAdd(id) },
                                        ) {
                                            HomeWidgetRenderer(
                                                widgetId = id,
                                                state = previewState,
                                                mode = HomeWidgetRenderMode.PREVIEW,
                                            )
                                            if (isAdded) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(22.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(HomeWidgetTokens.PillScrim),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        "✓",
                                                        color = HomeWidgetTokens.Success,
                                                        fontSize = HomeWidgetTokens.BadgeSize,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (ids.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ids.forEachIndexed { index, _ ->
                                                val selected = pagerState.currentPage == index
                                                val color by animateColorAsState(
                                                    targetValue = if (selected) HomeWidgetTokens.Accent
                                                    else HomeWidgetTokens.TertiaryText.copy(alpha = 0.5f),
                                                    label = "picker-dot-color",
                                                )
                                                val diameter by animateDpAsState(
                                                    targetValue = if (selected) 6.dp else 4.dp,
                                                    label = "picker-dot-size",
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(diameter)
                                                        .clip(CircleShape)
                                                        .background(color),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            DialogDismissButton("完成", onClick = onDismiss)
        },
    )
}
