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
            WidgetEmptyHint(stringResource(R.string.str_0212))
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = if (unit.isBlank()) value
                        else stringResource(R.string.widget_starts_in, unit),
                        wide = true,
                    )
                    WidgetLine(
                        next.entry.course.ifBlank { stringResource(R.string.str_0211) },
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
                            stringResource(R.string.widget_next_exam, second.entry.course),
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
