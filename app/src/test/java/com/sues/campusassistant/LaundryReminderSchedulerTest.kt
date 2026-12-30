package com.sues.campusassistant

import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.UjingUsageKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LaundryReminderSchedulerTest {
    @Test
    fun `优先使用服务端剩余秒数估算结束时间`() {
        val order = order(remainSeconds = 1550, workMinutes = 45)

        assertEquals(
            10_000L + 1_550_000L,
            LaundryReminderScheduler.finishAtMillis(order),
        )
    }

    @Test
    fun `剩余秒数为零时使用开始时间和洗涤时长`() {
        val order = order(remainSeconds = 0, workMinutes = 45)

        assertEquals(
            java.time.Instant.parse("2026-11-29T08:45:00Z").toEpochMilli(),
            LaundryReminderScheduler.finishAtMillis(order),
        )
    }

    @Test
    fun `按设备类型区分洗衣和烘干完成提醒`() {
        assertEquals(UjingUsageKind.WASH, order(deviceTypeId = 1).kind)
        assertEquals(UjingUsageKind.DRY, order(deviceTypeId = 3).kind)
        assertEquals(UjingUsageKind.DRY, order(deviceTypeName = "大容量烘干").kind)
        assertEquals(UjingUsageKind.OTHER, order().kind)
    }

    @Test
    fun `剩余秒数刷新不会改变同一订单周期的提醒去重键`() {
        val first = order(remainSeconds = 1500).copy(fetchedAt = 1_000L)
        val refreshed = order(remainSeconds = 300).copy(fetchedAt = 2_000L)

        assertEquals(
            LaundryReminderScheduler.reminderKey(first),
            LaundryReminderScheduler.reminderKey(refreshed),
        )
        assertNotEquals(
            LaundryReminderScheduler.reminderKey(first),
            LaundryReminderScheduler.reminderKey(
                order().copy(washStartTime = "2026-11-29T09:00:00Z"),
            ),
        )
    }

    @Test
    fun `结束后的自动刷新每个订单周期只允许一次`() {
        val gate = LaundryFinishRefreshGate()
        val first = order(remainSeconds = 0)
        val refreshed = order(remainSeconds = 0).copy(fetchedAt = 99_000L)

        assertEquals(true, gate.consume(first))
        assertFalse("到点刷新改写了 fetchedAt 也不能再次自动刷新", gate.consume(refreshed))
        assertFalse(
            "已完成订单不能再触发结束刷新",
            gate.consume(first.copy(status = 60, remainSeconds = 0)),
        )
        assertEquals(
            true,
            gate.consume(first.copy(orderId = "next-order")),
        )
        assertEquals(
            true,
            gate.consume(first.copy(orderId = "next-order", washStartTime = "2026-11-29T10:00:00Z")),
        )
    }

    private fun order(
        remainSeconds: Int = 0,
        workMinutes: Int = 45,
        deviceTypeId: Int? = null,
        deviceTypeName: String? = null,
    ) = LaundryOrder(
        orderId = "12345",
        status = 40,
        statusRemark = "运行中",
        workMinutes = workMinutes,
        remainSeconds = remainSeconds,
        washStartTime = "2026-11-29T08:00:00Z",
        createAt = null,
        deviceNo = null,
        storeName = null,
        deviceTypeId = deviceTypeId,
        deviceTypeName = deviceTypeName,
        fetchedAt = 10_000L,
    )
}
