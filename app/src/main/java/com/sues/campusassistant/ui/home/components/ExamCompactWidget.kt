package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
    val (value, unit) = countdownParts(startAt, nowMillis, res = LocalContext.current.resources)
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0209),
        badge = WidgetBadge(
            pluralStringResource(R.plurals.widget_exams_upcoming, upcoming.size, upcoming.size),
            color = HomeWidgetTokens.Warning,
        ),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint(stringResource(R.string.str_0210))
        } else {
            WidgetCompactLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = if (unit.isBlank()) value
                        else stringResource(R.string.widget_starts_in, unit),
                    )
                },
                secondary = {
                    WidgetLine(
                        next.entry.course.ifBlank { stringResource(R.string.str_0211) },
                        color = HomeWidgetTokens.PrimaryText,
                        semibold = true,
                        maxLines = 2,
                    )
                    TimeAnchorChip(
                        startAt?.let(::formatMonthDayTime).orEmpty(),
                    )
                    if (next.entry.location.isNotBlank()) {
                        DenseStateLine(
                            stringResource(R.string.widget_location, next.entry.location),
                        )
                    }
                },
            )
        }
    }
}
