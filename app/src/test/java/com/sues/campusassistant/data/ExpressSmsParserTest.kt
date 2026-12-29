package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressSmsParserTest {
    @Test
    fun parsesKnownSchoolPickupPatterns() {
        val messages = listOf(
            "【顺丰速运】您的包裹（尾号:0001）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1001取件，谢谢。",
            "【顺丰速运】您的包裹已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1002取件。有问题请联系顺丰小哥。",
            "【菜鸟驿站】您有1个包裹已到工技大三期菜鸟驿站，请凭11-2-1003取件",
            "【菜鸟驿站】请凭11-4-1004到工技大三期登灵超市旁菜鸟驿站取件，查询详情u.cainiao.com/example",
            "【韵达快递】请凭11-2-1005到工程大北门快递服务中心取件，地址：龙腾路333号。",
            "【申通快递】请凭11-7-1006到工程大北门快递服务中心取件，地址：龙腾路333号。",
            "【京东】取件通知，您的申通快递770000000000001已到代收点工程技术大学三期11号楼快递服务中心，请凭取件码11-6-10070取件",
            "【取件通知】您的中通快递75600000000001已到菜鸟驿站工技大三期菜鸟登灵超市旁沿河，请凭取件码11-5-1008取件",
            "【顺丰速运】您的包裹（尾号:0002）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1009取件，谢谢。",
            "【顺丰速运】您的包裹（尾号:0003）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1010取件，谢谢。",
            "【顺丰速运】您的包裹（尾号:0004）已到工程大三期十一号楼顺丰站点，请于19:30前凭11-1-1011取件，谢谢。",
            "【菜鸟驿站】您有1个包裹已到工技大三期登灵超市旁菜鸟驿站，请凭11-2-1012取件",
            "【菜鸟驿站】您有1个包裹已到工技大三期登灵超市旁菜鸟驿站，请凭11-5-1013取件。如需查询更多信息，点击u.cainiao.com/example",
        )

        val parcels = messages.mapIndexed { index, body ->
            requireNotNull(
                ExpressSmsParser.parse(
                    body = body,
                    receivedAt = 1_800_000_000_000L + index,
                )
            )
        }

        assertEquals("顺丰速运", parcels[0].courier)
        assertEquals("11-1-1001", parcels[0].shelfCode)
        assertEquals("19:30", parcels[0].deadline)
        assertTrue(parcels[0].location.contains("顺丰站点"))
        assertEquals("菜鸟驿站", parcels[2].courier)
        assertEquals("11-6-10070", parcels[6].shelfCode)
        assertEquals("申通快递", parcels[6].courier)
        assertTrue(parcels[6].location.contains("快递服务中心"))
        assertEquals(13, parcels.size)
    }

    @Test
    fun parsesOtherSchoolCourierTemplatesFromRealInbox() {
        val cases = listOf(
            Triple(
                "【全递达】您好.您的京东快递已到工程大学北门快递中心.请凭E9228领取.工作时间7点-19点电话00000000000",
                "E9228",
                "京东物流",
            ),
            Triple(
                "【递管家】您的快递:*5221已到工程学院北门快递中心，请凭E6004前往人工货架领取，咨询快递员",
                "E6004",
                "未知快递",
            ),
            Triple(
                "【递管家】您的圆通速递:*1019已到工技大三期学生11号楼快递中心，请凭50-1-07010前往人工货架领取，咨询00000000000",
                "50-1-07010",
                "圆通速递",
            ),
            Triple(
                "【妈妈驿站】取货码17-14-0758，您有圆通快递包裹，已到工程大北门快递中心",
                "17-14-0758",
                "圆通速递",
            ),
        )

        cases.forEachIndexed { index, (body, code, courier) ->
            val parcel = requireNotNull(
                ExpressSmsParser.parse(body, receivedAt = 1_800_000_000_000L + index)
            ) { "failed to parse: $body" }
            assertEquals(code, parcel.shelfCode)
            assertEquals(courier, parcel.courier)
            assertTrue(parcel.location.isNotBlank())
            assertTrue("unexpected location: ${parcel.location}", parcel.location.length < 40)
        }

        val fullDelivery = requireNotNull(
            ExpressSmsParser.parse(cases[0].first, receivedAt = 1_800_000_000_000L)
        )
        assertEquals("工程大学北门快递中心", fullDelivery.location)
        assertEquals("全递达", fullDelivery.source)
    }

    @Test
    fun rejectsSchoolMessagesWithoutPickupCode() {
        val noCodeMessages = listOf(
            "【京东物流】您的快递尾号0002，已存放至指定地点，请在京东快递小程序查看图片，联系电话已脱敏，请您及时取件。",
            "【京东物流】您的运单尾号为0002的快递已由客户指定地点代收-北门京东快递，查询取件码联系快递员谢谢。",
            "【取件通知】您的中通快递已到菜鸟驿站工技大三期登灵超市旁，请凭隐私号已脱敏取件。",
        )

        noCodeMessages.forEach { body ->
            assertNull(
                ExpressSmsParser.parse(
                    body = body,
                    receivedAt = 1_800_000_000_000L,
                )
            )
        }
    }

    @Test
    fun rejectsNonSchoolPickupMessages() {
        assertNull(
            ExpressSmsParser.parse(
                body = "【菜鸟驿站】您有包裹已到某小区菜鸟驿站，请凭1-2-3456取件",
                receivedAt = 1_800_000_000_000L,
            )
        )
    }
}
