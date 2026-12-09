package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
    val res = LocalContext.current.resources
    val (value, unit) = countdownParts(startAt, nowMillis, res = res)
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0231),
        badge = WidgetBadge(
            text = startAt?.let { remainingTimeLabel(it, nowMillis, res = res) }
                ?: stringResource(R.string.str_0232),
            color = HomeWidgetTokens.Warning,
        ),
        onClick = onClick,
    ) {
        when {
            snapshot == null -> WidgetEmptyHint(stringResource(R.string.widget_no_snapshot))
            next == null -> WidgetEmptyHint(stringResource(R.string.widget_no_course))
            else -> WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = if (unit.isBlank()) value
                        else stringResource(R.string.widget_opens_in, value, unit),
                        wide = true,
                    )
                    WidgetLine(
                        next.entry.course,
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 2,
                        semibold = true,
                    )
                },
                secondary = {
                    WidgetLine(
                        "${snapshot.semester} · " +
                            HomeWidgetSelectors.courseWeekLabel(snapshot, nowMillis, res),
                        color = HomeWidgetTokens.TertiaryText,
                        maxLines = 2,
                        tertiary = true,
                    )
                    WidgetLine(
                        HomeWidgetSelectors.courseTimeLabel(next, nowMillis, res),
                        color = HomeWidgetTokens.Accent,
                        maxLines = 2,
                    )
                    if (next.entry.room.isNotBlank()) {
                        WidgetLine(
                            stringResource(R.string.widget_classroom, next.entry.room),
                            maxLines = 2,
                        )
                    }
                    if (next.entry.teacher.isNotBlank()) {
                        WidgetLine(
                            stringResource(R.string.widget_teacher, next.entry.teacher),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                    }
                },
            )
        }
    }
}
