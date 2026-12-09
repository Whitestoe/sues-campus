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

/** 下一节课 · 紧凑：开课倒计时、课程名、上课时间。 */
@Composable
fun NextClassCompactWidget(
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
            else -> WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = if (unit.isBlank()) value
                        else stringResource(R.string.widget_opens_in, value, unit),
                    )
                },
                secondary = {
                    WidgetLine(
                        next.entry.course,
                        color = HomeWidgetTokens.PrimaryText,
                        semibold = true,
                        maxLines = 2,
                    )
                    TimeAnchorChip(
                        HomeWidgetSelectors.courseTimeLabel(next, nowMillis, res),
                    )
                    if (next.entry.room.isNotBlank()) {
                        DenseStateLine(stringResource(R.string.widget_classroom, next.entry.room))
                    }
                },
            )
        }
    }
}
