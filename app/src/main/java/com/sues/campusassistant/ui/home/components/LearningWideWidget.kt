package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.remainingTimeLabel
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 学习通 · 宽版：最近事项倒计时为主，右侧给出作业/签到数和第二项近期事项。 */
@Composable
fun LearningWideWidget(
    items: List<LearningItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val upcoming = HomeWidgetSelectors.learningCandidates(items, nowMillis)
    val next = upcoming.firstOrNull()
    val homework = HomeWidgetSelectors.learningHomeworkCount(items, nowMillis)
    val signIns = HomeWidgetSelectors.learningSignInCount(items, nowMillis)
    val exams = HomeWidgetSelectors.learningExamCount(items, nowMillis)
    val res = LocalContext.current.resources
    val pastLabel = when (next?.kind) {
        LearningItemKind.HOMEWORK -> stringResource(R.string.str_0217)
        LearningItemKind.SIGN_IN -> stringResource(R.string.str_0218)
        LearningItemKind.EXAM -> stringResource(R.string.str_0219)
        null -> stringResource(R.string.str_0220)
    }
    val (value, unit) = countdownParts(next?.eventAt, nowMillis, pastLabel, res)
    val deadlinePrefix = when (next?.kind) {
        LearningItemKind.HOMEWORK -> stringResource(R.string.str_0221)
        LearningItemKind.SIGN_IN -> stringResource(R.string.str_0222)
        LearningItemKind.EXAM -> stringResource(R.string.str_0223)
        null -> stringResource(R.string.str_0068)
    }
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0224),
        badge = WidgetBadge(stringResource(R.string.widget_learning_todo_count, homework + signIns + exams)),
        onClick = onClick,
    ) {
        if (next == null) {
            WidgetEmptyHint(stringResource(R.string.str_0226))
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = when (next.kind) {
                            LearningItemKind.HOMEWORK ->
                                if (unit.isBlank()) stringResource(R.string.str_0227) else stringResource(R.string.str_0620, value, unit)
                            LearningItemKind.SIGN_IN ->
                                if (unit.isBlank()) stringResource(R.string.str_0228) else stringResource(R.string.str_0621, value, unit)
                            LearningItemKind.EXAM ->
                                if (unit.isBlank()) stringResource(R.string.str_0229) else stringResource(R.string.str_0622, value, unit)
                        },
                        wide = true,
                    )
                    WidgetLine(
                        next.title,
                        color = HomeWidgetTokens.PrimaryText,
                        maxLines = 1,
                        semibold = true,
                    )
                },
                secondary = {
                    next.eventAt?.let { eventAt ->
                        WidgetLine(
                            "$deadlinePrefix ${formatMonthDayTime(eventAt)}",
                            color = HomeWidgetTokens.Warning,
                            maxLines = 1,
                        )
                    }
                    next.eventAt?.let {
                        WidgetLine(
                            remainingTimeLabel(it, nowMillis, pastLabel, res),
                            color = HomeWidgetTokens.Warning,
                            maxLines = 1,
                        )
                    }
                    upcoming.getOrNull(1)?.let { second ->
                        WidgetLine(
                            stringResource(R.string.str_0623, second.title),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                            maxLines = 1,
                        )
                        WidgetLine(
                            remainingTimeLabel(second.eventAt, nowMillis, stringResource(R.string.str_0230), res),
                            color = HomeWidgetTokens.TertiaryText,
                            tertiary = true,
                            maxLines = 1,
                        )
                    }
                },
            )
        }
    }
}
