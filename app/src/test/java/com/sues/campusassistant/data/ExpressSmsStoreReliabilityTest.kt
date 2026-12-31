package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressParcel
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressSmsStoreReliabilityTest {
    @Test
    fun `explicit empty array is distinct from unreadable json`() {
        assertEquals(emptyList<ExpressParcel>(), parseExpressSmsJson("[]"))
        assertThrows(JSONException::class.java) { parseExpressSmsJson("") }
        assertThrows(JSONException::class.java) { parseExpressSmsJson("{not-json") }
        assertThrows(JSONException::class.java) { parseExpressSmsJson("[{\"id\":\"p1\"") }
        assertThrows(JSONException::class.java) { parseExpressSmsJson("{\"id\":\"p1\"}") }
    }

    @Test
    fun `malformed rows are skipped without losing valid rows`() {
        val parcels = parseExpressSmsJson(
            """
            [
              {"id":"","courier":"空 id"},
              {"courier":"缺少 id"},
              42,
              {
                "id":"p1",
                "courier":"中通",
                "pickupCode":"A-1",
                "location":"南区驿站",
                "deadline":"18:00",
                "receivedAt":123,
                "source":"SMS",
                "picked":true
              }
            ]
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                ExpressParcel(
                    id = "p1",
                    courier = "中通",
                    pickupCode = "A-1",
                    location = "南区驿站",
                    deadline = "18:00",
                    receivedAt = 123L,
                    source = "SMS",
                    picked = true,
                    codeType = ExpressCodeType.UNKNOWN,
                )
            ),
            parcels,
        )
    }

    @Test
    fun `encoded parcels round trip including code type and picked flag`() {
        val parcels = listOf(
            parcel("p1", receivedAt = 100L, picked = true),
            parcel(
                "p2",
                receivedAt = 200L,
                pickupCode = "B-2",
                codeType = ExpressCodeType.PICKUP_CODE,
            ),
        )

        assertEquals(parcels, parseExpressSmsJson(encodeExpressSmsJson(parcels)))
        assertEquals("架-p1", parcels[0].shelfCode)
        assertEquals("", parcels[1].shelfCode)
    }

    @Test
    fun `legacy json remains readable and privacy number records are dropped`() {
        val parcels = parseExpressSmsJson(
            """
            [
              {"id":"legacy-shelf","courier":"顺丰","shelfCode":"11-1-1001","location":"站点","deadline":"","receivedAt":1,"source":"SMS"},
              {"id":"legacy-privacy","courier":"中通","shelfCode":"13800000000","location":"驿站","deadline":"","receivedAt":2,"source":"SMS"},
              {"id":"legacy-pickup","courier":"圆通","pickupCode":"17-14-0758","location":"驿站","deadline":"","receivedAt":3,"source":"SMS"}
            ]
            """.trimIndent(),
        )

        assertEquals(listOf("legacy-shelf", "legacy-pickup"), parcels.map { it.id })
        val shelf = parcels.first { it.id == "legacy-shelf" }
        assertEquals("11-1-1001", shelf.pickupCode)
        assertEquals(ExpressCodeType.UNKNOWN, shelf.codeType)
        assertEquals("", shelf.shelfCode)

        val pickup = parcels.first { it.id == "legacy-pickup" }
        assertEquals("17-14-0758", pickup.pickupCode)
        assertEquals(ExpressCodeType.UNKNOWN, pickup.codeType)
    }

    @Test
    fun `stored privacy number code types are dropped instead of becoming pickup codes`() {
        val parcels = parseExpressSmsJson(
            """
            [
              {"id":"old-privacy","courier":"中通","codeType":"PRIVACY_NUMBER","pickupCode":"13800000000","location":"驿站","deadline":"","receivedAt":1,"source":"SMS"},
              {"id":"old-unknown-phone","courier":"中通","shelfCode":"13900000000","location":"驿站","deadline":"","receivedAt":2,"source":"SMS"},
              {"id":"real-code","courier":"中通","codeType":"PICKUP_CODE","pickupCode":"11-1-1101","location":"驿站","deadline":"","receivedAt":3,"source":"SMS"}
            ]
            """.trimIndent(),
        )

        assertEquals(listOf("real-code"), parcels.map { it.id })
        assertEquals("11-1-1101", parcels.single().pickupCode)
    }

    @Test
    fun `merge keeps picked state and newest row while ignoring stale updates`() {
        val existing = listOf(
            parcel("a", receivedAt = 100L, picked = true, courier = "旧快递"),
            parcel("b", receivedAt = 200L, courier = "原记录B"),
        )
        val incoming = listOf(
            parcel("a", receivedAt = 150L, picked = false, courier = "新快递"),
            parcel("b", receivedAt = 50L, courier = "过期快递"),
            parcel("c", receivedAt = 300L, courier = "新记录C"),
        )

        val merged = mergeExpressSmsParcels(existing, incoming)

        assertEquals(listOf("c", "b", "a"), merged.map { it.id })
        val a = merged.first { it.id == "a" }
        assertEquals("新快递", a.courier)
        assertEquals(150L, a.receivedAt)
        assertTrue(a.picked)
        val b = merged.first { it.id == "b" }
        assertEquals("原记录B", b.courier)
        assertEquals(200L, b.receivedAt)

        val sameTime = mergeExpressSmsParcels(
            existing = listOf(parcel("d", receivedAt = 100L, picked = true, courier = "旧")),
            incoming = listOf(parcel("d", receivedAt = 100L, picked = false, courier = "同时刻新")),
        ).single()
        assertEquals("同时刻新", sameTime.courier)
        assertTrue(sameTime.picked)
    }

    @Test
    fun `merge sorts newest first and caps retained rows`() {
        val existing = (0 until 205).map { index ->
            parcel("p$index", receivedAt = index.toLong())
        }

        val merged = mergeExpressSmsParcels(existing, emptyList())

        assertEquals(EXPRESS_SMS_MAX_ITEMS, merged.size)
        assertEquals(200, merged.size)
        assertEquals("p204", merged.first().id)
        assertEquals("p5", merged.last().id)
        assertFalse(merged.any { it.id == "p4" })

        val limited = mergeExpressSmsParcels(existing.take(3), emptyList(), maxItems = 2)
        assertEquals(listOf("p2", "p1"), limited.map { it.id })
    }

    @Test
    fun `recipient suffix keeps same pickup code at same station separate`() {
        val pickupCode = "35-2-1085"
        val firstId = ExpressSmsParser.expressParcelId(
            courier = "顺丰",
            pickupCode = pickupCode,
            location = "驿站",
            recipientSuffix = "7654",
        )
        val secondId = ExpressSmsParser.expressParcelId(
            courier = "顺丰",
            pickupCode = pickupCode,
            location = "驿站",
            recipientSuffix = "8263",
        )
        val first = parcel(
            id = firstId,
            receivedAt = 100L,
            picked = true,
            pickupCode = pickupCode,
            recipientSuffix = "7654",
        )
        val second = parcel(
            id = secondId,
            receivedAt = 200L,
            pickupCode = pickupCode,
            recipientSuffix = "8263",
        )

        val merged = mergeExpressSmsParcels(listOf(first), listOf(second))

        assertEquals(listOf(secondId, firstId), merged.map { it.id })
        assertTrue(merged.first { it.id == firstId }.picked)
        assertEquals("7654", merged.first { it.id == firstId }.recipientSuffix)
        assertEquals("8263", merged.first { it.id == secondId }.recipientSuffix)
    }

    @Test
    fun `legacy row is upgraded to suffixed identity without losing picked state`() {
        val pickupCode = "35-2-1085"
        val legacyId = ExpressSmsParser.expressParcelId("顺丰", pickupCode, "驿站")
        val suffixedId = ExpressSmsParser.expressParcelId("顺丰", pickupCode, "驿站", "7654")
        val legacy = parcel(
            id = legacyId,
            receivedAt = 100L,
            picked = true,
            pickupCode = pickupCode,
        )
        val incoming = parcel(
            id = suffixedId,
            receivedAt = 200L,
            picked = false,
            pickupCode = pickupCode,
            recipientSuffix = "7654",
        )

        val merged = mergeExpressSmsParcels(listOf(legacy), listOf(incoming))

        assertEquals(listOf(suffixedId), merged.map { it.id })
        assertTrue(merged.single().picked)
        assertEquals("7654", merged.single().recipientSuffix)
        assertEquals(200L, merged.single().receivedAt)
    }

    @Test
    fun `suffixless duplicate only merges when one suffixed record matches`() {
        val pickupCode = "35-2-1085"
        val firstId = ExpressSmsParser.expressParcelId("顺丰", pickupCode, "驿站", "7654")
        val secondId = ExpressSmsParser.expressParcelId("顺丰", pickupCode, "驿站", "8263")
        val first = parcel(
            id = firstId,
            receivedAt = 100L,
            picked = true,
            pickupCode = pickupCode,
            recipientSuffix = "7654",
        )
        val suffixless = parcel(
            id = ExpressSmsParser.expressParcelId("顺丰", pickupCode, "驿站"),
            receivedAt = 200L,
            pickupCode = pickupCode,
        )

        val unique = mergeExpressSmsParcels(listOf(first), listOf(suffixless)).single()
        assertEquals(firstId, unique.id)
        assertTrue(unique.picked)
        assertEquals("7654", unique.recipientSuffix)
        assertEquals(200L, unique.receivedAt)

        val ambiguous = mergeExpressSmsParcels(
            listOf(
                first,
                parcel(
                    id = secondId,
                    receivedAt = 150L,
                    pickupCode = pickupCode,
                    recipientSuffix = "8263",
                ),
            ),
            listOf(suffixless),
        )
        assertEquals(3, ambiguous.size)
    }

    @Test
    fun `picked state survives duplicate rows same timestamp and incoming picked flag`() {
        val duplicateRows = mergeExpressSmsParcels(
            existing = listOf(
                parcel("dup", receivedAt = 100L, picked = true, courier = "旧"),
                parcel("dup", receivedAt = 90L, picked = false, courier = "更旧"),
            ),
            incoming = listOf(
                parcel("dup", receivedAt = 100L, picked = false, courier = "新"),
            ),
        ).single()
        assertEquals("新", duplicateRows.courier)
        assertTrue(duplicateRows.picked)

        val incomingPicked = mergeExpressSmsParcels(
            existing = listOf(parcel("x", receivedAt = 100L, picked = false)),
            incoming = listOf(parcel("x", receivedAt = 200L, picked = true)),
        ).single()
        assertTrue(incomingPicked.picked)

        val otherSource = mergeExpressSmsParcels(
            existing = listOf(parcel("x", receivedAt = 100L).copy(source = "SMS")),
            incoming = listOf(parcel("x", receivedAt = 100L).copy(source = "通知")),
        ).single()
        assertEquals("通知", otherSource.source)
        assertEquals(
            1,
            mergeExpressSmsParcels(listOf(parcel("x", 100L)), listOf(parcel("x", 100L))).size,
        )
    }

    @Test
    fun `recipient suffix is encoded and legacy json defaults to empty`() {
        val withSuffix = parcel("x", receivedAt = 100L, recipientSuffix = "7654")
        val roundTrip = parseExpressSmsJson(encodeExpressSmsJson(listOf(withSuffix))).single()
        assertEquals("7654", roundTrip.recipientSuffix)

        val legacy = parseExpressSmsJson(
            """[{"id":"old","courier":"顺丰","pickupCode":"A-1","location":"驿站","deadline":"","receivedAt":1,"source":"SMS"}]"""
        ).single()
        assertEquals("", legacy.recipientSuffix)
    }

    @Test
    fun `new template is marked for confirmation until a trusted record exists`() {
        val first = parcel(
            "p1",
            receivedAt = 100L,
            templateType = "template-a",
        )
        val firstBatch = mergeExpressSmsParcels(emptyList(), listOf(first))
        assertTrue(firstBatch.single().needsConfirmation)

        val duplicateIncoming = parcel(
            "p1",
            receivedAt = 200L,
            templateType = "template-a",
        )
        val duplicate = mergeExpressSmsParcels(firstBatch, listOf(duplicateIncoming)).single()
        assertTrue(duplicate.needsConfirmation)
        assertEquals("template-a", duplicate.templateType)

        val trusted = firstBatch.map { it.copy(needsConfirmation = false) }
        val nextSameTemplate = mergeExpressSmsParcels(
            trusted,
            listOf(parcel("p2", receivedAt = 300L, templateType = "template-a")),
        ).first { it.id == "p2" }
        assertFalse(nextSameTemplate.needsConfirmation)

        val twoNewInOneBatch = mergeExpressSmsParcels(
            emptyList(),
            listOf(
                parcel("n1", receivedAt = 100L, templateType = "template-new"),
                parcel("n2", receivedAt = 200L, templateType = "template-new"),
            ),
        )
        assertTrue(twoNewInOneBatch.all { it.needsConfirmation })
    }

    @Test
    fun `confirmation and template type round trip through json`() {
        val pending = parcel("pending", receivedAt = 100L, needsConfirmation = true)
        val trusted = parcel(
            "trusted",
            receivedAt = 200L,
            needsConfirmation = false,
            templateType = "template-a",
        )

        val roundTrip = parseExpressSmsJson(encodeExpressSmsJson(listOf(pending, trusted)))
        assertTrue(roundTrip.first { it.id == "pending" }.needsConfirmation)
        assertEquals("", roundTrip.first { it.id == "pending" }.templateType)
        assertFalse(roundTrip.first { it.id == "trusted" }.needsConfirmation)
        assertEquals("template-a", roundTrip.first { it.id == "trusted" }.templateType)

        val legacy = parseExpressSmsJson(
            """[{"id":"old","courier":"顺丰","pickupCode":"A-1","location":"驿站","deadline":"","receivedAt":1,"source":"SMS"}]"""
        ).single()
        assertFalse(legacy.needsConfirmation)
        assertEquals("", legacy.templateType)
    }

    private fun parcel(
        id: String,
        receivedAt: Long,
        picked: Boolean = false,
        courier: String = "顺丰",
        pickupCode: String = "架-$id",
        codeType: ExpressCodeType = ExpressCodeType.SHELF_CODE,
        recipientSuffix: String = "",
        templateType: String = "",
        needsConfirmation: Boolean = false,
        shelfCode: String = if (codeType == ExpressCodeType.SHELF_CODE) pickupCode else "",
    ) = ExpressParcel(
        id = id,
        courier = courier,
        pickupCode = pickupCode,
        shelfCode = shelfCode,
        location = "驿站",
        deadline = "20:00",
        receivedAt = receivedAt,
        source = "SMS",
        picked = picked,
        codeType = codeType,
        recipientSuffix = recipientSuffix,
        templateType = templateType,
        needsConfirmation = needsConfirmation,
    )
}
