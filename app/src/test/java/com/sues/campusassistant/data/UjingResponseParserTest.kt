package com.sues.campusassistant.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.sues.campusassistant.model.UjingUsageKind
import java.math.BigDecimal

class UjingResponseParserTest {
    @Test
    fun `读取运行订单数组中的订单号`() {
        val root = JSONObject(
            """{"code":0,"data":[{"orderId":12345,"status":40}]}"""
        )

        assertEquals("12345", UjingResponseParser.runningOrderId(root))
    }

    @Test
    fun `空运行订单数组返回空`() {
        val root = JSONObject("""{"code":0,"data":[]}""")

        assertNull(UjingResponseParser.runningOrderId(root))
    }

    @Test
    fun `解析运行中订单详情`() {
        val root = JSONObject(
            """
            {
              "code": 0,
              "data": {
                "orderId": 12345,
                "status": "40",
                "statusRemark": "运行中",
                "workTime": "45",
                "remainTime": 1550,
                "washStartTime": "2026-11-29T08:00:00Z",
                "deviceTypeId": 3,
                "deviceTypeName": "大容量烘干",
                "deviceNo": "325-1-01",
                "storeName": "一号洗衣房"
              }
            }
            """.trimIndent()
        )

        val order = UjingResponseParser.orderDetail(root, fetchedAt = 1_000L)

        assertEquals("12345", order?.orderId)
        assertEquals(40, order?.status)
        assertTrue(order?.running == true)
        assertEquals(45, order?.workMinutes)
        assertEquals(1550, order?.remainSeconds)
        assertEquals(3, order?.deviceTypeId)
        assertEquals("大容量烘干", order?.deviceTypeName)
        assertEquals(UjingUsageKind.DRY, order?.kind)
        assertEquals("烘干已完成", order?.completionTitle)
        assertEquals(1_000L, order?.fetchedAt)
    }

    @Test
    fun `U净历史按时间倒序并识别洗衣设备`() {
        val root = JSONObject(
            """
            {
              "code": 0,
              "data": [
                {
                  "orderId": 101,
                  "status": 50,
                  "deviceNo": "01",
                  "deviceTypeName": "滚筒机",
                  "storeName": "一号洗衣房",
                  "createAt": "2026-11-28T08:00:00Z"
                },
                {
                  "orderId": 102,
                  "status": 50,
                  "deviceNo": "02",
                  "createAt": "2026-11-29T08:00:00Z"
                },
                {
                  "orderId": 103,
                  "status": 50,
                  "deviceNo": "03",
                  "createAt": "2026-11-01T08:00:00Z"
                },
                {
                  "orderId": 104,
                  "status": 50,
                  "deviceNo": "04",
                  "deviceTypeName": "大容量烘干",
                  "createAt": "2026-11-30T08:00:00Z"
                }
              ]
            }
            """.trimIndent()
        )
        val history = UjingResponseParser.history(root)

        assertEquals(listOf("W104", "W102", "W101", "W103"), history.map { it.id })
        assertEquals(UjingUsageKind.DRY, history.first().kind)
        assertEquals(UjingUsageKind.WASH, history[2].kind)
        assertEquals("01号 · 滚筒机", history[2].title)
    }

    @Test
    fun `解析饮水记录并保留金额`() {
        val root = JSONObject(
            """
            {
              "code": 0,
              "data": [
                {
                  "id": 9001,
                  "storeName": "教学楼饮水点",
                  "no": "A03",
                  "createAt": "2026-11-30T01:02:03Z",
                  "payment": "0.35",
                  "unit": "元",
                  "payModeName": "余额支付"
                }
              ]
            }
            """.trimIndent()
        )

        val record = UjingResponseParser.waterHistory(root).single()

        assertEquals(UjingUsageKind.WATER, record.kind)
        assertEquals("A03号饮水机", record.title)
        assertEquals(BigDecimal("0.35"), record.amount)
        assertEquals("¥0.35", record.amountText)
        assertEquals("余额支付", record.statusText)
    }

    @Test
    fun `从洗衣订单详情解析实付金额`() {
        val root = JSONObject(
            """
            {
              "code": 0,
              "data": {
                "orderId": 101,
                "payPrice": 3.5,
                "payment": 4.0
              }
            }
            """.trimIndent()
        )

        assertEquals(BigDecimal("3.5"), UjingResponseParser.orderAmount(root))
    }

    @Test
    fun `从订单详情和设备接口补全设备类型`() {
        val detail = JSONObject(
            """{"code":0,"data":{"orderId":101,"deviceId":"device-1"}}"""
        )
        val program = JSONObject(
            """{"code":0,"data":{"deviceTypeId":10,"deviceTypeName":"大容量烘干"}}"""
        )

        assertEquals("device-1", UjingResponseParser.orderDeviceId(detail))
        assertEquals(
            10 to "大容量烘干",
            UjingResponseParser.deviceType(program),
        )
    }
}
