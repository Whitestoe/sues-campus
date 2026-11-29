package com.sues.campusassistant

import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.UjingUsageKind
import org.junit.Assert.assertEquals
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
        assertEquals("洗衣已完成", order(deviceTypeId = 1).completionTitle)
        assertEquals("烘干已完成", order(deviceTypeId = 3).completionTitle)
        assertEquals("烘干已完成", order(deviceTypeName = "大容量烘干").completionTitle)
        assertEquals("U净订单已完成", order().completionTitle)
        assertEquals(UjingUsageKind.OTHER, order().kind)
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
