package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 下一节课 · 宽版：倒计时与课程为主，右侧补充时间、教室和教师。 */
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
        // 倒计时只出现一次：大数字 + 小号单位，右上角不再重复剩余时间徽标。
        badge = null,
        onClick = onClick,
    ) {
        when {
            snapshot == null -> WidgetEmptyHint(stringResource(R.string.widget_no_snapshot))
            next == null -> WidgetEmptyHint(stringResource(R.string.widget_no_course))
            else -> WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = stringResource(R.string.str_0802),
                        unit = unit,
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
