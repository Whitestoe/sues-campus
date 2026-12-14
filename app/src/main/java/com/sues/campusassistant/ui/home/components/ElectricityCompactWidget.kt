package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 余电 · 紧凑：只展示剩余电量、寝室和更新时间。 */
@Composable
fun ElectricityCompactWidget(
    reading: ElectricityReading?,
    featureEnabled: Boolean,
    accessibilityEnabled: Boolean,
    onQuery: (() -> Unit)?,
) {
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0197),
        badge = WidgetBadge(
            text = when {
                !featureEnabled -> stringResource(R.string.str_0198)
                accessibilityEnabled -> stringResource(R.string.str_0199)
                else -> stringResource(R.string.str_0200)
            },
            color = if (featureEnabled && accessibilityEnabled) {
                HomeWidgetTokens.Success
            } else {
                HomeWidgetTokens.Notice
            },
        ),
        // 关闭开关时整卡不可点（避免误触发自动化）；开启但缺无障碍时仍可点，
        // 由首页的 onQueryElectricity 弹出无障碍授权，而不是静默失败。
        onClick = if (featureEnabled) onQuery else null,
    ) {
        if (!featureEnabled) {
            WidgetFeatureDisabled()
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = reading?.remaining ?: "—", caption = stringResource(R.string.str_0201))
                },
                secondary = {
                    WidgetLine(
                        reading?.roomName ?: stringResource(R.string.str_0202),
                        color = HomeWidgetTokens.PrimaryText,
                    )
                    DenseStateLine(
                        text = reading?.let {
                            stringResource(R.string.widget_updated_at, formatMonthDayTime(it.fetchedAt))
                        }
                            ?: when {
                                onQuery == null -> stringResource(R.string.widget_query_unavailable)
                                accessibilityEnabled -> stringResource(R.string.str_0203)
                                else -> stringResource(R.string.str_0204)
                            },
                        color = if (reading == null) HomeWidgetTokens.Notice
                        else HomeWidgetTokens.Success,
                    )
                },
            )
        }
    }
}
