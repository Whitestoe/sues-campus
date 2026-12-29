package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.motion.ROTATION_INTERVAL_MS
import com.sues.campusassistant.ui.motion.rememberReduceMotion
import com.sues.campusassistant.ui.motion.rotationCardTransform
import kotlinx.coroutines.delay

/** 学习通 · 紧凑：最近作业、进行中签到、最近考试三项轮换显示。 */
@Composable
fun LearningCompactWidget(
    items: List<LearningItem>,
    nowMillis: Long,
    onClick: (() -> Unit)?,
) {
    val candidates = HomeWidgetSelectors.learningCandidates(items, nowMillis)
    var rotation by remember { mutableIntStateOf(0) }
    LaunchedEffect(candidates.size) {
        if (candidates.size <= 1) {
            rotation = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(ROTATION_INTERVAL_MS)
            rotation = (rotation + 1) % candidates.size
        }
    }
    val selected = candidates.getOrNull(rotation % candidates.size.coerceAtLeast(1))
        ?: candidates.firstOrNull()
    val homework = HomeWidgetSelectors.learningHomeworkCount(items, nowMillis)
    val signIns = HomeWidgetSelectors.learningSignInCount(items, nowMillis)
    val exams = HomeWidgetSelectors.learningExamCount(items, nowMillis)
    val pending = homework + signIns + exams
    val reduceMotion = rememberReduceMotion()
    val res = LocalContext.current.resources
    AnimatedContent(
        targetState = selected,
        transitionSpec = { rotationCardTransform(reduceMotion) },
        label = "learning-widget-rotation",
    ) { visible ->
        val pastLabel = when (visible?.kind) {
            LearningItemKind.HOMEWORK -> stringResource(R.string.str_0217)
            LearningItemKind.SIGN_IN -> stringResource(R.string.str_0218)
            LearningItemKind.EXAM -> stringResource(R.string.str_0219)
            null -> stringResource(R.string.str_0220)
        }
        val (value, unit) = countdownParts(visible?.eventAt, nowMillis, pastLabel, res)
        val deadlinePrefix = when (visible?.kind) {
            LearningItemKind.HOMEWORK -> stringResource(R.string.str_0221)
            LearningItemKind.SIGN_IN -> stringResource(R.string.str_0222)
            LearningItemKind.EXAM -> stringResource(R.string.str_0223)
            null -> stringResource(R.string.str_0068)
        }
        AtomicWidgetSurface(
            title = stringResource(R.string.str_0224),
            badge = WidgetBadge(visible?.kind?.label ?: pluralStringResource(R.plurals.str_0619, pending, pending)),
            onClick = onClick,
        ) {
            if (visible == null) {
                WidgetEmptyHint(stringResource(R.string.str_0226))
            } else {
                WidgetCompactLayout(
                    primary = {
                        WidgetPrimaryValue(
                            value = value,
                            caption = when (visible.kind) {
                                LearningItemKind.HOMEWORK ->
                                    if (unit.isBlank()) stringResource(R.string.str_0227) else stringResource(R.string.str_0620, value, unit)
                                LearningItemKind.SIGN_IN ->
                                    if (unit.isBlank()) stringResource(R.string.str_0228) else stringResource(R.string.str_0621, value, unit)
                                LearningItemKind.EXAM ->
                                    if (unit.isBlank()) stringResource(R.string.str_0229) else stringResource(R.string.str_0622, value, unit)
                            },
                            valueColor = HomeWidgetTokens.Warning,
                        )
                        Text(
                            visible.title,
                            color = HomeWidgetTokens.PrimaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondary = {
                        WidgetLine(
                            visible.course,
                            color = HomeWidgetTokens.SecondaryText,
                            maxLines = 1,
                        )
                        visible.eventAt?.let { eventAt ->
                            TimeAnchorChip(
                                "$deadlinePrefix ${formatMonthDayTime(eventAt)}",
                                color = HomeWidgetTokens.Warning,
                            )
                        }
                    },
                )
            }
        }
    }
}
