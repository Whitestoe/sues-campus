package com.sues.campusassistant.ui.home.components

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
        title = "成绩",
        badge = WidgetBadge("本学期"),
        onClick = onClick,
    ) {
        WidgetCompactLayout(
            primary = {
                WidgetPrimaryValue(value = gpa, caption = "GPA")
            },
            secondary = {
                WidgetLine("${scores.size} 门课程", color = HomeWidgetTokens.PrimaryText)
                WidgetLine("$credits 学分", color = HomeWidgetTokens.Accent)
            },
        )
    }
}
