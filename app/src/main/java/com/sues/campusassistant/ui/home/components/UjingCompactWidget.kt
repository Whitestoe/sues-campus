package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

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
        title = stringResource(R.string.str_0124),
        badge = WidgetBadge(
            text = if (running != null) stringResource(R.string.str_0613) else if (loggedIn) stringResource(R.string.str_0614) else stringResource(R.string.str_0615),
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
                        caption = stringResource(R.string.str_0616, running.kind.label),
                        valueColor = HomeWidgetTokens.Success,
                    )
                } else {
                    if (latest != null) {
                        WidgetPrimaryValue(
                            value = latest.kind.label,
                            caption = latest.title.ifBlank { stringResource(R.string.str_0233) },
                        )
                    } else {
                        WidgetPrimaryValue(
                            value = if (loggedIn) stringResource(R.string.str_0234) else stringResource(R.string.str_0235),
                            caption = if (loggedIn) stringResource(R.string.str_0233) else stringResource(R.string.str_0236),
                        )
                    }
                }
            },
            secondary = {
                if (running != null) {
                    WidgetLine(
                        listOfNotNull(running.storeName, running.deviceNo)
                            .joinToString(" · ")
                            .ifBlank { stringResource(R.string.str_0617, running.kind.label) },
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
                        if (loggedIn) pluralStringResource(R.plurals.str_0618, history.size, history.size) else stringResource(R.string.str_0237),
                        maxLines = 2,
                        color = if (loggedIn) HomeWidgetTokens.Accent else HomeWidgetTokens.Notice,
                    )
                }
                WidgetLine(
                    latest?.let {
                        "${it.kind.label} · ${it.createdAtLabel()}"
                    } ?: stringResource(R.string.str_0238),
                    color = HomeWidgetTokens.TertiaryText,
                    tertiary = true,
                )
            },
        )
    }
}

private fun UjingUsageRecord.createdAtLabel(): String =
    com.sues.campusassistant.ui.home.formatMonthDayTime(createdAt)
