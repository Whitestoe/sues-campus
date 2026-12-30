package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressCodeType
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 合成开放域评测，不来自真实短信，也不参与训练。
 * 同时覆盖新模板、新承运商/地点、缺码短信和容易误收的负例。
 * 按当前产品策略，没有主取件凭证的短信不进入待取列表，因此
 * 旧的 incomplete 用例也应按“无结果”判定，而不是生成待确认包裹。
 */
class ExpressSmsOpenWorldBenchmarkTest {
    private data class Case(
        val id: String,
        val category: String,
        val disposition: String,
        val body: String,
        val courier: String?,
        val location: String?,
        val code: String?,
        val codeType: String?,
        val deadline: String?,
    )

    @Test
    fun `open world benchmark reports actual hit rate`() {
        val cases = loadCases()
        var exactHits = 0
        var dispositionHits = 0
        var courierHits = 0
        var locationHits = 0
        var codeHits = 0
        var positiveCount = 0
        var correctRejects = 0
        var rejectCount = 0
        val lines = mutableListOf<String>()

        cases.forEachIndexed { index, case ->
            val parcels = ExpressSmsParser.parseAll(
                body = case.body,
                receivedAt = 1_800_100_000_000L + index,
            )
            val actualDisposition = when {
                parcels.isEmpty() -> "reject"
                parcels.single().pickupCode.isBlank() -> "incomplete"
                else -> "ready"
            }
            val expectedNegative = case.disposition == "reject" || case.disposition == "incomplete"
            val expectedDisposition = if (case.disposition == "incomplete") "reject" else case.disposition
            if (actualDisposition == expectedDisposition) dispositionHits += 1
            if (expectedNegative) {
                rejectCount += 1
                if (parcels.isEmpty()) {
                    correctRejects += 1
                    exactHits += 1
                } else {
                    lines += "${case.id} expected=ignored actual=${describe(parcels)}"
                }
                return@forEachIndexed
            }

            positiveCount += 1
            val parcel = parcels.singleOrNull()
            if (parcel == null) {
                lines += "${case.id} expected=${case.disposition} actual=${describe(parcels)}"
                return@forEachIndexed
            }
            val courierOk = parcel.courier == case.courier
            val locationOk = parcel.location == case.location
            val codeOk = parcel.pickupCode == case.code
            val typeOk = parcel.codeType.name == case.codeType
            val deadlineOk = parcel.deadline == case.deadline.orEmpty()
            if (courierOk) courierHits += 1
            if (locationOk) locationHits += 1
            if (codeOk) codeHits += 1
            val exact = actualDisposition == expectedDisposition &&
                courierOk &&
                locationOk &&
                codeOk &&
                typeOk &&
                deadlineOk
            if (exact) {
                exactHits += 1
            } else {
                lines += "${case.id} expected=${case.disposition}|${case.courier}|" +
                    "${case.location}|${case.code}|${case.codeType}|${case.deadline} " +
                    "actual=${parcel.courier}|${parcel.location}|${parcel.pickupCode}|" +
                    "${parcel.codeType.name}|${parcel.deadline}"
            }
        }

        val report = buildString {
            appendLine("OPEN_WORLD_BENCHMARK total=${cases.size}")
            appendLine("OPEN_WORLD_EXACT ${exactHits}/${cases.size} = ${percent(exactHits, cases.size)}")
            appendLine(
                "OPEN_WORLD_DISPOSITION ${dispositionHits}/${cases.size} = " +
                    percent(dispositionHits, cases.size)
            )
            appendLine(
                "OPEN_WORLD_POSITIVE_FIELDS courier=${courierHits}/${positiveCount} " +
                    "location=${locationHits}/${positiveCount} " +
                    "code=${codeHits}/${positiveCount}"
            )
            appendLine(
                "OPEN_WORLD_REJECT ${correctRejects}/${rejectCount} = " +
                    percent(correctRejects, rejectCount)
            )
            lines.forEach { appendLine(it) }
        }
        println(report)
        assertTrue(
            "开放域合成评测命中率低于 90%：$exactHits/${cases.size}\n$report",
            exactHits * 100 >= cases.size * 90,
        )
    }

    private fun describe(parcels: List<com.sues.campusassistant.model.ExpressParcel>): String =
        parcels.joinToString { "${it.courier}|${it.location}|${it.pickupCode}" }
            .ifEmpty { "empty" }

    private fun percent(numerator: Int, denominator: Int): String {
        if (denominator == 0) return "0.00%"
        return BigDecimal(numerator * 100)
            .divide(BigDecimal(denominator), 2, RoundingMode.HALF_UP)
            .toPlainString() + "%"
    }

    private fun loadCases(): List<Case> {
        val stream = javaClass.classLoader?.getResourceAsStream(CASE_RESOURCE)
            ?: error("Missing test resource: $CASE_RESOURCE")
        return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map { line ->
                val json = JSONObject(line)
                Case(
                    id = json.getString("id"),
                    category = json.getString("category"),
                    disposition = json.getString("disposition"),
                    body = json.getString("body"),
                    courier = json.optionalString("courier"),
                    location = json.optionalString("location"),
                    code = json.optionalString("code"),
                    codeType = json.optionalString("codeType"),
                    deadline = json.optionalString("deadline"),
                )
            }.toList()
        }
    }

    private fun JSONObject.optionalString(name: String): String? =
        if (isNull(name)) null else getString(name)

    private companion object {
        const val CASE_RESOURCE = "express-sms-open-world-cases.jsonl"
    }
}
