package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.remainingTimeLabel
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 下一节课 · 宽版：倒计时与课程为主，右侧补充周次、时间、教室和教师。 */
@Composable
fun NextClassWideWidget(
    snapshot: AcademicSnapshot?,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val next = remember(snapshot, nowMillis) { HomeWidgetSelectors.nextCourse(snapshot, nowMillis) }
    val startAt = next?.let(HomeWidgetSelectors::courseStartMillis)
    val (value, unit) = countdownParts(startAt, nowMillis)
    AtomicWidgetSurface(
        title = "下一节课",
        badge = WidgetBadge(
            text = startAt?.let { remainingTimeLabel(it, nowMillis) } ?: "近期",
            color = HomeWidgetTokens.Warning,
        ),
        onClick = onClick,
    ) {
        when {
            snapshot == null -> WidgetEmptyHint("同步课表后显示下一节课")
            next == null -> WidgetEmptyHint("近期没有课程安排")
            else -> WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后开课", wide = true)
                    WidgetLine(
                        next.entry.course,
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 2,
                        semibold = true,
                    )
                },
                secondary = {
                    WidgetLine(
                        "${snapshot.semester} · ${HomeWidgetSelectors.courseWeekLabel(snapshot, nowMillis)}",
                        color = HomeWidgetTokens.TertiaryText,
                        tertiary = true,
                    )
                    WidgetLine(
                        HomeWidgetSelectors.courseTimeLabel(next, nowMillis),
                        color = HomeWidgetTokens.Accent,
                    )
                    if (next.entry.room.isNotBlank()) {
                        WidgetLine("教室 ${next.entry.room}")
                    }
                    if (next.entry.teacher.isNotBlank()) {
                        WidgetLine(
                            "教师 ${next.entry.teacher}",
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                    }
                },
            )
        }
    }
}
