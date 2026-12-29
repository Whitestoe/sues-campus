package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 校园卡 · 紧凑：余额和最近一笔交易。 */
@Composable
fun CampusCardCompactWidget(
    card: CampusCard?,
    needsLogin: Boolean,
    onClick: (() -> Unit)?,
) {
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0185),
        badge = WidgetBadge(
            text = if (needsLogin) stringResource(R.string.str_0186) else stringResource(R.string.str_0187),
            color = if (needsLogin) HomeWidgetTokens.Notice else HomeWidgetTokens.Accent,
        ),
        onClick = onClick,
    ) {
        WidgetCompactLayout(
            primary = {
                WidgetPrimaryValue(
                    value = card?.balance?.let(HomeWidgetSelectors::money) ?: "—",
                    caption = if (needsLogin) stringResource(R.string.str_0188) else stringResource(R.string.str_0189),
                )
            },
            secondary = {
                val transactionCount = card?.transactions?.size ?: 0
                WidgetLine(
                    pluralStringResource(
                        R.plurals.widget_campus_month_transactions,
                        transactionCount,
                        transactionCount,
                    ),
                    color = HomeWidgetTokens.PrimaryText,
                    maxLines = 2,
                )
                DenseStateLine(
                    if (needsLogin) stringResource(R.string.str_0190) else stringResource(R.string.str_0191),
                    color = if (needsLogin) HomeWidgetTokens.Notice else HomeWidgetTokens.Success,
                )
            },
        )
    }
}
