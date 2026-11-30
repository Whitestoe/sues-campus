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

/** U净 · 宽版：倒计时或本月花费为主，右侧给出分类汇总和最近记录。 */
@Composable
fun UjingWideWidget(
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
        WidgetWideLayout(
            primary = {
                if (running != null) {
                    val remaining = HomeWidgetSelectors.laundryRemainingSeconds(running, nowMillis)
                    WidgetPrimaryValue(
                        value = formatLaundryCountdown(remaining),
                        caption = "预计剩余 · ${running.kind.label}",
                        wide = true,
                        valueColor = HomeWidgetTokens.Success,
                    )
                } else {
                    WidgetPrimaryValue(
                        value = "¥${HomeWidgetSelectors.money(monthly)}",
                        caption = if (loggedIn) "本月花费" else "登录后查看",
                        wide = true,
                    )
                }
                WidgetLine(
                    if (running != null) {
                        listOfNotNull(running.storeName, running.deviceNo)
                            .joinToString(" · ")
                            .ifBlank { "${running.kind.label}订单" }
                    } else {
                        "最近 30 天 ${history.size} 条记录"
                    },
                    color = HomeWidgetTokens.Accent,
                )
            },
            secondary = {
                UjingUsageKind.entries.filter { it != UjingUsageKind.OTHER }.forEach { kind ->
                    val total = HomeWidgetSelectors.monthlyLaundryKindTotal(history, kind, nowMillis)
                    val count = HomeWidgetSelectors.monthlyLaundryCount(history, kind, nowMillis)
                    WidgetLine(
                        "${kind.label} $count 次 · ¥${HomeWidgetSelectors.money(total)}",
                        color = HomeWidgetTokens.SecondaryText,
                    )
                }
                WidgetLine(
                    latest?.let { "最近：${it.kind.label} · ${it.title}" } ?: "暂无 U净记录",
                    color = HomeWidgetTokens.TertiaryText,
                    tertiary = true,
                )
            },
        )
    }
}
