package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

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
        title = stringResource(R.string.str_0124),
        badge = WidgetBadge(
            text = if (running != null) stringResource(R.string.str_0613) else if (loggedIn) stringResource(R.string.str_0614) else stringResource(R.string.str_0615),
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
                        caption = stringResource(R.string.str_0616, running.kind.label),
                        wide = true,
                        valueColor = HomeWidgetTokens.Success,
                    )
                } else {
                    WidgetPrimaryValue(
                        value = "¥${HomeWidgetSelectors.money(monthly)}",
                        caption = if (loggedIn) stringResource(R.string.str_0239) else stringResource(R.string.str_0240),
                        wide = true,
                    )
                }
                WidgetLine(
                    if (running != null) {
                        listOfNotNull(running.storeName, running.deviceNo)
                            .joinToString(" · ")
                            .ifBlank { stringResource(R.string.str_0617, running.kind.label) }
                    } else {
                        pluralStringResource(R.plurals.str_0618, history.size, history.size)
                    },
                    color = HomeWidgetTokens.Accent,
                    maxLines = 2,
                )
            },
            secondary = {
                UjingUsageKind.entries.filter { it != UjingUsageKind.OTHER }.forEach { kind ->
                    val total = HomeWidgetSelectors.monthlyLaundryKindTotal(history, kind, nowMillis)
                    val count = HomeWidgetSelectors.monthlyLaundryCount(history, kind, nowMillis)
                    WidgetLine(
                        pluralStringResource(R.plurals.str_0624, count, kind.label, count, HomeWidgetSelectors.money(total)),
                        color = HomeWidgetTokens.SecondaryText,
                    )
                }
                WidgetLine(
                    latest?.let { stringResource(R.string.str_0625, it.kind.label, it.title) } ?: stringResource(R.string.str_0238),
                    color = HomeWidgetTokens.TertiaryText,
                    tertiary = true,
                )
            },
        )
    }
}
