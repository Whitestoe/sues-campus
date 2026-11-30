package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 快递 · 宽版：待取数量为主，右侧列出最近两件快递的货架号和地点。 */
@Composable
fun DeliveryWideWidget(
    parcels: List<ExpressParcel>,
    featureEnabled: Boolean,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val sections = remember(parcels, nowMillis) {
        HomeWidgetSelectors.expressSections(parcels, nowMillis)
    }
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
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = "${sections.pending.size}",
                        caption = "待取快递",
                        wide = true,
                    )
                    WidgetLine(
                        "已完成 ${sections.completed.size}",
                        color = HomeWidgetTokens.TertiaryText,
                        tertiary = true,
                    )
                },
                secondary = {
                    if (sections.pending.isEmpty()) {
                        WidgetLine("暂无待取通知", color = HomeWidgetTokens.TertiaryText)
                    } else {
                        sections.pending.take(2).forEach { parcel ->
                            WidgetLine(
                                "${parcel.courier} · ${parcel.shelfCode}",
                                color = HomeWidgetTokens.PrimaryText,
                            )
                            WidgetLine(
                                parcel.location,
                                color = HomeWidgetTokens.Accent,
                                tertiary = true,
                            )
                        }
                    }
                },
            )
        }
    }
}
