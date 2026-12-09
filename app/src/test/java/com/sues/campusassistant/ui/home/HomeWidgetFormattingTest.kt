package com.sues.campusassistant.ui.home

import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 首页纯逻辑的边界测试：这些函数直接决定卡片上显示的数字和文案，
 * 之前只有 countdownParts 有覆盖，主文案与洗衣累计金额都没有回归保护。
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

    // ---- HomeWidgetText.remainingTimeLabel ----

    @Test
    fun remainingTimeLabel_fallsBackWhenTimeUnknown() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals("时间待确认", remainingTimeLabel(null, now))
        assertEquals("时间待确认", remainingTimeLabel(0L, now))
    }

    @Test
    fun remainingTimeLabel_usesPastLabelForFinishedEvents() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals("截止", remainingTimeLabel(millisOf(now), now, "截止"))
        assertEquals("截止", remainingTimeLabel(millisOf(now.minusMinutes(5)), now, "截止"))
    }

    @Test
    fun remainingTimeLabel_reportsMinutesHoursAndDays() {
        val now = LocalDateTime.of(2026, 12, 9, 10, 0)
        assertEquals("剩余 30分钟", remainingTimeLabel(millisOf(now.plusMinutes(30)), now))
        assertEquals("剩余 2小时15分钟", remainingTimeLabel(millisOf(now.plusMinutes(135)), now))
        assertEquals("剩余 1天2小时", remainingTimeLabel(millisOf(now.plusMinutes(1_560)), now))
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
    fun lastUpdatedLabel_handlesMissingRecentAndOldData() {
        val now = 100_000_000L
        assertEquals("尚未更新", HomeWidgetSelectors.lastUpdatedLabel(0L, now))
        assertEquals("刚刚更新", HomeWidgetSelectors.lastUpdatedLabel(now, now))
        assertEquals("5 分钟前更新", HomeWidgetSelectors.lastUpdatedLabel(now - 5 * 60_000L, now))
    }

    @Test
    fun money_keepsTwoDecimals() {
        assertEquals("104.10", HomeWidgetSelectors.money(BigDecimal("104.1")))
        assertEquals("0.00", HomeWidgetSelectors.money(BigDecimal.ZERO))
    }
}