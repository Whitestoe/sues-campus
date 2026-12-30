package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressEntityStatus
import java.text.Normalizer
import kotlin.math.abs

/** 用户确认过的新公司/新地点会写入加密存储，并在后续解析中作为已知实体使用。 */
data class ExpressKnownEntities(
    val carriers: Set<String> = emptySet(),
    val locations: Set<String> = emptySet(),
)

internal data class LinkedExpressEntity(
    val value: String,
    val status: ExpressEntityStatus,
)

internal object ExpressEntityLinker {
    private val seedCarrierAliases: List<Pair<String, List<String>>> = listOf(
        "顺丰速运" to listOf("顺丰速运", "顺丰"),
        "申通快递" to listOf("申通快递", "申通"),
        "中通快递" to listOf("中通快递", "中通"),
        "韵达快递" to listOf("韵达快递", "韵达"),
        "圆通速递" to listOf("圆通速递", "圆通"),
        "极兔速递" to listOf("极兔速递", "极兔"),
        "中国邮政" to listOf("中国邮政", "邮政", "EMS"),
        "京东物流" to listOf("京东物流", "京东快递"),
    )

    /** 这些是驿站/柜机平台名，不能直接当成快递承运商。 */
    private val platformNames = setOf(
        "菜鸟驿站",
        "菜鸟",
        "取件通知",
        "妈妈驿站",
        "递管家",
        "全递达",
        "丰巢",
        "兔喜生活",
        "快宝驿站",
        "京东",
        "驿站",
        "快递驿站",
        "通知",
    )

    private val carrierSuffixPattern = Regex("""(?:快递|速运|物流|速递|快运)$""")
    private val declaredCarrierPattern = Regex(
        """^([\p{IsHan}A-Za-z]{2,10}?(?:快递|速运|物流|速递|快运))"""
    )
    private val carrierCuePattern = Regex(
        """(?:您的|您有|有\s*[一1]?\s*[个件票]?\s*|查询\s*|关于\s*)\s*([^，,。.;；:：\s]{1,20})"""
    )

    private val seedLocations = listOf(
        "松江工技大北门快递服务中心",
        "工程学院北门快递中心",
        "工程大学北门快递中心",
        "工技大三期学生11号楼快递中心",
        "菜鸟驿站工技大三期菜鸟登灵超市旁沿河",
        "工技大三期登灵超市旁菜鸟驿站",
        "工技大三期菜鸟驿站",
        "工程大三期十一号楼顺丰站点",
        "工程大北门快递中心",
        "工程大北门快递服务中心",
    )

    private val entityNoisePattern = Regex("""[\s，,。.;；:：、（）()【】\[\]·—\-_/]+""")
    private val discriminatorPattern = Regex(
        """\d+|[一二三四五六七八九十]+(?:期|号楼|号|门|栋|幢|单元)|[东南西北中](?:门|区|苑|广场)"""
    )

    fun linkCarrier(
        source: String,
        body: String,
        known: ExpressKnownEntities,
    ): LinkedExpressEntity {
        val learned = sanitize(known.carriers, maxLength = 30)
        val sourceText = source.trim()
        if (sourceText.isNotBlank()) {
            knownCarrierInText(sourceText, learned)?.let {
                return LinkedExpressEntity(it, ExpressEntityStatus.KNOWN)
            }
            if (isNewCarrierName(sourceText)) {
                return LinkedExpressEntity(sourceText, ExpressEntityStatus.NEW)
            }
        }

        val contextGroups = carrierCuePattern.findAll(body)
            .map { it.groupValues[1] }
            .toList()
        contextGroups.forEach { group ->
            knownCarrierInText(group, learned)?.let {
                return LinkedExpressEntity(it, ExpressEntityStatus.KNOWN)
            }
        }
        contextGroups.forEach { group ->
            val candidate = declaredCarrierPattern.find(group)?.groupValues?.getOrNull(1)
            if (candidate != null && isNewCarrierName(candidate)) {
                return LinkedExpressEntity(candidate, ExpressEntityStatus.NEW)
            }
        }
        return LinkedExpressEntity("未知快递", ExpressEntityStatus.UNKNOWN)
    }

    fun linkLocation(
        raw: String,
        known: ExpressKnownEntities,
    ): LinkedExpressEntity? {
        val value = cleanLocation(raw) ?: return null
        val normalized = normalizeEntity(value)
        if (normalized.isEmpty()) return null
        val candidates = (seedLocations + sanitize(known.locations, maxLength = 80))
            .distinctBy(::normalizeEntity)
        candidates.firstOrNull { normalizeEntity(it) == normalized }?.let {
            return LinkedExpressEntity(it, ExpressEntityStatus.KNOWN)
        }

        val discriminators = discriminators(normalized)
        val eligible = candidates.mapNotNull { candidate ->
            val other = normalizeEntity(candidate)
            if (discriminators(other) != discriminators) return@mapNotNull null
            val score = similarity(normalized, other)
            val containment = normalized.contains(other) || other.contains(normalized)
            val lengthDelta = abs(normalized.length - other.length)
            val accepted = score >= 0.82 || (containment && lengthDelta <= 4)
            if (accepted) candidate to score else null
        }
        if (eligible.isEmpty()) {
            return LinkedExpressEntity(value, ExpressEntityStatus.NEW)
        }
        val bestScore = eligible.maxOf { it.second }
        val best = eligible.filter { it.second >= bestScore - 0.015 }
        val distinctBest = best.map { normalizeEntity(it.first) }.distinct()
        return if (distinctBest.size == 1) {
            LinkedExpressEntity(best.first().first, ExpressEntityStatus.KNOWN)
        } else {
            // 多个候选同样接近时不猜，宁可保留原文并请求确认。
            LinkedExpressEntity(value, ExpressEntityStatus.NEW)
        }
    }

    /**
     * 有些短信没有“已到/凭码到”等句式，只在正文里写了固定取件点名称。
     * 已确认地点是强先验，这类短信仍应能直接命中 K，因此需要按已知地点做一次
     * 最长的文本包含匹配。至少匹配 4 个字符，避免“驿站”这类泛称误命中。
     */
    fun knownLocationInText(
        text: String,
        known: ExpressKnownEntities,
    ): LinkedExpressEntity? {
        val normalizedText = normalizeEntity(text)
        if (normalizedText.length < 4) return null
        val candidates = (seedLocations + sanitize(known.locations, maxLength = 80))
            .distinctBy(::normalizeEntity)
            .sortedByDescending { normalizeEntity(it).length }
        val match = candidates.firstOrNull { candidate ->
            val normalized = normalizeEntity(candidate)
            normalized.length >= 4 && normalizedText.contains(normalized)
        } ?: return null
        return LinkedExpressEntity(match, ExpressEntityStatus.KNOWN)
    }

    internal fun sanitize(values: Set<String>, maxLength: Int): List<String> =
        values.asSequence()
            .map(String::trim)
            .filter { it.isNotBlank() && it.length <= maxLength }
            .distinctBy(::normalizeEntity)
            .take(300)
            .toList()

    private fun knownCarrierInText(text: String, learned: List<String>): String? {
        val normalized = normalizeEntity(text)
        learned.sortedByDescending(String::length).firstOrNull {
            normalized.contains(normalizeEntity(it))
        }?.let { return it }
        return seedCarrierAliases.firstOrNull { (_, aliases) ->
            aliases.any { normalized.contains(normalizeEntity(it)) }
        }?.first
    }

    private fun isNewCarrierName(candidate: String): Boolean {
        val value = candidate.trim()
        if (value.length !in 4..20) return false
        if (!carrierSuffixPattern.containsMatchIn(value)) return false
        if (value in platformNames) return false
        if (value.startsWith("您的") || value.startsWith("您有")) return false
        if (
            value.startsWith("包裹") ||
            value.startsWith("快件") ||
            value.startsWith("快递") ||
            value.startsWith("取件") ||
            value.startsWith("到件")
        ) {
            return false
        }
        if (value.endsWith("快递站") || value.endsWith("快递柜") || value.endsWith("快递点")) {
            return false
        }
        return true
    }

    private fun cleanLocation(raw: String): String? {
        val value = raw.trim().trim('，', ',', '。', '.', '；', ';', '：', ':', ' ', '\t')
        return value.takeIf { it.length in 2..80 }
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) return 0.0
        val left = a.windowed(2).toSet()
        val right = b.windowed(2).toSet()
        val intersection = left.count { it in right }
        return (2.0 * intersection) / (left.size + right.size)
    }

    private fun discriminators(normalized: String): Set<String> =
        discriminatorPattern.findAll(normalized).map { it.value }.toSet()

    private fun normalizeEntity(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase()
            .replace(entityNoisePattern, "")
}
