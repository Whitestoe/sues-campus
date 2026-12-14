package com.sues.campusassistant.data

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
                    shelfCode = "A-1",
                    location = "南区驿站",
                    deadline = "18:00",
                    receivedAt = 123L,
                    source = "SMS",
                    picked = true,
                )
            ),
            parcels,
        )
    }

    @Test
    fun `encoded parcels round trip including shelf code and picked flag`() {
        val parcels = listOf(
            parcel("p1", receivedAt = 100L, picked = true),
            parcel("p2", receivedAt = 200L, shelfCode = "取件码B-2"),
        )

        assertEquals(parcels, parseExpressSmsJson(encodeExpressSmsJson(parcels)))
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

    private fun parcel(
        id: String,
        receivedAt: Long,
        picked: Boolean = false,
        courier: String = "顺丰",
        shelfCode: String = "架-$id",
    ) = ExpressParcel(
        id = id,
        courier = courier,
        shelfCode = shelfCode,
        location = "驿站",
        deadline = "20:00",
        receivedAt = receivedAt,
        source = "SMS",
        picked = picked,
    )
}
