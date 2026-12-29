package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.formatSigned
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 校园卡 · 宽版：余额与本月笔数为主，右侧列出最近两笔交易及收支方向。 */
@Composable
fun CampusCardWideWidget(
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
        val transactions = card?.transactions.orEmpty()
        WidgetWideLayout(
            primary = {
                WidgetPrimaryValue(
                    value = card?.balance?.let(HomeWidgetSelectors::money) ?: "—",
                    caption = if (needsLogin) stringResource(R.string.str_0188) else stringResource(R.string.str_0189),
                    wide = true,
                )
                WidgetLine(
                    pluralStringResource(
                        R.plurals.widget_campus_month_count,
                        transactions.size,
                        transactions.size,
                    ),
                    color = HomeWidgetTokens.Accent,
                )
            },
            secondary = {
                if (transactions.isEmpty()) {
                    WidgetLine(stringResource(R.string.str_0192), color = HomeWidgetTokens.TertiaryText)
                } else {
                    transactions.take(2).forEach { transaction ->
                        WidgetLine(
                            "${transaction.time} ${transaction.place}",
                            color = HomeWidgetTokens.PrimaryText,
                        )
                        WidgetLine(
                            (if (transaction.isExpense) stringResource(R.string.widget_expense)
                            else stringResource(R.string.widget_income)) + " " +
                                (transaction.amount?.let {
                                    stringResource(R.string.widget_amount_cny, formatSigned(it))
                                } ?: stringResource(R.string.str_0193)),
                            color = if (transaction.isExpense) HomeWidgetTokens.Warning
                            else HomeWidgetTokens.Success,
                        )
                    }
                }
            },
        )
    }
}
