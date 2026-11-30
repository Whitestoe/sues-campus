package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.remainingTimeLabel
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 学习通 · 宽版：最近事项倒计时为主，右侧给出作业/签到数和第二项近期事项。 */
@Composable
fun LearningWideWidget(
    items: List<LearningItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val upcoming = remember(items) { HomeWidgetSelectors.activeLearning(items) }
    val next = upcoming.firstOrNull()
    val homework = remember(items) { HomeWidgetSelectors.learningHomeworkCount(items) }
    val signIns = remember(items) { HomeWidgetSelectors.learningSignInCount(items) }
    val (value, unit) = countdownParts(next?.eventAt, nowMillis)
    AtomicWidgetSurface(
        title = "学习通",
        badge = WidgetBadge("待办 ${homework + signIns}"),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint("暂无待交作业或签到")
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后截止", wide = true)
                    WidgetLine(
                        "${next.course} · ${next.title}",
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 2,
                        semibold = true,
                    )
                },
                secondary = {
                    WidgetLine("作业 $homework 项 · 签到 $signIns 项", color = HomeWidgetTokens.Accent)
                    next.eventAt?.let {
                        WidgetLine(
                            remainingTimeLabel(it, nowMillis),
                            color = HomeWidgetTokens.Warning,
                        )
                    }
                    upcoming.getOrNull(1)?.let { second ->
                        WidgetLine(
                            "随后：${second.course} · ${second.title}",
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                        WidgetLine(
                            remainingTimeLabel(second.eventAt, nowMillis),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                    }
                },
            )
        }
    }
}
