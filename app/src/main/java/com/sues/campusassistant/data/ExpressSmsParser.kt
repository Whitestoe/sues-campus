package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressEntityStatus
import java.security.MessageDigest

object ExpressSmsParser {
    private const val MAX_LOCATION_LENGTH = 60
    private const val CODE_TOKEN = """[A-Za-z0-9]+(?:-[A-Za-z0-9]+){0,3}"""
    private const val CODE_SEPARATOR = """(?:\s*[、,，/；;]\s*|\s*(?:和|及|与)\s*)"""
    // “1、11-1-1001；2、11-1-1002”中的序号不是取件码。
    private const val CODE_ITEM_PREFIX = """(?:\d{1,2}\s*[.、)）]\s*)?"""
    private const val CODE_LIST =
        """$CODE_ITEM_PREFIX$CODE_TOKEN(?:$CODE_SEPARATOR$CODE_ITEM_PREFIX$CODE_TOKEN)*"""
    private val codeTokenPattern = Regex("""(?:$CODE_ITEM_PREFIX)($CODE_TOKEN)""")
    private data class PickupCodeRule(
        val pattern: Regex,
        val type: ExpressCodeType,
    )
    private data class DetectedCode(
        val value: String,
        val type: ExpressCodeType,
        val start: Int,
    )
    private data class CodeGroup(
        val primary: DetectedCode,
        val shelf: DetectedCode?,
    )

    private val codeRules = listOf(
        PickupCodeRule(
            Regex(
                """(?:请凭|凭)\s*(?:取(?:件|货)(?:码|号)\s*[:：]?)?\s*($CODE_TOKEN)\s*(?:至[^，。；;]{0,12})?\s*(?:到|前往|领取|取件|自取)""",
                RegexOption.IGNORE_CASE,
            ),
            ExpressCodeType.SHELF_CODE,
        ),
        PickupCodeRule(
            Regex(
                """取(?:件|货)(?:码|号)\s*[:：]?\s*(?:$CODE_ITEM_PREFIX)($CODE_TOKEN)""",
                RegexOption.IGNORE_CASE,
            ),
            ExpressCodeType.PICKUP_CODE,
        ),
        PickupCodeRule(
            Regex(
                """(?:货架(?:号|码)?)\s*[:：]?\s*(?:$CODE_ITEM_PREFIX)($CODE_TOKEN)""",
                RegexOption.IGNORE_CASE,
            ),
            ExpressCodeType.SHELF_CODE,
        ),
        // 部分驿站用“凭隐私号<数字>取件”代替传统货架码。
        // 只接受紧跟取件动作的 6–15 位数字，避免把运单号、验证码误当成取件码。
        PickupCodeRule(
            Regex(
                """(?:请)?凭\s*隐私号\s*[:：]?\s*(\d{6,15})\s*(?=到|前往|领取|取件|自取)""",
                RegexOption.IGNORE_CASE,
            ),
            ExpressCodeType.PRIVACY_NUMBER,
        ),
    )
    // 同一个取件指令后面跟多个取件码，例如“取件码：11-1-1001、11-1-1002”。
    private val pickupCodeListPattern = Regex(
        """取(?:件|货)(?:码|号)\s*(?:分别)?\s*(?:为|是)?\s*[:：]?\s*($CODE_LIST)""",
        RegexOption.IGNORE_CASE,
    )
    private val shelfCodeListPattern = Regex(
        """货架(?:号|码)?\s*(?:分别)?\s*(?:为|是)?\s*[:：]?\s*($CODE_LIST)""",
        RegexOption.IGNORE_CASE,
    )
    // “请凭11-1-1001、11-1-1002取件”以及带“取件码/隐私号”前缀的同类写法。
    private val pickupContextListPattern = Regex(
        """(?:请)?凭\s*(?:((?:取(?:件|货)(?:码|号))|隐私号|货架(?:号|码)?)\s*[:：]?\s*)?($CODE_LIST)\s*(?=到|前往|领取|取件|自取)""",
        RegexOption.IGNORE_CASE,
    )
    private val sourcePattern = Regex("""【([^】]+)】""")
    private val deadlinePattern = Regex("""请(?:于|在)\s*(\d{1,2}:\d{2})\s*前""")
    private val arrivalLocationPattern = Regex(
        """(?:已到达|已到(?!账)|已放至|已放到|已存放至|已存放于|已送到|已送至|已上架|已入库)\s*(?:代收点)?\s*(.+?)(?=，|,|。|\.|；|;|！|!|请于|请凭|凭|取件码|取货码|取件号|货架号|货架码|隐私号|取(?:件|货)(?!(?:点|站|处|中心|码|号|柜))|领取|自取|地址|查询|联系|\d{10,}|\z)"""
    )
    private val collectionLocationPattern = Regex(
        """代收\s*[-—:：]\s*(.+?)(?=，|,|。|\.|；|;|！|!|取(?:件|货)(?!(?:点|站|处|中心|码|号|柜))|领取|自取|货架|查询|联系|\d{10,}|\z)"""
    )
    private val destinationLocationPattern = Regex(
        """(?:请)?凭\s*(?:取(?:件|货)(?:码|号)\s*[:：]?)?\s*$CODE_LIST\s*(?:到|至|前往)\s*(.+?)(?=取(?:件|货)(?!(?:点|站|处|中心|码|号|柜))|领取|自取|，|,|。|\.|；|;|！|!|请于|凭|取件码|取货码|取件号|货架号|货架码|隐私号|地址|\z)""",
        RegexOption.IGNORE_CASE,
    )
    private val negativeMessagePattern = Regex(
        """验证码|借款|贷款|额度|退订|积分|兑换|礼品|签收|派送中|派件中|运输途中|送货上门|退回|退款|取消|作废|退货|到账|账户|银行卡|优惠|营销"""
    )
    // 强快递锚点：用于未知取件点的准入判断；“货架/取件码/代收点/取件点”不算。
    private val strongCourierAnchorPattern = Regex(
        """快递|快件|包裹|物流|快运|速运|速递|承运|运单|驿站|快递柜|快递站|快递点|快递中心|快递员"""
    )
    // 非快递服务明确出现时，只有“包裹”还不够，必须出现物流/驿站等更强的证据。
    private val nonParcelOverridePattern = Regex(
        """快递|快件|物流|快运|速运|速递|承运|运单|驿站|快递柜|快递站|快递点|快递中心|快递员"""
    )
    // 仅作为“明确生活服务词”情况下的安全保护，不参与正常快递短信的识别。
    private val nonParcelServicePattern = Regex(
        """外卖|餐品|餐食|取餐|洗衣|干洗|洗护|洗鞋|衣物|衣服|图书|借阅|药品|药房|药店|取药|挂号|就诊|病历|体检|行李寄存|寄存行李|维修|家政|保洁|酒店|民宿|门票|电影票|演出票|车票|机票|登机|值机"""
    )
    // 到站/上架或取件动作；“取件码/取件号/货架号”等凭证标签本身不算动作。
    private val pickupActionPattern = Regex(
        """取(?:件|货)(?![码号])|领取|自取|已到(?!账)|已放至|已放到|已存放|已送到|已送至|已上架|已入库"""
    )
    private val genericLocationValues = setOf(
        "指定地点",
        "指定位置",
        "驿站",
        "取件点",
        "快递柜",
        "代收点",
        "门店",
        "营业网点",
        "配送站",
        "仓库",
        "小区门口",
    )
    private val longDigitPattern = Regex("""\d{10,}""")
    private val pickupNumberLabelPattern = Regex("""取(?:件|货)(?:码|号)""")
    private val pickupLabelPattern = Regex("""取(?:件|货)(?:码|号)|货架(?:码|号)?|隐私号""")
    private val recipientSuffixPattern = Regex(
        """(?:(?<!运单)(?<!快递)尾号|手机号后[四4]位|手机尾号|收件人尾号)\s*[:：]?\s*(\d{4})(?!\d)"""
    )
    private val urlPattern = Regex(
        """(?:https?://|www\.|[A-Za-z0-9-]+\.(?:com|cn|net)(?:/|\z))""",
        RegexOption.IGNORE_CASE,
    )

    /** 兼容只需要单条结果的旧调用方；多包裹短信请使用 [parseAll]。 */
    fun parse(body: String, receivedAt: Long): ExpressParcel? =
        parseAll(body, receivedAt).firstOrNull()

    fun parseAll(body: String, receivedAt: Long): List<ExpressParcel> =
        parseAll(body, receivedAt, ExpressKnownEntities())

    fun parseAll(
        body: String,
        receivedAt: Long,
        known: ExpressKnownEntities,
    ): List<ExpressParcel> {
        val normalized = body
            .replace('\u3000', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (normalized.isBlank()) return emptyList()
        if (
            nonParcelServicePattern.containsMatchIn(normalized) &&
            !nonParcelOverridePattern.containsMatchIn(normalized)
        ) {
            return emptyList()
        }
        if (negativeMessagePattern.containsMatchIn(normalized)) return emptyList()
        val source = sourcePattern.find(normalized)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()
        val courierEntity = ExpressEntityLinker.linkCarrier(source, normalized, known)
        val deadline = deadlinePattern.find(normalized)?.groupValues?.getOrNull(1).orEmpty()
        val recipientSuffix = recipientSuffixPattern.find(normalized)
            ?.groupValues?.getOrNull(1).orEmpty()
        val templateType = expressTemplateType(normalized)
        val detectedCodes = LinkedHashMap<String, DetectedCode>()

        fun addCode(value: String, type: ExpressCodeType, start: Int, validate: Boolean) {
            if (value.isBlank()) return
            if (validate && !isPlausibleListToken(value, type)) return
            val key = value.lowercase()
            val previous = detectedCodes[key]
            if (previous == null || codeTypePriority(type) > codeTypePriority(previous.type)) {
                detectedCodes[key] = DetectedCode(
                    value = value,
                    type = type,
                    start = previous?.start ?: start,
                )
            }
        }

        fun addCodeList(listText: String, offset: Int, type: ExpressCodeType) {
            codeTokenPattern.findAll(listText).forEach { match ->
                val value = match.groupValues[1]
                addCode(value, type, offset + match.groups[1]!!.range.first, validate = true)
            }
        }

        pickupCodeListPattern.findAll(normalized).forEach { match ->
            val group = match.groups[1] ?: return@forEach
            addCodeList(group.value, group.range.first, ExpressCodeType.PICKUP_CODE)
        }
        shelfCodeListPattern.findAll(normalized).forEach { match ->
            val group = match.groups[1] ?: return@forEach
            addCodeList(group.value, group.range.first, ExpressCodeType.SHELF_CODE)
        }
        pickupContextListPattern.findAll(normalized).forEach { match ->
            val keyword = match.groups[1]?.value.orEmpty()
            val type = when {
                keyword == "隐私号" -> ExpressCodeType.PRIVACY_NUMBER
                keyword.startsWith("货架") -> ExpressCodeType.SHELF_CODE
                keyword.startsWith("取") -> ExpressCodeType.PICKUP_CODE
                else -> ExpressCodeType.SHELF_CODE
            }
            val group = match.groups[2] ?: return@forEach
            addCodeList(group.value, group.range.first, type)
        }
        for (rule in codeRules) {
            rule.pattern.findAll(normalized).forEach { match ->
                val value = match.groupValues.getOrNull(1).orEmpty()
                val type = if (
                    rule.type == ExpressCodeType.SHELF_CODE &&
                    pickupNumberLabelPattern.containsMatchIn(match.value)
                ) {
                    ExpressCodeType.PICKUP_CODE
                } else {
                    rule.type
                }
                val group = match.groups[1]
                addCode(value, type, group?.range?.first ?: match.range.first, validate = false)
            }
        }

        val locationEntity = extractLocation(normalized, detectedCodes.values, known)
        val location = locationEntity?.value.orEmpty()
        val locationStatus = locationEntity?.status ?: ExpressEntityStatus.UNKNOWN
        val courier = courierEntity.value
        val courierStatus = courierEntity.status
        val knownLocation = locationStatus == ExpressEntityStatus.KNOWN
        val hasStrongCourierAnchor =
            strongCourierAnchorPattern.containsMatchIn(normalized) ||
                courierStatus == ExpressEntityStatus.KNOWN
        val hasPickupAction = pickupActionPattern.containsMatchIn(normalized)
        // 三档准入：已内置/用户确认过的校内地点直接信任；未知地点必须由短信正文
        // 提供校内线索后进入待确认；没有任何校内线索的未知地点不进入取件列表。
        val hasCampusEvidence = ExpressSchoolAliases.matches(normalized)
        val acceptedPickup = detectedCodes.isNotEmpty() &&
            locationEntity != null &&
            (
                knownLocation ||
                    (
                        hasCampusEvidence &&
                            hasStrongCourierAnchor &&
                            hasPickupAction
                        )
                )

        if (acceptedPickup) {
            return groupCredentials(detectedCodes.values).map { group ->
                val primary = group.primary
                ExpressParcel(
                    id = expressParcelId(courier, primary.value, location, recipientSuffix),
                    courier = courier,
                    pickupCode = primary.value,
                    codeType = primary.type,
                    location = location,
                    deadline = deadline,
                    receivedAt = receivedAt,
                    source = source,
                    recipientSuffix = recipientSuffix,
                    templateType = templateType,
                    needsConfirmation = !knownLocation || primary.type == ExpressCodeType.UNKNOWN,
                    courierStatus = courierStatus,
                    locationStatus = locationStatus,
                    shelfCode = group.shelf?.value.orEmpty(),
                )
            }
        }
        return emptyList()
    }

    /**
     * 一条短信同时只出现一个货架号和一个主取件凭证时，把它们合并成同一包裹。
     * 多个码无法可靠配对时保留逐码记录，宁可少合并也不猜测归属。
     */
    private fun groupCredentials(codes: Collection<DetectedCode>): List<CodeGroup> {
        val sorted = codes.sortedBy { it.start }
        val shelves = sorted.filter { it.type == ExpressCodeType.SHELF_CODE }
        val primaryCredentials = sorted.filter { it.type != ExpressCodeType.SHELF_CODE }
        if (shelves.size == 1 && primaryCredentials.size == 1) {
            return listOf(CodeGroup(primary = primaryCredentials.single(), shelf = shelves.single()))
        }
        return sorted.map { code ->
            CodeGroup(
                primary = code,
                shelf = code.takeIf { it.type == ExpressCodeType.SHELF_CODE },
            )
        }
    }

    private fun codeTypePriority(type: ExpressCodeType): Int = when (type) {
        ExpressCodeType.PRIVACY_NUMBER -> 3
        ExpressCodeType.PICKUP_CODE -> 2
        ExpressCodeType.SHELF_CODE -> 1
        ExpressCodeType.UNKNOWN -> 0
    }

    private fun isPlausibleListToken(value: String, type: ExpressCodeType): Boolean {
        if (type == ExpressCodeType.PRIVACY_NUMBER) {
            return value.length in 6..15 && value.all(Char::isDigit)
        }
        if (value.length < 3 || value.none(Char::isDigit)) return false
        // 手机号、运单号通常有 10 位以上纯数字；取件码/货架码多为 3–8 位纯数字或带字母/连字符。
        return !value.all(Char::isDigit) || value.length <= 8
    }

    private fun validLocation(raw: String, detectedCodes: Collection<DetectedCode>): String? {
        val value = raw.trim().trim('，', ',', '。', '.', '；', ';', '：', ':', ' ', '\t')
        if (value.length !in 2..MAX_LOCATION_LENGTH) return null
        if (value.any { it == '\n' || it == '\r' }) return null
        if (longDigitPattern.containsMatchIn(value)) return null
        if (pickupLabelPattern.containsMatchIn(value)) return null
        if (urlPattern.containsMatchIn(value)) return null
        if (detectedCodes.any { value.contains(it.value, ignoreCase = true) }) return null
        return value
    }

    private fun extractLocation(
        normalized: String,
        detectedCodes: Collection<DetectedCode>,
        known: ExpressKnownEntities,
    ): LinkedExpressEntity? {
        val candidates = sequenceOf(
            arrivalLocationPattern,
            collectionLocationPattern,
            destinationLocationPattern,
        ).mapNotNull { it.find(normalized)?.groupValues?.getOrNull(1) }
        var newLocation: LinkedExpressEntity? = null
        for (raw in candidates) {
            val value = validLocation(raw, detectedCodes) ?: continue
            if (isNonPickupLocation(value)) continue
            val linked = ExpressEntityLinker.linkLocation(value, known) ?: continue
            if (linked.status == ExpressEntityStatus.KNOWN) return linked
            if (newLocation == null) newLocation = linked
        }
        // 没有“已到/凭码到”等固定句式时，直接按已确认地点名称做最长匹配。
        return ExpressEntityLinker.knownLocationInText(normalized, known) ?: newLocation
    }

    private fun isNonPickupLocation(value: String): Boolean {
        if (value in genericLocationValues) return true
        if (Regex("""(?:转运中心|分拨中心|集散中心|配送站|营业网点)$""").containsMatchIn(value)) {
            return true
        }
        // “3号窗口”是取件窗口，不是可独立定位的驿站。
        return Regex("""^\d+号窗口$""").matches(value)
    }

    internal fun expressParcelId(
        courier: String,
        pickupCode: String,
        location: String,
        recipientSuffix: String = "",
    ): String {
        val identity = buildList {
            add(courier)
            add(pickupCode)
            add(location)
            if (recipientSuffix.isNotBlank()) add("recipient:${recipientSuffix.trim()}")
        }.joinToString("|").lowercase()
        return sha256(identity)
    }

    /**
     * 只按短信结构和可变字段分组：数字全部归一成 `#`，压缩空白后取哈希。
     * 模板类型只用于识别未知模板并请求用户确认，不参与解析或规则修改。
     */
    internal fun expressTemplateType(message: String): String {
        val skeleton = message
            .replace(Regex("""\d"""), "#")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return "T-" + sha256("express-template|$skeleton").take(12)
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
