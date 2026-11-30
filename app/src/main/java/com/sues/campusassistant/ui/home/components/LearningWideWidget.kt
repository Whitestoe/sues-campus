package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.remainingTimeLabel
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 学习通 · 宽版：最近事项倒计时为主，右侧给出作业/签到数和第二项近期事项。 */
@Composable
fun LearningWideWidget(
    items: List<LearningItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val upcoming = HomeWidgetSelectors.learningCandidates(items, nowMillis)
    val next = upcoming.firstOrNull()
    val homework = HomeWidgetSelectors.learningHomeworkCount(items, nowMillis)
    val signIns = HomeWidgetSelectors.learningSignInCount(items, nowMillis)
    val exams = HomeWidgetSelectors.learningExamCount(items, nowMillis)
    val pastLabel = when (next?.kind) {
        LearningItemKind.HOMEWORK -> "已截止"
        LearningItemKind.SIGN_IN -> "签到已结束"
        LearningItemKind.EXAM -> "考试已开始"
        null -> "已结束"
    }
    val (value, unit) = countdownParts(next?.eventAt, nowMillis, pastLabel)
    val deadlinePrefix = when (next?.kind) {
        LearningItemKind.HOMEWORK -> "截止"
        LearningItemKind.SIGN_IN -> "结束"
        LearningItemKind.EXAM -> "开始"
        null -> "时间"
    }
    AtomicWidgetSurface(
        title = "学习通",
        badge = WidgetBadge("待办 ${homework + signIns + exams}"),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint("暂无即将到期事项")
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = when (next.kind) {
                            LearningItemKind.HOMEWORK ->
                                if (unit.isBlank()) "作业截止" else "${unit}后截止"
                            LearningItemKind.SIGN_IN ->
                                if (unit.isBlank()) "签到剩余" else "${unit}后结束"
                            LearningItemKind.EXAM ->
                                if (unit.isBlank()) "考试开始" else "${unit}后开考"
                        },
                        wide = true,
                    )
                    WidgetLine(
                        next.title,
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 1,
                        semibold = true,
                    )
                },
                secondary = {
                    next.eventAt?.let { eventAt ->
                        WidgetLine(
                            "$deadlinePrefix ${formatMonthDayTime(eventAt)}",
                            color = HomeWidgetTokens.Warning,
                            maxLines = 1,
                        )
                    }
                    next.eventAt?.let {
                        WidgetLine(
                            remainingTimeLabel(it, nowMillis, pastLabel),
                            color = HomeWidgetTokens.Warning,
                            maxLines = 1,
                        )
                    }
                    upcoming.getOrNull(1)?.let { second ->
                        WidgetLine(
                            "随后：${second.title}",
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                            maxLines = 1,
                        )
                        WidgetLine(
                            remainingTimeLabel(second.eventAt, nowMillis, "已到期"),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                            maxLines = 1,
                        )
                    }
                },
            )
        }
    }
}
