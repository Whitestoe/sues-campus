package com.sues.campusassistant.ui.home.components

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
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = reading?.remaining ?: "—", caption = "剩余电量")
                },
                secondary = {
                    WidgetLine(
                        reading?.roomName ?: "尚未查询余电",
                        color = HomeWidgetTokens.PrimaryText,
                    )
                    DenseStateLine(
                        reading?.let { "${formatMonthDayTime(it.fetchedAt)} 更新" }
                            ?: if (onQuery != null) "从主页面宽卡发起查询" else "查询入口不可用",
                        color = if (reading == null) HomeWidgetTokens.Notice
                        else HomeWidgetTokens.Success,
                    )
                },
            )
        }
    }
}
