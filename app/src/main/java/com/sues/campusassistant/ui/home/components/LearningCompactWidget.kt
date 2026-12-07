package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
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
    AnimatedContent(
        targetState = selected,
        transitionSpec = { rotationCardTransform() },
        label = "learning-widget-rotation",
    ) { visible ->
        val pastLabel = when (visible?.kind) {
            LearningItemKind.HOMEWORK -> "已截止"
            LearningItemKind.SIGN_IN -> "签到已结束"
            LearningItemKind.EXAM -> "考试已开始"
            null -> "已结束"
        }
        val (value, unit) = countdownParts(visible?.eventAt, nowMillis, pastLabel)
        val deadlinePrefix = when (visible?.kind) {
            LearningItemKind.HOMEWORK -> "截止"
            LearningItemKind.SIGN_IN -> "结束"
            LearningItemKind.EXAM -> "开始"
            null -> "时间"
        }
        AtomicWidgetSurface(
            title = "学习通",
            badge = WidgetBadge(visible?.kind?.label ?: "待办 $pending"),
            onClick = onClick,
        ) {
            if (visible == null) {
                WidgetEmptyHint("暂无即将到期事项")
            } else {
                WidgetCompactLayout(
                    primary = {
                        Text(
                            visible.title,
                            color = HomeWidgetTokens.PrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                        )
                        WidgetLine(
                            visible.course,
                            color = HomeWidgetTokens.SecondaryText,
                            tertiary = true,
                            maxLines = 1,
                        )
                    },
                    secondary = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                value,
                                color = HomeWidgetTokens.PrimaryText,
                                fontSize = 22.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            if (unit.isNotBlank()) {
                                Text(
                                    unit,
                                    color = HomeWidgetTokens.SecondaryText,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        WidgetLine(
                            when (visible.kind) {
                                LearningItemKind.HOMEWORK ->
                                    if (unit.isBlank()) "作业截止" else "后截止"
                                LearningItemKind.SIGN_IN ->
                                    if (unit.isBlank()) "签到剩余" else "后结束"
                                LearningItemKind.EXAM ->
                                    if (unit.isBlank()) "考试开始" else "后开考"
                            },
                            color = HomeWidgetTokens.Accent,
                            tertiary = true,
                            maxLines = 1,
                        )
                        visible.eventAt?.let { eventAt ->
                            WidgetLine(
                                "$deadlinePrefix ${formatMonthDayTime(eventAt)}",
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
}
