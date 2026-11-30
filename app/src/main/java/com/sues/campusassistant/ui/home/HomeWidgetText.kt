package com.sues.campusassistant.ui.home

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** 首页组件与其它页面共用的文本格式化，保持同一套显示口径。 */

internal fun localDateTimeOf(nowMillis: Long): LocalDateTime =
    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()

internal fun relativeDateLabel(date: LocalDate, today: LocalDate): String = when {
    date == today -> "今天"
    date == today.plusDays(1) -> "明天"
    else -> {
        val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[
            date.dayOfWeek.value - 1
        ]
        "$weekday ${date.monthValue}-${date.dayOfMonth}"
    }
}

internal fun remainingTimeLabel(
    eventAt: Long?,
    now: LocalDateTime,
    pastLabel: String = "已结束",
): String {
    if (eventAt == null || eventAt <= 0L) return "时间待确认"
    val target = Instant.ofEpochMilli(eventAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
    val minutes = Duration.between(now, target).toMinutes()
    if (minutes <= 0) return pastLabel
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val remainingMinutes = minutes % 60
    return when {
        days > 0 -> "剩余 ${days}天${hours}小时"
        hours > 0 -> "剩余 ${hours}小时${remainingMinutes}分钟"
        else -> "剩余 ${remainingMinutes}分钟"
    }
}

internal fun remainingTimeLabel(
    eventAt: Long?,
    nowMillis: Long,
    pastLabel: String = "已结束",
): String = remainingTimeLabel(eventAt, localDateTimeOf(nowMillis), pastLabel)

internal fun formatGpa(value: Double): String =
    if (value > 0.0) String.format(Locale.CHINA, "%.3f", value) else "—"

internal fun formatCredit(value: Double): String =
    if (value > 0.0) String.format(Locale.CHINA, "%.1f", value) else "0"

internal fun formatSigned(value: BigDecimal): String =
    (if (value.signum() > 0) "+" else "") + value.setScale(2, RoundingMode.HALF_UP).toPlainString()

internal fun formatLaundryCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = safe % 3600 / 60
    val rest = safe % 60
    return when {
        hours > 0 -> String.format(Locale.CHINA, "%d:%02d:%02d", hours, minutes, rest)
        else -> String.format(Locale.CHINA, "%02d:%02d", minutes, rest)
    }
}

/** 主数据用大数字 + 单位展示倒计时，完整语义由 remainingTimeLabel 提供。 */
internal fun countdownParts(
    eventAt: Long?,
    nowMillis: Long,
    pastLabel: String = "已结束",
): Pair<String, String> {
    if (eventAt == null || eventAt <= 0L) return "—" to "时间待确认"
    val minutes = Duration.between(localDateTimeOf(nowMillis), localDateTimeOf(eventAt)).toMinutes()
    if (minutes <= 0) return pastLabel to ""
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val rest = minutes % 60
    return when {
        days > 0 -> "$days" to "天${hours}小时"
        hours > 0 -> "$hours" to "小时${rest}分"
        else -> "$rest" to "分钟"
    }
}

internal fun formatMonthDayTime(epochMillis: Long): String {
    val time = localDateTimeOf(epochMillis)
    return String.format(
        Locale.CHINA,
        "%02d-%02d %02d:%02d",
        time.monthValue,
        time.dayOfMonth,
        time.hour,
        time.minute,
    )
}
