package com.sues.campusassistant.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.countdownParts
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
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
            delay(4_000)
            rotation = (rotation + 1) % candidates.size
        }
    }
    val selected = candidates.getOrNull(rotation % candidates.size.coerceAtLeast(1))
        ?: candidates.firstOrNull()
    val homework = HomeWidgetSelectors.learningHomeworkCount(items, nowMillis)
    val signIns = HomeWidgetSelectors.learningSignInCount(items, nowMillis)
    val exams = HomeWidgetSelectors.learningExamCount(items, nowMillis)
    val pending = homework + signIns + exams
    val pastLabel = when (selected?.kind) {
        LearningItemKind.HOMEWORK -> "已截止"
        LearningItemKind.SIGN_IN -> "签到已结束"
        LearningItemKind.EXAM -> "考试已开始"
        null -> "已结束"
    }
    val (value, unit) = countdownParts(selected?.eventAt, nowMillis, pastLabel)
    val deadlinePrefix = when (selected?.kind) {
        LearningItemKind.HOMEWORK -> "截止"
        LearningItemKind.SIGN_IN -> "结束"
        LearningItemKind.EXAM -> "开始"
        null -> "时间"
    }
    AtomicWidgetSurface(
        title = "学习通",
        badge = WidgetBadge(selected?.kind?.label ?: "待办 $pending"),
        onClick = onClick,
    ) {
        if (selected == null) {
            WidgetEmptyHint("暂无即将到期事项")
        } else {
            WidgetCompactLayout(
                primary = {
                    Text(
                        selected.title,
                        color = HomeWidgetTokens.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    WidgetLine(
                        selected.course,
                        color = HomeWidgetTokens.SecondaryText,
                        tertiary = true,
                        maxLines = 1,
                    )
                },
                secondary = {
                    WidgetPrimaryValue(
                        value = value,
                        caption = when (selected.kind) {
                            LearningItemKind.HOMEWORK ->
                                if (unit.isBlank()) "作业截止" else "${unit}后截止"
                            LearningItemKind.SIGN_IN ->
                                if (unit.isBlank()) "签到剩余" else "${unit}后结束"
                            LearningItemKind.EXAM ->
                                if (unit.isBlank()) "考试开始" else "${unit}后开考"
                        },
                    )
                    selected.eventAt?.let { eventAt ->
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
