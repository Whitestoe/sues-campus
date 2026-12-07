package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 校园卡 · 紧凑：余额和最近一笔交易。 */
@Composable
fun CampusCardCompactWidget(
    card: CampusCard?,
    needsLogin: Boolean,
    onClick: (() -> Unit)?,
) {
    AtomicWidgetSurface(
        title = "校园卡",
        badge = WidgetBadge(
            text = if (needsLogin) "需登录" else "本月",
            color = if (needsLogin) HomeWidgetTokens.Notice else HomeWidgetTokens.Accent,
        ),
        onClick = onClick,
    ) {
        WidgetCompactLayout(
            primary = {
                WidgetPrimaryValue(
                    value = card?.balance?.let(HomeWidgetSelectors::money) ?: "—",
                    caption = if (needsLogin) "余额 · 元（登录后更新）" else "余额 · 元",
                )
            },
            secondary = {
                WidgetLine(
                    "本月 ${card?.transactions?.size ?: 0} 笔交易",
                    color = HomeWidgetTokens.PrimaryText,
                )
                DenseStateLine(
                    if (needsLogin) "登录后同步余额和交易" else "校园卡数据已同步",
                    color = if (needsLogin) HomeWidgetTokens.Notice else HomeWidgetTokens.Success,
                )
            },
        )
    }
}
