package com.sues.campusassistant.ui.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 余电 · 宽版：剩余电量为主，右侧提供更新时间、寝室完整路径和查询/充值操作。 */
@Composable
fun ElectricityWideWidget(
    reading: ElectricityReading?,
    featureEnabled: Boolean,
    accessibilityEnabled: Boolean,
    roomPath: List<String>,
    nowMillis: Long,
    onQuery: (() -> Unit)?,
    onRecharge: (() -> Unit)?,
) {
    AtomicWidgetSurface(
        title = "宿舍余电",
        badge = WidgetBadge(
            text = if (accessibilityEnabled) "可查询" else "需无障碍",
            color = if (accessibilityEnabled) HomeWidgetTokens.Success else HomeWidgetTokens.Notice,
        ),
        onClick = null,
    ) {
        if (!featureEnabled) {
            WidgetFeatureDisabled()
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = reading?.remaining ?: "—",
                        caption = "剩余电量",
                        wide = true,
                    )
                    WidgetLine(
                        text = reading?.let {
                            HomeWidgetSelectors.lastUpdatedLabel(it.fetchedAt, nowMillis)
                        } ?: "尚未查询",
                        color = HomeWidgetTokens.TertiaryText,
                        tertiary = true,
                    )
                },
                secondary = {
                    WidgetLine(
                        roomPath.filter(String::isNotBlank).joinToString(" / ")
                            .ifBlank { reading?.roomName ?: "未设置寝室路径" },
                        color = HomeWidgetTokens.SecondaryText,
                        maxLines = 2,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap / 2),
                    ) {
                        WidgetActionButton(
                            text = "查询",
                            enabled = onQuery != null,
                            onClick = { onQuery?.invoke() },
                        )
                        WidgetActionButton(
                            text = "充值",
                            enabled = onRecharge != null,
                            onClick = { onRecharge?.invoke() },
                            outlined = true,
                        )
                    }
                },
            )
        }
    }
}
