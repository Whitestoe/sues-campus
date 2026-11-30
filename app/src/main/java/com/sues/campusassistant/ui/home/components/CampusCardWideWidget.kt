package com.sues.campusassistant.ui.home.components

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
        title = "校园卡",
        badge = WidgetBadge(
            text = if (needsLogin) "需登录" else "本月",
            color = if (needsLogin) HomeWidgetTokens.Notice else HomeWidgetTokens.Accent,
        ),
        onClick = onClick,
    ) {
        val transactions = card?.transactions.orEmpty()
        WidgetWideLayout(
            primary = {
                WidgetPrimaryValue(
                    value = card?.balance?.let(HomeWidgetSelectors::money) ?: "—",
                    caption = if (needsLogin) "余额 · 元（登录后更新）" else "余额 · 元",
                    wide = true,
                )
                WidgetLine("本月 ${transactions.size} 笔", color = HomeWidgetTokens.Accent)
            },
            secondary = {
                if (transactions.isEmpty()) {
                    WidgetLine("暂无最近交易", color = HomeWidgetTokens.TertiaryText)
                } else {
                    transactions.take(2).forEach { transaction ->
                        WidgetLine(
                            "${transaction.time} ${transaction.place}",
                            color = HomeWidgetTokens.PrimaryText,
                        )
                        WidgetLine(
                            "${if (transaction.isExpense) "支出" else "收入"} " +
                                (transaction.amount?.let { "${formatSigned(it)} 元" } ?: "金额未识别"),
                            color = if (transaction.isExpense) HomeWidgetTokens.Warning
                            else HomeWidgetTokens.Success,
                        )
                    }
                }
            },
        )
    }
}
