package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.formatLaundryCountdown
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** U净 · 紧凑：运行中显示倒计时，否则显示本月花费，并保留最近一条记录。 */
@Composable
fun UjingCompactWidget(
    order: LaundryOrder?,
    history: List<UjingUsageRecord>,
    loggedIn: Boolean,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val running = order?.takeIf { it.running }
    val monthRecords = remember(history, nowMillis) {
        HomeWidgetSelectors.monthlyLaundryRecords(history, nowMillis)
    }
    val monthly = remember(monthRecords) { HomeWidgetSelectors.monthlyLaundrySpend(monthRecords) }
    val latest = remember(history) { HomeWidgetSelectors.latestLaundryRecord(history) }
    AtomicWidgetSurface(
        title = "U净",
        badge = WidgetBadge(
            text = if (running != null) "运行中" else if (loggedIn) "本月" else "未登录",
            color = if (running != null) HomeWidgetTokens.Success else HomeWidgetTokens.Accent,
        ),
        onClick = onClick,
    ) {
        WidgetCompactLayout(
            primary = {
                if (running != null) {
                    val remaining = HomeWidgetSelectors.laundryRemainingSeconds(running, nowMillis)
                    WidgetPrimaryValue(
                        value = formatLaundryCountdown(remaining),
                        caption = "预计剩余 · ${running.kind.label}",
                        valueColor = HomeWidgetTokens.Success,
                    )
                } else {
                    WidgetPrimaryValue(
                        value = "¥${HomeWidgetSelectors.money(monthly)}",
                        caption = if (loggedIn) "本月花费" else "登录后查看",
                    )
                }
            },
            secondary = {
                if (running != null) {
                    WidgetLine(
                        listOfNotNull(running.storeName, running.deviceNo)
                            .joinToString(" · ")
                            .ifBlank { "${running.kind.label}订单" },
                        color = HomeWidgetTokens.Accent,
                    )
                } else {
                    WidgetLine(
                        "洗衣 ${HomeWidgetSelectors.monthlyLaundryCount(history, UjingUsageKind.WASH, nowMillis)}" +
                            " · 烘干 ${HomeWidgetSelectors.monthlyLaundryCount(history, UjingUsageKind.DRY, nowMillis)}" +
                            " · 饮水 ${HomeWidgetSelectors.monthlyLaundryCount(history, UjingUsageKind.WATER, nowMillis)}",
                        color = HomeWidgetTokens.Accent,
                    )
                }
                WidgetLine(
                    latest?.let { "${it.kind.label} · ${it.title}" } ?: "暂无 U净记录",
                    color = HomeWidgetTokens.TertiaryText,
                    tertiary = true,
                )
            },
        )
    }
}
