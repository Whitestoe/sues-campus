package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 考试 · 紧凑：最近一场考试的开考倒计时、课程和日期时间。 */
@Composable
fun ExamCompactWidget(
    exams: List<ExamItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val upcoming = remember(exams, nowMillis) {
        HomeWidgetSelectors.upcomingExams(exams, nowMillis)
    }
    val next = upcoming.firstOrNull()
    val startAt = next?.let(HomeWidgetSelectors::examStartMillis)
    val (value, unit) = countdownParts(startAt, nowMillis)
    AtomicWidgetSurface(
        title = "考试安排",
        badge = WidgetBadge("${upcoming.size} 场待考", color = HomeWidgetTokens.Warning),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint("暂无待考考试\n同步教务后显示最近安排")
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后开考")
                },
                secondary = {
                    WidgetLine(
                        next.entry.course.ifBlank { "考试" },
                        color = HomeWidgetTokens.PrimaryText,
                        semibold = true,
                        maxLines = 2,
                    )
                    TimeAnchorChip(
                        startAt?.let(::formatMonthDayTime).orEmpty(),
                    )
                    if (next.entry.location.isNotBlank()) {
                        DenseStateLine("地点 ${next.entry.location}")
                    }
                },
            )
        }
    }
}
