package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressEntityStatus
import com.sues.campusassistant.model.ExpressIntent
import com.sues.campusassistant.model.ExpressParcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressLearningTest {
    private val body = "【飞马快运】您的快递已到东区新驿站，请凭1-2-3456取件，地址：龙腾路333号"

    @Test
    fun `legacy records default to known entities and ready pickup`() {
        val parcel = parseExpressSmsJson(
            """
            [{
              "id":"legacy",
              "courier":"中通快递",
              "pickupCode":"1-2-3456",
              "location":"工技大三期菜鸟驿站",
              "deadline":"18:00",
              "receivedAt":100,
              "source":"菜鸟驿站"
            }]
            """.trimIndent()
        ).single()

        assertEquals(ExpressIntent.PICKUP_READY, parcel.intent)
        assertEquals(ExpressEntityStatus.KNOWN, parcel.courierStatus)
        assertEquals(ExpressEntityStatus.KNOWN, parcel.locationStatus)
    }

    @Test
    fun `new encrypted payload round trips parcel flags and learned entities`() {
        val parcel = firstParcel(known = ExpressKnownEntities())
        val data = ExpressSmsStoredData(
            parcels = listOf(parcel),
            knownEntities = ExpressKnownEntities(
                carriers = setOf("飞马快运"),
                locations = setOf("东区新驿站"),
            ),
        )

        val restored = parseExpressSmsStoredData(encodeExpressSmsStoredData(data))

        assertEquals(data, restored)
        assertEquals(ExpressIntent.PICKUP_READY, restored.parcels.single().intent)
        assertEquals(ExpressEntityStatus.NEW, restored.parcels.single().courierStatus)
    }

    @Test
    fun `legacy array payload still loads and starts with empty entity memory`() {
        val restored = parseExpressSmsStoredData("[]")

        assertTrue(restored.parcels.isEmpty())
        assertEquals(ExpressKnownEntities(), restored.knownEntities)
    }

    @Test
    fun `confirmation learns new carrier and location for later parsing`() {
        val first = firstParcel(known = ExpressKnownEntities())
        assertEquals(ExpressEntityStatus.NEW, first.courierStatus)
        assertEquals(ExpressEntityStatus.NEW, first.locationStatus)
        assertTrue(first.needsConfirmation)

        val confirmed = confirmExpressParcelWithLearning(first, ExpressKnownEntities())

        assertEquals(setOf("飞马快运"), confirmed.knownEntities.carriers)
        assertEquals(setOf("东区新驿站"), confirmed.knownEntities.locations)
        assertEquals(ExpressEntityStatus.KNOWN, confirmed.parcel.courierStatus)
        assertEquals(ExpressEntityStatus.KNOWN, confirmed.parcel.locationStatus)
        assertFalse(confirmed.parcel.needsConfirmation)

        val parsedAgain = firstParcel(known = confirmed.knownEntities)
        assertEquals(first.id, parsedAgain.id)
        assertEquals(ExpressEntityStatus.KNOWN, parsedAgain.courierStatus)
        assertEquals(ExpressEntityStatus.KNOWN, parsedAgain.locationStatus)
        assertFalse(parsedAgain.needsConfirmation)
    }

    @Test
    fun `learned campus location stays trusted without a school clue later`() {
        val known = ExpressKnownEntities(locations = setOf("东区新驿站"))
        val later = "【菜鸟驿站】您的包裹已到东区新驿站，请凭取件码A1-2002取件。"

        val parcel = requireNotNull(
            ExpressSmsParser.parseAll(later, 200, known).singleOrNull()
        )

        assertEquals(ExpressEntityStatus.KNOWN, parcel.locationStatus)
        assertFalse(parcel.needsConfirmation)
    }

    @Test
    fun `v2 upgrade drops unverified off campus rows but keeps campus pending and known rows`() {
        val restored = parseExpressSmsStoredData(
            """
            {
              "version":2,
              "parcels":[
                {"id":"legacy-off-campus","courier":"菜鸟驿站","pickupCode":"A1","location":"某小区菜鸟驿站","receivedAt":3,"source":"菜鸟驿站","needsConfirmation":true,"locationStatus":"NEW"},
                {"id":"legacy-campus-pending","courier":"飞马快运","pickupCode":"A2","location":"工程大东区新驿站","receivedAt":2,"source":"飞马快运","needsConfirmation":true,"locationStatus":"NEW"},
                {"id":"learned","courier":"中通快递","pickupCode":"A3","location":"工技大三期菜鸟驿站","receivedAt":1,"source":"菜鸟驿站","locationStatus":"KNOWN"}
              ],
              "knownEntities":{"carriers":[],"locations":[]}
            }
            """.trimIndent()
        )

        assertEquals(
            listOf("legacy-campus-pending", "learned"),
            restored.parcels.map { it.id },
        )
    }

    @Test
    fun `confirmation does not memorize unknown carrier or missing location`() {
        val parcel = ExpressParcel(
            id = "pending",
            courier = "未知快递",
            pickupCode = "",
            location = "",
            deadline = "",
            receivedAt = 100,
            source = "取件通知",
            codeType = ExpressCodeType.UNKNOWN,
            templateType = "pending",
            needsConfirmation = true,
            intent = ExpressIntent.ARRIVED_INCOMPLETE,
            courierStatus = ExpressEntityStatus.UNKNOWN,
            locationStatus = ExpressEntityStatus.UNKNOWN,
        )

        val confirmed = confirmExpressParcelWithLearning(parcel, ExpressKnownEntities())

        assertEquals(ExpressKnownEntities(), confirmed.knownEntities)
        assertEquals(ExpressEntityStatus.UNKNOWN, confirmed.parcel.courierStatus)
        assertEquals(ExpressEntityStatus.UNKNOWN, confirmed.parcel.locationStatus)
        assertFalse(confirmed.parcel.needsConfirmation)
    }

    private fun firstParcel(known: ExpressKnownEntities): ExpressParcel =
        requireNotNull(ExpressSmsParser.parseAll(body, 100, known).firstOrNull())
}
