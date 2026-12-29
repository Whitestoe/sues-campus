package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.data.AcademicMetrics
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.formatCredit
import com.sues.campusassistant.ui.home.formatGpa
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 成绩 · 紧凑：本学期 GPA 与课程/学分规模。 */
@Composable
fun GradesCompactWidget(
    scores: List<ScoreRecord>,
    onClick: (() -> Unit)?,
) {
    val gpa = remember(scores) { formatGpa(AcademicMetrics.gpa(scores)) }
    val credits = remember(scores) { formatCredit(AcademicMetrics.credits(scores)) }
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0213),
        badge = WidgetBadge(stringResource(R.string.str_0214)),
        onClick = onClick,
    ) {
        WidgetCompactLayout(
            primary = {
                WidgetPrimaryValue(value = gpa, caption = "GPA")
            },
            secondary = {
                WidgetLine(
                    pluralStringResource(R.plurals.widget_courses_count, scores.size, scores.size),
                    color = HomeWidgetTokens.PrimaryText,
                )
                WidgetLine(
                    stringResource(R.string.widget_credits, credits),
                    color = HomeWidgetTokens.Accent,
                )
            },
        )
    }
}
