package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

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
        title = stringResource(R.string.str_0194),
        badge = WidgetBadge(
            // 「0 待取」只是一条中性状态，用绿色会让空状态看起来像“已完成/成功”；
            // 只有真的有待取件时才用警告色，且警告色本身已经跟随主题重新校准。
            text = stringResource(R.string.widget_parcels_pending, sections.pending.size),
            color = if (sections.pending.isEmpty()) HomeWidgetTokens.TertiaryText
            else HomeWidgetTokens.Warning,
        ),
        onClick = onClick,
    ) {
        if (!featureEnabled) {
            WidgetFeatureDisabled()
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = "${sections.pending.size}", caption = stringResource(R.string.str_0195))
                },
                secondary = {
                    if (latest != null) {
                        WidgetLine(latest.courier, color = HomeWidgetTokens.PrimaryText)
                        WidgetLine(
                            "${latest.location} · ${latest.shelfCode}",
                            color = HomeWidgetTokens.Accent,
                        )
                    } else if (sections.history.isNotEmpty()) {
                        WidgetLine(
                            stringResource(R.string.str_0801, sections.history.size),
                            color = HomeWidgetTokens.TertiaryText,
                        )
                    } else {
                        WidgetLine(stringResource(R.string.str_0196), color = HomeWidgetTokens.TertiaryText)
                    }
                },
            )
        }
    }
}
