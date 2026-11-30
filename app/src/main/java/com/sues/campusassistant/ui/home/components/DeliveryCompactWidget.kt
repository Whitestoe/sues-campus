package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 快递 · 紧凑：待取数量和最近一个取件点。 */
@Composable
fun DeliveryCompactWidget(
    parcels: List<ExpressParcel>,
    featureEnabled: Boolean,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val sections = remember(parcels, nowMillis) {
        HomeWidgetSelectors.expressSections(parcels, nowMillis)
    }
    val latest = sections.pending.firstOrNull()
    AtomicWidgetSurface(
        title = "校园快递",
        badge = WidgetBadge(
            text = "${sections.pending.size} 待取",
            color = if (sections.pending.isEmpty()) HomeWidgetTokens.Success
            else HomeWidgetTokens.Warning,
        ),
        onClick = onClick,
    ) {
        if (!featureEnabled) {
            WidgetFeatureDisabled()
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = "${sections.pending.size}", caption = "待取快递")
                },
                secondary = {
                    if (latest != null) {
                        WidgetLine(latest.courier, color = HomeWidgetTokens.PrimaryText)
                        WidgetLine(
                            "${latest.location} · ${latest.shelfCode}",
                            color = HomeWidgetTokens.Accent,
                        )
                    } else {
                        WidgetLine("暂无待取通知", color = HomeWidgetTokens.TertiaryText)
                    }
                },
            )
        }
    }
}
