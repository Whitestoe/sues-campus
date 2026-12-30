package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressParcel
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressParcelSectionsTest {
    @Test
    fun keepsOnlyRecentAndSeparatesCompleted() {
        val now = 1_800_000_000_000L
        val day = 24L * 60 * 60 * 1000
        val parcels = listOf(
            parcel("new-pending", now - day, picked = false),
            parcel("new-completed", now - 2 * day, picked = true),
            parcel("old-pending", now - 16 * day, picked = false),
        )

        val sections = expressParcelSections(parcels, now)

        assertEquals(listOf("new-pending"), sections.pending.map(ExpressParcel::id))
        assertEquals(listOf("new-completed"), sections.completed.map(ExpressParcel::id))
        assertEquals(listOf("old-pending"), sections.history.map(ExpressParcel::id))
    }

    private fun parcel(id: String, receivedAt: Long, picked: Boolean) = ExpressParcel(
        id = id,
        courier = "顺丰速运",
        pickupCode = "11-1-1001",
        codeType = ExpressCodeType.SHELF_CODE,
        location = "工程大三期顺丰站点",
        deadline = "",
        receivedAt = receivedAt,
        source = "顺丰速运",
        picked = picked,
    )
}
