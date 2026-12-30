package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressSmsParserCorpusTest {
    private data class Sample(
        val id: String,
        val templateGroup: String,
        val isParcel: Boolean,
        val pickupCode: String?,
        val station: String?,
        val courier: String?,
        val deadline: String?,
        val body: String,
    )

    @Test
    fun `sanitized inbox corpus matches parser results`() {
        val samples = loadSamples()

        assertEquals(43, samples.size)
        assertEquals(40, samples.count { it.isParcel })
        assertEquals(3, samples.count { !it.isParcel })
        assertEquals(
            2,
            samples.count { it.isParcel && it.pickupCode.isNullOrEmpty() },
        )
        assertEquals(12, samples.map { it.templateGroup }.toSet().size)

        samples.forEachIndexed { index, sample ->
            val receivedAt = 1_800_000_000_000L + index
            val parcels = ExpressSmsParser.parseAll(sample.body, receivedAt)
            if (!sample.isParcel || sample.pickupCode.isNullOrEmpty()) {
                assertTrue(
                    "${sample.id} (${sample.templateGroup}) has no main pickup code and should be ignored: ${sample.body}",
                    parcels.isEmpty(),
                )
                return@forEachIndexed
            }

            assertEquals(
                "${sample.id} (${sample.templateGroup}) parcel count",
                1,
                parcels.size,
            )
            val parsed = parcels.single()
            assertEquals("${sample.id} pickup code", sample.pickupCode, parsed.pickupCode)
            assertTrue("${sample.id} code type", parsed.codeType != ExpressCodeType.UNKNOWN)
            assertEquals("${sample.id} station", sample.station, parsed.location)
            assertEquals("${sample.id} courier", sample.courier, parsed.courier)
            assertEquals("${sample.id} deadline", sample.deadline.orEmpty(), parsed.deadline)
            assertEquals("${sample.id} receivedAt", receivedAt, parsed.receivedAt)
        }
    }

    private fun loadSamples(): List<Sample> {
        val stream = javaClass.classLoader?.getResourceAsStream(SAMPLE_RESOURCE)
            ?: error("Missing test resource: $SAMPLE_RESOURCE")
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map { line ->
                val json = JSONObject(line)
                Sample(
                    id = json.getString("id"),
                    templateGroup = json.getString("templateGroup"),
                    isParcel = json.getBoolean("isParcel"),
                    pickupCode = json.optionalString("pickupCode"),
                    station = json.optionalString("station"),
                    courier = json.optionalString("courier"),
                    deadline = json.optionalString("deadline"),
                    body = json.getString("body"),
                )
            }.toList()
        }
    }

    private fun JSONObject.optionalString(name: String): String? =
        if (isNull(name)) null else getString(name)

    private companion object {
        const val SAMPLE_RESOURCE = "express-sms-samples.jsonl"
    }
}
