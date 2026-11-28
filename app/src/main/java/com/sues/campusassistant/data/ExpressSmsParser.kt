package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressParcel
import java.security.MessageDigest

object ExpressSmsParser {
    private val pickupCodePatterns = listOf(
        Regex(
            """(?:请凭|凭)\s*(?:取件码\s*[:：]?)?\s*([A-Za-z0-9]+(?:-[A-Za-z0-9]+){1,3})\s*(?:到|取件)""",
            RegexOption.IGNORE_CASE,
        ),
        Regex(
            """取件码\s*[:：]?\s*([A-Za-z0-9]+(?:-[A-Za-z0-9]+){1,3})""",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val schoolMarkers = listOf(
        "工程大",
        "工技大",
        "工程技术大学",
        "龙腾路333号",
        "登灵超市",
    )
    private val pickupMarkers = listOf("取件", "已到", "待取")
    private val sourcePattern = Regex("""【([^】]+)】""")
    private val deadlinePattern = Regex("""请于\s*(\d{1,2}:\d{2})\s*前""")
    private val arrivalLocationPattern = Regex(
        """已到(?:代收点)?\s*(.+?)(?=，|,|。|请于|请凭)"""
    )
    private val destinationLocationPattern = Regex(
        """凭[A-Za-z0-9-]+\s*到\s*(.+?)(?=取件|，|,|。|地址)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(body: String, receivedAt: Long): ExpressParcel? {
        val normalized = body
            .replace('\u3000', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (schoolMarkers.none(normalized::contains)) return null
        if (pickupMarkers.none(normalized::contains)) return null
        val pickupCode = pickupCodePatterns.firstNotNullOfOrNull { pattern ->
            pattern.find(normalized)?.groupValues?.getOrNull(1)
        } ?: return null
        val location = sequenceOf(arrivalLocationPattern, destinationLocationPattern)
            .mapNotNull { it.find(normalized)?.groupValues?.getOrNull(1)?.trim() }
            .firstOrNull { it.isNotBlank() }
            ?: return null
        val courier = detectCourier(normalized)
        val source = sourcePattern.find(normalized)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()
        val identity = listOf(courier, pickupCode, location)
            .joinToString("|")
            .lowercase()
        return ExpressParcel(
            id = sha256(identity),
            courier = courier,
            pickupCode = pickupCode,
            location = location,
            deadline = deadlinePattern.find(normalized)?.groupValues?.getOrNull(1).orEmpty(),
            receivedAt = receivedAt,
            source = source,
        )
    }

    private fun detectCourier(body: String): String {
        val brands = listOf(
            "顺丰速运" to listOf("顺丰速运", "顺丰"),
            "申通快递" to listOf("申通快递", "申通"),
            "中通快递" to listOf("中通快递", "中通"),
            "韵达快递" to listOf("韵达快递", "韵达"),
            "圆通速递" to listOf("圆通速递", "圆通"),
            "极兔速递" to listOf("极兔速递", "极兔"),
            "中国邮政" to listOf("中国邮政", "邮政", "EMS"),
            "京东物流" to listOf("京东物流", "京东快递"),
        )
        return brands.firstOrNull { (_, aliases) ->
            aliases.any { body.contains(it, ignoreCase = true) }
        }?.first ?: if (body.contains("菜鸟")) "菜鸟驿站" else "未知快递"
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
