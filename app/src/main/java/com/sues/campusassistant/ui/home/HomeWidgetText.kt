package com.sues.campusassistant.ui.home

import android.content.res.Resources
import com.sues.campusassistant.R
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

/**
 * 相对日期。传 [res] 时按当前语言输出，不传时保留中文口径（单元测试直接验证这套输出）。
 */
internal fun relativeDateLabel(
    date: LocalDate,
    today: LocalDate,
    res: Resources? = null,
): String {
    if (res != null) {
        if (date == today) return res.getString(R.string.widget_today)
        if (date == today.plusDays(1)) return res.getString(R.string.widget_tomorrow)
        val weekdays = res.getStringArray(R.array.widget_weekdays)
        val weekday = weekdays[date.dayOfWeek.value - 1]
        return res.getString(R.string.widget_month_day, weekday, date.monthValue, date.dayOfMonth)
    }
    return when {
        date == today -> "今天"
        date == today.plusDays(1) -> "明天"
        else -> {
            val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[
                date.dayOfWeek.value - 1
            ]
            "$weekday ${date.monthValue}-${date.dayOfMonth}"
        }
    }
}

internal fun remainingTimeLabel(
    eventAt: Long?,
    now: LocalDateTime,
    pastLabel: String? = null,
    res: Resources? = null,
): String {
    val past = pastLabel ?: res?.getString(R.string.widget_past) ?: "已结束"
    if (eventAt == null || eventAt <= 0L) {
        return res?.getString(R.string.widget_time_unknown) ?: "时间待确认"
    }
    val target = Instant.ofEpochMilli(eventAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
    val minutes = Duration.between(now, target).toMinutes()
    if (minutes <= 0) return past
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val remainingMinutes = minutes % 60
    if (res != null) {
        return when {
            days > 0 -> res.getString(R.string.widget_remaining_days, days, hours)
            hours > 0 -> res.getString(R.string.widget_remaining_hours, hours, remainingMinutes)
            else -> res.getString(R.string.widget_remaining_minutes, remainingMinutes)
        }
    }
    return when {
        days > 0 -> "剩余 ${days}天${hours}小时"
        hours > 0 -> "剩余 ${hours}小时${remainingMinutes}分钟"
        else -> "剩余 ${remainingMinutes}分钟"
    }
}

internal fun remainingTimeLabel(
    eventAt: Long?,
    nowMillis: Long,
    pastLabel: String? = null,
    res: Resources? = null,
): String = remainingTimeLabel(eventAt, localDateTimeOf(nowMillis), pastLabel, res)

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
    pastLabel: String? = null,
    res: Resources? = null,
): Pair<String, String> {
    val past = pastLabel ?: res?.getString(R.string.widget_past) ?: "已结束"
    if (eventAt == null || eventAt <= 0L) {
        return "—" to (res?.getString(R.string.widget_time_unknown) ?: "时间待确认")
    }
    val minutes = Duration.between(localDateTimeOf(nowMillis), localDateTimeOf(eventAt)).toMinutes()
    if (minutes <= 0) return past to ""
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val rest = minutes % 60
    if (res != null) {
        return when {
            days > 0 -> "$days" to res.getString(R.string.widget_countdown_days, hours)
            hours > 0 -> "$hours" to res.getString(R.string.widget_countdown_hours, rest)
            else -> "$rest" to res.getString(R.string.widget_countdown_minutes)
        }
    }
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
