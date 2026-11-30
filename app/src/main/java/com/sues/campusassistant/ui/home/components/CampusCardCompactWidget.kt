package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.formatSigned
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
        val latest = card?.transactions?.firstOrNull()
        WidgetCompactLayout(
            primary = {
                WidgetPrimaryValue(
                    value = card?.balance?.let(HomeWidgetSelectors::money) ?: "—",
                    caption = if (needsLogin) "余额 · 元（登录后更新）" else "余额 · 元",
                )
            },
            secondary = {
                if (latest != null) {
                    WidgetLine(latest.place, color = HomeWidgetTokens.PrimaryText)
                    WidgetLine(
                        latest.amount?.let { "${formatSigned(it)} 元" } ?: "金额未识别",
                        color = if (latest.isExpense) HomeWidgetTokens.Warning
                        else HomeWidgetTokens.Success,
                    )
                } else {
                    WidgetLine("暂无最近交易", color = HomeWidgetTokens.TertiaryText)
                }
            },
        )
    }
}
