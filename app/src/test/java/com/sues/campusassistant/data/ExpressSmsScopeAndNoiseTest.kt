package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressEntityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 明确校内范围边界：
 * - 已内置或用户确认的校内地点直接信任；
 * - 未知地点只有短信含校内线索时才进入待确认；
 * - 完全没有任何校内线索的校外地点不进入快递列表；
 * - 只有通用“取件码/取件”而没有快递证据的短信不能进入列表；
 *   误拒由快递证据门槛负责，不维护洗衣、外卖等其他业务的黑名单。
 */
class ExpressSmsScopeAndNoiseTest {
    @Test
    fun offCampusCourierMessagesWithoutCampusEvidenceAreRejected() {
        val cases = listOf(
            "【德邦快递】您的包裹已到上海市区文汇路快递站，请凭取件码A1-2001取件。",
            "【顺丰速运】您的包裹已到上海市徐汇区某小区快递柜，请凭取件码SF-9001取件。",
            "【中通快递】您的包裹已到上海对外经贸大学北门快递站，请凭取件码B2-2002取件。",
        )

        cases.forEach { body ->
            assertNull(
                "没有校内线索的校外地点不应进入快递列表：$body",
                ExpressSmsParser.parse(body, receivedAt = 1_800_200_000_000L),
            )
        }
    }

    @Test
    fun campusEvidenceOutsideExtractedLocationAllowsConfirmation() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【飞马快运】您的快递已到东区新驿站，请凭取件码A1-2003取件。地址：龙腾路333号。",
                receivedAt = 1_800_200_050_000L,
            )
        )

        assertEquals("东区新驿站", parcel.location)
        assertEquals(ExpressEntityStatus.NEW, parcel.locationStatus)
        assertTrue(parcel.needsConfirmation)
    }

    @Test
    fun campusEvidencedNewLocationIsAcceptedEvenWithUnknownCourier() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【取件助手】您的包裹已到工程大东区新驿站，请凭取件码K-3301取件。",
                receivedAt = 1_800_200_060_000L,
            )
        )

        assertEquals("未知快递", parcel.courier)
        assertEquals(ExpressEntityStatus.UNKNOWN, parcel.courierStatus)
        assertEquals(ExpressEntityStatus.NEW, parcel.locationStatus)
        assertTrue(parcel.needsConfirmation)
    }

    @Test
    fun rejectsAffectedCampusMessageWithoutCourierEvidence() {
        assertNull(
            "即使有校内线索，没有快递/驿站锚点也不能当作快递：",
            ExpressSmsParser.parse(
                body = "【便利店】请凭取件码M123到工程大校园便利店取件。",
                receivedAt = 1_800_200_250_000L,
            ),
        )
    }

    @Test
    fun parcelEvidenceWinsOverUnrelatedServiceWords() {
        val parcel = requireNotNull(
            ExpressSmsParser.parse(
                body = "【顺丰速运】您购买的洗衣液快递已到工程大校园洗衣店代收点，请凭取件码H345取件。",
                receivedAt = 1_800_200_200_000L,
            )
        )
        assertEquals("H345", parcel.pickupCode)
        assertEquals("工程大校园洗衣店代收点", parcel.location)
        assertEquals(ExpressEntityStatus.NEW, parcel.locationStatus)
    }

    @Test
    fun rejectsLifeServicePickupMessageWithoutExpressEvidence() {
        assertNull(
            ExpressSmsParser.parse(
                body = "【U净洗衣】您的衣物已到工程大校园洗衣房，请凭取件码L123取件。",
                receivedAt = 1_800_200_210_000L,
            ),
        )
    }

    @Test
    fun ambiguousGenericPickupCodeWithoutCourierAnchorIsIgnored() {
        assertNull(
            ExpressSmsParser.parse(
                body = "【便利店】请凭取件码M123到工程大校园便利店取件。",
                receivedAt = 1_800_200_300_000L,
            )
        )
    }
}
