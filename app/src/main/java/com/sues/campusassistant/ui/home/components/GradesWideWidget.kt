package com.sues.campusassistant.ui.home.components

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

/** 成绩 · 宽版：GPA 与学分为主，右侧补充最高分和最低分课程。 */
@Composable
fun GradesWideWidget(
    scores: List<ScoreRecord>,
    onClick: (() -> Unit)?,
) {
    val gpa = remember(scores) { formatGpa(AcademicMetrics.gpa(scores)) }
    val credits = remember(scores) { formatCredit(AcademicMetrics.credits(scores)) }
    val best = remember(scores) { scores.maxByOrNull { it.gradePoint } }
    val lowest = remember(scores) { scores.minByOrNull { it.gradePoint } }
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0213),
        badge = WidgetBadge(stringResource(R.string.str_0214)),
        onClick = onClick,
    ) {
        WidgetWideLayout(
            primary = {
                WidgetPrimaryValue(value = gpa, caption = "GPA", wide = true)
                WidgetLine(
                    stringResource(R.string.widget_courses_credits, scores.size, credits),
                    color = HomeWidgetTokens.Accent,
                )
            },
            secondary = {
                if (scores.isEmpty()) {
                    WidgetLine(stringResource(R.string.str_0216), color = HomeWidgetTokens.TertiaryText)
                } else {
                    best?.let {
                        WidgetLine(
                            stringResource(R.string.widget_highest, it.grade),
                            color = HomeWidgetTokens.Success,
                        )
                        WidgetLine(it.course, color = HomeWidgetTokens.PrimaryText)
                    }
                    lowest?.let {
                        WidgetLine(
                            stringResource(R.string.widget_lowest, it.grade),
                            color = HomeWidgetTokens.Warning,
                        )
                        WidgetLine(
                            it.course,
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                        )
                    }
                }
            },
        )
    }
}
