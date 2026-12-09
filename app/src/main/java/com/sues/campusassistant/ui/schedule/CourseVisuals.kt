package com.sues.campusassistant.ui.schedule

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.theme.SuesColors
import java.math.BigDecimal

/**
 * 课程配色：课表格子、重叠列表、详情对话框共用同一套取色规则。
 * 用课程名 hash 取模，保证同一门课在任何界面颜色一致。
 * 颜色来自主题（@Composable getter），因此只能在 Composable 内构造；
 * 列表很小，构造开销可忽略，不额外做缓存。
 */
@Composable
internal fun courseColor(course: String): Color {
    val colors = listOf(
        SuesColors.Primary,
        SuesColors.Success,
        SuesColors.Notice,
        SuesColors.Warning,
        SuesColors.AccentRed,
    )
    val key = course.trim().hashCode()
    return colors[(key and Int.MAX_VALUE) % colors.size]
}

/** 学分、学时这类小数统一去掉尾部多余的 0。 */
internal fun formatCourseNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
