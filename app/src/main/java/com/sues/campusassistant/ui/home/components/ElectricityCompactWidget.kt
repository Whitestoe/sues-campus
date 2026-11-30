package com.sues.campusassistant.ui.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 余电 · 紧凑：剩余电量、寝室和查询入口。 */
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
                        reading?.roomName ?: "尚未查询",
                        color = HomeWidgetTokens.SecondaryText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap / 2)) {
                        WidgetActionButton(
                            text = "查询",
                            enabled = onQuery != null,
                            onClick = { onQuery?.invoke() },
                        )
                    }
                },
            )
        }
    }
}
