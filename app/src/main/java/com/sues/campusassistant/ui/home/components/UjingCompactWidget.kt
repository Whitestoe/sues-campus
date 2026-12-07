package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LaundryOrder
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
                    if (latest != null) {
                        WidgetPrimaryValue(
                            value = latest.kind.label,
                            caption = latest.title.ifBlank { "最近一次使用" },
                        )
                    } else {
                        WidgetPrimaryValue(
                            value = if (loggedIn) "无记录" else "未登录",
                            caption = if (loggedIn) "最近一次使用" else "登录后查看 U净",
                        )
                    }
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
                    val totalSeconds = (running.workMinutes * 60).coerceAtLeast(1)
                    ProgressMeter(
                        fraction = HomeWidgetSelectors
                            .laundryRemainingSeconds(running, nowMillis)
                            .toFloat() / totalSeconds,
                        color = HomeWidgetTokens.Success,
                    )
                } else {
                    WidgetLine(
                        if (loggedIn) "最近 30 天 ${history.size} 条记录" else "登录后同步 U净记录",
                        color = if (loggedIn) HomeWidgetTokens.Accent else HomeWidgetTokens.Notice,
                    )
                }
                WidgetLine(
                    latest?.let {
                        "${it.kind.label} · ${it.createdAtLabel()}"
                    } ?: "暂无 U净记录",
                    color = HomeWidgetTokens.TertiaryText,
                    tertiary = true,
                )
            },
        )
    }
}

private fun UjingUsageRecord.createdAtLabel(): String =
    com.sues.campusassistant.ui.home.formatMonthDayTime(createdAt)
