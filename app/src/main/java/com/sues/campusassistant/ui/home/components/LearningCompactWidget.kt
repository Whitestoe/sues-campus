package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 学习通 · 紧凑：最近一项作业/签到的截止倒计时，以及待办数量。 */
@Composable
fun LearningCompactWidget(
    items: List<LearningItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val upcoming = remember(items) { HomeWidgetSelectors.activeLearning(items) }
    val next = upcoming.firstOrNull()
    val pending = remember(items) {
        HomeWidgetSelectors.learningHomeworkCount(items) +
            HomeWidgetSelectors.learningSignInCount(items)
    }
    val (value, unit) = countdownParts(next?.eventAt, nowMillis)
    AtomicWidgetSurface(
        title = "学习通",
        badge = WidgetBadge("待办 $pending"),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint("暂无待交作业或签到")
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后截止")
                },
                secondary = {
                    WidgetLine(
                        "${next.course} · ${next.title}",
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 2,
                        semibold = true,
                    )
                    WidgetLine(
                        "作业 ${HomeWidgetSelectors.learningHomeworkCount(items)}" +
                            " · 签到 ${HomeWidgetSelectors.learningSignInCount(items)}",
                        color = HomeWidgetTokens.Accent,
                    )
                },
            )
        }
    }
}
