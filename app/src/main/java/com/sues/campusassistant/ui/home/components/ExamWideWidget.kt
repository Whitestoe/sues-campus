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

/** 考试 · 宽版：最近考试详情为主，右侧补充地点、类型和第二场考试。 */
@Composable
fun ExamWideWidget(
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
            WidgetEmptyHint("暂无待考考试，同步教务考试后显示最近安排")
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后开考", wide = true)
                    WidgetLine(
                        next.entry.course.ifBlank { "考试" },
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 2,
                        semibold = true,
                    )
                },
                secondary = {
                    WidgetLine(
                        startAt?.let(::formatMonthDayTime).orEmpty(),
                        color = HomeWidgetTokens.Accent,
                    )
                    val place = listOf(next.entry.location, next.entry.type)
                        .filter(String::isNotBlank)
                        .joinToString(" · ")
                    if (place.isNotBlank()) {
                        WidgetLine(place)
                    }
                    upcoming.getOrNull(1)?.let { second ->
                        WidgetLine(
                            "下一场：${second.entry.course}",
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                        WidgetLine(
                            formatMonthDayTime(HomeWidgetSelectors.examStartMillis(second)),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                    }
                },
            )
        }
    }
}
