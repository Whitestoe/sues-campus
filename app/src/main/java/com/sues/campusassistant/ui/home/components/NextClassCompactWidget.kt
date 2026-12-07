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

/** 下一节课 · 紧凑：开课倒计时、课程名、上课时间。 */
@Composable
fun NextClassCompactWidget(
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
            else -> WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(value = value, caption = "${unit}后开课")
                },
                secondary = {
                    WidgetLine(
                        next.entry.course,
                        color = HomeWidgetTokens.PrimaryText,
                        semibold = true,
                        maxLines = 2,
                    )
                    TimeAnchorChip(
                        HomeWidgetSelectors.courseTimeLabel(next, nowMillis),
                    )
                    if (next.entry.room.isNotBlank()) {
                        DenseStateLine("教室 ${next.entry.room}")
                    }
                },
            )
        }
    }
}
