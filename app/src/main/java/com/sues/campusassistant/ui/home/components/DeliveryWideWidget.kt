package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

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
        title = stringResource(R.string.str_0194),
        badge = WidgetBadge(
            // 空状态用中性色；有待取件才用警告色（警告色已按主题校准，不再是固定橙）。
            text = stringResource(R.string.widget_parcels_pending, sections.pending.size),
            color = if (sections.pending.isEmpty()) HomeWidgetTokens.TertiaryText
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
                        caption = stringResource(R.string.str_0195),
                        wide = true,
                    )
                    WidgetLine(
                        pluralStringResource(
                            R.plurals.widget_parcels_completed,
                            sections.completed.size,
                            sections.completed.size,
                        ),
                        color = HomeWidgetTokens.TertiaryText,
                        tertiary = true,
                    )
                },
                secondary = {
                    if (sections.pending.isEmpty()) {
                        WidgetLine(
                            if (sections.history.isNotEmpty()) {
                                stringResource(R.string.str_0801, sections.history.size)
                            } else {
                                stringResource(R.string.str_0196)
                            },
                            color = HomeWidgetTokens.TertiaryText,
                        )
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
