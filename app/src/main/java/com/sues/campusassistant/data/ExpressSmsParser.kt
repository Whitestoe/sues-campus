package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressParcel
import java.security.MessageDigest

object ExpressSmsParser {
    /**
     * 校内快递点名称。导入查询和正文校验共用同一份列表，避免新增校区/驿站后
     * SQL 已经读出、解析层却仍把短信当成校外通知丢掉。
     * 注：京东“北门快递站”等模板不含“工程大/工技大”，因此必须保留快递点别名。
     */
    internal val schoolMarkers = listOf(
        "工程大",
        "工程学院",
        "工技大",
        "工程技术大学",
        "龙腾路333号",
        "登灵超市",
        "北门快递",
        "北门京东快递",
        "三期十一号楼",
        "学生11号楼",
    )
    private const val CODE_TOKEN = """[A-Za-z0-9]+(?:-[A-Za-z0-9]+){0,3}"""
    private val shelfCodePatterns = listOf(
        Regex(
            """(?:请凭|凭)\s*(?:取件码\s*[:：]?|取货码\s*[:：]?)?\s*($CODE_TOKEN)\s*(?:到|前往|领取|取件|自取)""",
            RegexOption.IGNORE_CASE,
        ),
        Regex(
            """取(?:件|货)码\s*[:：]?\s*($CODE_TOKEN)""",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val pickupMarkers = listOf("取件", "已到", "待取")
    private val sourcePattern = Regex("""【([^】]+)】""")
    private val deadlinePattern = Regex("""请于\s*(\d{1,2}:\d{2})\s*前""")
    private val arrivalLocationPattern = Regex(
        """已到(?:代收点)?\s*(.+?)(?=，|,|。|\.|请于|请凭|\z)"""
    )
    private val destinationLocationPattern = Regex(
        """(?:请)?凭\s*(?:取件码\s*[:：]?|取货码\s*[:：]?)?\s*$CODE_TOKEN\s*到\s*(.+?)(?=取件|，|,|。|\.|地址|\z)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(body: String, receivedAt: Long): ExpressParcel? {
        val normalized = body
            .replace('\u3000', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (schoolMarkers.none(normalized::contains)) return null
        if (pickupMarkers.none(normalized::contains)) return null
        val shelfCode = shelfCodePatterns.firstNotNullOfOrNull { pattern ->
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
        val identity = listOf(courier, shelfCode, location)
            .joinToString("|")
            .lowercase()
        return ExpressParcel(
            id = sha256(identity),
            courier = courier,
            shelfCode = shelfCode,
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
