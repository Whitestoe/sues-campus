package com.sues.campusassistant.ui.home

import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 首页纯逻辑的边界测试：这些函数直接决定卡片上显示的数字和文案。
 * 文案由 Android 资源按语言生成，这里只验证与语言无关的分类计算。
 */
class HomeWidgetFormattingTest {

    private fun millisOf(dateTime: LocalDateTime): Long =
        dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun record(kind: UjingUsageKind, amount: String?) = UjingUsageRecord(
        id = kind.name + (amount ?: "null"),
        kind = kind,
        title = "洗衣",
        storeName = null,
        createdAt = 0L,
        statusText = "",
        amount = amount?.let(::BigDecimal),
        amountUnit = "元",
    )

    // ---- HomeWidgetText.remainingTimeState ----

    @Test
    fun remainingTimeState_marksUnknownWhenTimeMissing() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals(RemainingTimeState.Unknown, remainingTimeState(null, now))
        assertEquals(RemainingTimeState.Unknown, remainingTimeState(0L, now))
    }

    @Test
    fun remainingTimeState_marksPastForFinishedEvents() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals(RemainingTimeState.Past, remainingTimeState(millisOf(now), now))
        assertEquals(RemainingTimeState.Past, remainingTimeState(millisOf(now.minusMinutes(5)), now))
    }

    @Test
    fun remainingTimeState_reportsMinutesHoursAndDays() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals(
            RemainingTimeState.Minutes(30),
            remainingTimeState(millisOf(now.plusMinutes(30)), now),
        )
        assertEquals(
            RemainingTimeState.Hours(2, 15),
            remainingTimeState(millisOf(now.plusMinutes(135)), now),
        )
        assertEquals(
            RemainingTimeState.Days(1, 2),
            remainingTimeState(millisOf(now.plusMinutes(1_560)), now),
        )
    }

    // ---- HomeWidgetText.formatLaundryCountdown ----

    @Test
    fun formatLaundryCountdown_carriesAcrossBoundary() {
        assertEquals("59:59", formatLaundryCountdown(3_599))
        assertEquals("1:00:00", formatLaundryCountdown(3_600))
        assertEquals("00:00", formatLaundryCountdown(0))
        // 过期的订单不能显示负倒计时。
        assertEquals("00:00", formatLaundryCountdown(-90))
    }

    // ---- HomeWidgetSelectors ----

    @Test
    fun monthlyLaundrySpend_ignoresRecordsWithoutAmount() {
        val records = listOf(
            record(UjingUsageKind.WASH, "6.50"),
            record(UjingUsageKind.DRY, null),
            record(UjingUsageKind.WATER, "0.30"),
        )
        assertEquals(BigDecimal("6.80"), HomeWidgetSelectors.monthlyLaundrySpend(records))
        assertEquals(BigDecimal.ZERO, HomeWidgetSelectors.monthlyLaundrySpend(emptyList()))
    }

    @Test
    fun lastUpdatedState_handlesMissingRecentAndOldData() {
        val now = 100_000_000L
        assertEquals(UpdatedLabelState.Never, HomeWidgetSelectors.lastUpdatedState(0L, now))
        assertEquals(UpdatedLabelState.JustNow, HomeWidgetSelectors.lastUpdatedState(now, now))
        assertEquals(
            UpdatedLabelState.MinutesAgo(5),
            HomeWidgetSelectors.lastUpdatedState(now - 5 * 60_000L, now),
        )
        assertEquals(
            UpdatedLabelState.At(formatMonthDayTime(now - 2 * 60 * 60_000L)),
            HomeWidgetSelectors.lastUpdatedState(now - 2 * 60 * 60_000L, now),
        )
    }

    @Test
    fun money_keepsTwoDecimals() {
        assertEquals("104.10", HomeWidgetSelectors.money(BigDecimal("104.1")))
        assertEquals("0.00", HomeWidgetSelectors.money(BigDecimal.ZERO))
    }
}
