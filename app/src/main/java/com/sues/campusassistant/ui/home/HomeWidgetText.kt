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

/** 首页组件文本的纯分类结果；显示文案统一由 Android 资源按当前语言生成。 */
internal sealed interface RemainingTimeState {
    data class Days(val days: Long, val hours: Long) : RemainingTimeState
    data class Hours(val hours: Long, val minutes: Long) : RemainingTimeState
    data class Minutes(val minutes: Long) : RemainingTimeState
    data object Past : RemainingTimeState
    data object Unknown : RemainingTimeState
}

/** 相对日期。显示文案必须由资源提供，避免英文系统下出现硬编码中文兜底。 */
internal fun relativeDateLabel(
    date: LocalDate,
    today: LocalDate,
    res: Resources,
): String {
    if (date == today) return res.getString(R.string.widget_today)
    if (date == today.plusDays(1)) return res.getString(R.string.widget_tomorrow)
    val weekdays = res.getStringArray(R.array.widget_weekdays)
    val weekday = weekdays[date.dayOfWeek.value - 1]
    return res.getString(R.string.widget_month_day, weekday, date.monthValue, date.dayOfMonth)
}

internal fun remainingTimeState(
    eventAt: Long?,
    now: LocalDateTime,
): RemainingTimeState {
    if (eventAt == null || eventAt <= 0L) {
        return RemainingTimeState.Unknown
    }
    val target = Instant.ofEpochMilli(eventAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
    val minutes = Duration.between(now, target).toMinutes()
    if (minutes <= 0) return RemainingTimeState.Past
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val remainingMinutes = minutes % 60
    return when {
        days > 0 -> RemainingTimeState.Days(days, hours)
        hours > 0 -> RemainingTimeState.Hours(hours, remainingMinutes)
        else -> RemainingTimeState.Minutes(remainingMinutes)
    }
}

internal fun remainingTimeState(
    eventAt: Long?,
    nowMillis: Long,
): RemainingTimeState = remainingTimeState(eventAt, localDateTimeOf(nowMillis))

internal fun remainingTimeLabel(
    eventAt: Long?,
    now: LocalDateTime,
    pastLabel: String? = null,
    res: Resources,
): String = when (val state = remainingTimeState(eventAt, now)) {
    is RemainingTimeState.Days -> res.getString(R.string.widget_remaining_days, state.days, state.hours)
    is RemainingTimeState.Hours -> res.getString(R.string.widget_remaining_hours, state.hours, state.minutes)
    is RemainingTimeState.Minutes -> res.getString(R.string.widget_remaining_minutes, state.minutes)
    RemainingTimeState.Past -> pastLabel ?: res.getString(R.string.widget_past)
    RemainingTimeState.Unknown -> res.getString(R.string.widget_time_unknown)
}

internal fun remainingTimeLabel(
    eventAt: Long?,
    nowMillis: Long,
    pastLabel: String? = null,
    res: Resources,
): String = remainingTimeLabel(eventAt, localDateTimeOf(nowMillis), pastLabel, res)

internal fun countdownParts(
    eventAt: Long?,
    nowMillis: Long,
    pastLabel: String? = null,
    res: Resources,
): Pair<String, String> = when (val state = remainingTimeState(eventAt, nowMillis)) {
    is RemainingTimeState.Days -> state.days.toString() to res.getString(R.string.widget_countdown_days, state.hours)
    is RemainingTimeState.Hours -> state.hours.toString() to res.getString(R.string.widget_countdown_hours, state.minutes)
    is RemainingTimeState.Minutes -> state.minutes.toString() to res.getString(R.string.widget_countdown_minutes)
    RemainingTimeState.Past -> (pastLabel ?: res.getString(R.string.widget_past)) to ""
    RemainingTimeState.Unknown -> "—" to res.getString(R.string.widget_time_unknown)
}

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
