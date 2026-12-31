package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.sues.campusassistant.model.ExpressCodeType
import com.sues.campusassistant.model.ExpressEntityStatus
import com.sues.campusassistant.model.ExpressIntent
import com.sues.campusassistant.model.ExpressParcel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object ExpressFeatureStore {
    private const val PREFS = "express-sms"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_ENABLED, false)

    fun writeEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun clear(context: Context) {
        preferences(context).edit().clear().apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

internal sealed interface ExpressSmsReadResult {
    data class Success(
        val parcels: List<ExpressParcel>,
        val knownEntities: ExpressKnownEntities = ExpressKnownEntities(),
    ) : ExpressSmsReadResult
    data class Failure(val cause: Throwable) : ExpressSmsReadResult
}

internal data class ExpressSmsStoredData(
    val parcels: List<ExpressParcel>,
    val knownEntities: ExpressKnownEntities = ExpressKnownEntities(),
)

internal const val EXPRESS_SMS_MAX_ITEMS = 200

/** 早期测试版曾保存过纠错反馈样本，现已取消纠错；启动与清空数据时删除遗留文件。 */
internal fun clearLegacyExpressFeedback(context: Context) {
    runCatching {
        AtomicFile(File(context.noBackupFilesDir, "express-feedback.bin")).delete()
    }
}

private val LEGACY_PRIVACY_NUMBER = Regex("""^1\d{10}$""")
private const val LEGACY_PRIVACY_CODE_TYPE = "PRIVACY_NUMBER"
private const val EXPRESS_SMS_STORED_VERSION = 3

/** 无法识别的旧类型统一使用中性标签，不推断成手机号等取件凭证。 */
private fun parseStoredCodeType(raw: String): ExpressCodeType? =
    ExpressCodeType.values().firstOrNull { it.name == raw }

private fun parseStoredIntent(raw: String): ExpressIntent =
    ExpressIntent.values().firstOrNull { it.name == raw } ?: ExpressIntent.PICKUP_READY

private fun parseStoredEntityStatus(raw: String): ExpressEntityStatus =
    ExpressEntityStatus.values().firstOrNull { it.name == raw } ?: ExpressEntityStatus.KNOWN

/** 只解析已经成功解密的完整 JSON；格式错误必须抛出，不能伪装成空列表。 */
internal fun parseExpressSmsJson(json: String): List<ExpressParcel> {
    return parseExpressParcelsArray(JSONArray(json))
}

private fun parseExpressParcelsArray(array: JSONArray): List<ExpressParcel> {
    return buildList {
        for (index in 0 until array.length()) {
            val row = array.optJSONObject(index) ?: continue
            // 单条坏记录只跳过自己，不能让整张取件列表被清空。
            val id = row.optString("id")
            if (id.isBlank()) continue
            val rawType = row.optString("codeType")
            val legacyShelfCode = row.optString("shelfCode")
            // 旧记录没有 codeType：沿用旧版 shelfCode 优先的显示值。
            // 新记录有 codeType：以 pickupCode 为准，shelfCode 只是兼容字段。
            val pickupCode = if (rawType.isBlank()) {
                legacyShelfCode.ifBlank { row.optString("pickupCode") }
            } else {
                row.optString("pickupCode").ifBlank { legacyShelfCode }
            }
            // 隐私号只是通话中转号码，不是取件凭证；不再展示旧版本误收的记录。
            if (
                rawType == LEGACY_PRIVACY_CODE_TYPE ||
                (rawType.isBlank() && LEGACY_PRIVACY_NUMBER.matches(pickupCode.trim()))
            ) {
                continue
            }
            val codeType = parseStoredCodeType(rawType) ?: ExpressCodeType.UNKNOWN
            val shelfCode = when {
                // 旧版本没有 codeType，shelfCode 字段只是历史兼容的取件值，无法确认是货架码。
                rawType.isBlank() -> ""
                codeType == ExpressCodeType.SHELF_CODE ->
                    legacyShelfCode.ifBlank { pickupCode }
                else -> legacyShelfCode
            }
            add(
                ExpressParcel(
                    id = id,
                    courier = row.optString("courier"),
                    pickupCode = pickupCode,
                    codeType = codeType,
                    shelfCode = shelfCode,
                    location = row.optString("location"),
                    deadline = row.optString("deadline"),
                    receivedAt = row.optLong("receivedAt"),
                    source = row.optString("source"),
                    picked = row.optBoolean("picked", false),
                    recipientSuffix = row.optString("recipientSuffix"),
                    templateType = row.optString("templateType"),
                    needsConfirmation = row.optBoolean("needsConfirmation", false),
                    intent = parseStoredIntent(row.optString("intent")),
                    courierStatus = parseStoredEntityStatus(row.optString("courierStatus")),
                    locationStatus = parseStoredEntityStatus(row.optString("locationStatus")),
                )
            )
        }
    }
}

/**
 * 新版本把取件记录与用户确认过的公司/地点放在同一个加密 JSON 中，
 * 以便一次原子写入。旧版顶层为数组，仍按原格式读取。
 */
internal fun parseExpressSmsStoredData(json: String): ExpressSmsStoredData {
    if (json.trimStart().startsWith("[")) {
        return ExpressSmsStoredData(parseExpressSmsJson(json))
    }
    val root = JSONObject(json)
    val version = root.optInt("version", 1)
    val storedParcels = parseExpressParcelsArray(root.getJSONArray("parcels"))
    // version 2 及更早版本没有校内证据门槛，会把校外未知地点直接写进待确认列表。
    // 升级读取时丢弃这些地点本身无法证明与学校有关的 NEW 记录；重新扫描收件箱后，
    // 原正文确实带有校内线索的记录会按新规则重新进入待确认。
    val parcels = if (version < EXPRESS_SMS_STORED_VERSION) {
        storedParcels.filter { parcel ->
            parcel.locationStatus != ExpressEntityStatus.NEW ||
                ExpressSchoolAliases.matches(parcel.location)
        }
    } else {
        storedParcels
    }
    val known = root.getJSONObject("knownEntities")
    return ExpressSmsStoredData(
        parcels = parcels,
        knownEntities = ExpressKnownEntities(
            carriers = readKnownSet(known, "carriers", maxLength = 30),
            locations = readKnownSet(known, "locations", maxLength = 80),
        ),
    )
}

private fun readKnownSet(
    known: JSONObject,
    key: String,
    maxLength: Int,
): Set<String> {
    val array = known.optJSONArray(key) ?: return emptySet()
    val values = buildSet {
        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isNotEmpty()) add(value)
        }
    }
    return ExpressEntityLinker.sanitize(values, maxLength).toSet()
}

internal fun encodeExpressSmsJson(parcels: List<ExpressParcel>): String =
    JSONArray().apply {
        parcels.forEach { parcel ->
            put(
                JSONObject()
                    .put("id", parcel.id)
                    .put("courier", parcel.courier)
                    .put("pickupCode", parcel.pickupCode)
                    .put("codeType", parcel.codeType.name)
                    // 兼容字段：只在确认为货架码时写入；旧版会回退读取 pickupCode。
                    .put("shelfCode", parcel.shelfCode)
                    .put("location", parcel.location)
                    .put("deadline", parcel.deadline)
                    .put("receivedAt", parcel.receivedAt)
                    .put("source", parcel.source)
                    .put("picked", parcel.picked)
                    .put("recipientSuffix", parcel.recipientSuffix)
                    .put("templateType", parcel.templateType)
                    .put("needsConfirmation", parcel.needsConfirmation)
                    .put("intent", parcel.intent.name)
                    .put("courierStatus", parcel.courierStatus.name)
                    .put("locationStatus", parcel.locationStatus.name)
            )
        }
    }.toString()

internal fun encodeExpressSmsStoredData(data: ExpressSmsStoredData): String =
    JSONObject()
        .put("version", EXPRESS_SMS_STORED_VERSION)
        .put("parcels", JSONArray(encodeExpressSmsJson(data.parcels)))
        .put(
            "knownEntities",
            JSONObject()
                .put(
                    "carriers",
                    JSONArray(ExpressEntityLinker.sanitize(data.knownEntities.carriers, 30)),
                )
                .put(
                    "locations",
                    JSONArray(ExpressEntityLinker.sanitize(data.knownEntities.locations, 80)),
                ),
        )
        .toString()

internal data class ExpressConfirmed(
    val parcel: ExpressParcel,
    val knownEntities: ExpressKnownEntities,
)

/**
 * 只学习解析器明确标为 NEW 的公司/地点。UNKNOWN（例如“未知快递”或空地点）
 * 不会被写入词典，避免把猜测固化成事实。
 */
internal fun confirmExpressParcelWithLearning(
    parcel: ExpressParcel,
    known: ExpressKnownEntities,
): ExpressConfirmed {
    val learnCarrier = parcel.courierStatus == ExpressEntityStatus.NEW &&
        parcel.courier.isNotBlank() &&
        parcel.courier != "未知快递"
    val learnLocation = parcel.locationStatus == ExpressEntityStatus.NEW &&
        parcel.location.isNotBlank()
    val carriers = if (learnCarrier) {
        ExpressEntityLinker.sanitize(known.carriers + parcel.courier, 30).toSet()
    } else {
        known.carriers
    }
    val locations = if (learnLocation) {
        ExpressEntityLinker.sanitize(known.locations + parcel.location, 80).toSet()
    } else {
        known.locations
    }
    return ExpressConfirmed(
        parcel = parcel.copy(
            needsConfirmation = false,
            courierStatus = if (learnCarrier) ExpressEntityStatus.KNOWN else parcel.courierStatus,
            locationStatus = if (learnLocation) ExpressEntityStatus.KNOWN else parcel.locationStatus,
        ),
        knownEntities = ExpressKnownEntities(carriers = carriers, locations = locations),
    )
}

internal fun mergeExpressSmsParcels(
    existing: List<ExpressParcel>,
    incoming: Iterable<ExpressParcel>,
    maxItems: Int = EXPRESS_SMS_MAX_ITEMS,
): List<ExpressParcel> {
    val merged = LinkedHashMap<String, ExpressParcel>()

    fun addExisting(parcel: ExpressParcel) {
        val previous = merged[parcel.id]
        merged[parcel.id] = if (previous == null) parcel else mergeSameId(previous, parcel)
    }

    existing.forEach(::addExisting)
    val knownTemplates = merged.values.asSequence()
        .filter { it.templateType.isNotBlank() && !it.needsConfirmation }
        .map { it.templateType }
        .toMutableSet()
    incoming.forEach { parcel ->
        val sameId = merged[parcel.id]
        if (sameId != null) {
            val mergedParcel = mergeSameId(sameId, parcel)
            merged[parcel.id] = mergedParcel
            if (!mergedParcel.needsConfirmation && mergedParcel.templateType.isNotBlank()) {
                knownTemplates += mergedParcel.templateType
            }
            return@forEach
        }

        // 旧版本保存的记录没有尾号字段，ID 也不含尾号。新短信明确带尾号且时间
        // 不早于旧记录时，把旧记录升级为带尾号的 ID，并继承已取状态。
        if (parcel.recipientSuffix.isNotBlank()) {
            val legacyId = ExpressSmsParser.expressParcelId(
                parcel.courier,
                parcel.pickupCode,
                parcel.location,
            )
            val legacy = merged[legacyId]
            if (
                legacy != null &&
                legacy.recipientSuffix.isBlank() &&
                legacy.sameBase(parcel) &&
                parcel.receivedAt >= legacy.receivedAt
            ) {
                val winner = mergeSameId(legacy, parcel)
                merged.remove(legacyId)
                merged[parcel.id] = winner.copy(
                    id = parcel.id,
                    recipientSuffix = parcel.recipientSuffix,
                )
                if (!winner.needsConfirmation && winner.templateType.isNotBlank()) {
                    knownTemplates += winner.templateType
                }
                return@forEach
            }
        }

        // 带尾号的记录已存在时，不带尾号的重复通知只有在能唯一匹配时才并入，
        // 多个不同尾号共用同一取件码时不能猜测归属。
        if (parcel.recipientSuffix.isBlank()) {
            val candidates = merged.values.filter {
                it.recipientSuffix.isNotBlank() && it.sameBase(parcel)
            }
            if (candidates.size == 1) {
                val target = candidates.single()
                val winner = mergeSameId(target, parcel)
                merged[target.id] = winner.copy(
                    id = target.id,
                    recipientSuffix = target.recipientSuffix,
                )
                if (!winner.needsConfirmation && winner.templateType.isNotBlank()) {
                    knownTemplates += winner.templateType
                }
                return@forEach
            }
        }

        val isNewTemplate = parcel.templateType.isNotBlank() &&
            parcel.templateType !in knownTemplates
        merged[parcel.id] = if (parcel.needsConfirmation || isNewTemplate) {
            parcel.copy(needsConfirmation = true)
        } else {
            parcel
        }
    }
    return merged.values.sortedByDescending(ExpressParcel::receivedAt).take(maxItems)
}

private fun ExpressParcel.sameBase(other: ExpressParcel): Boolean =
    courier.equals(other.courier, ignoreCase = true) &&
        pickupCode.equals(other.pickupCode, ignoreCase = true) &&
        location.equals(other.location, ignoreCase = true)

private fun newerWithPicked(
    existing: ExpressParcel,
    incoming: ExpressParcel,
): ExpressParcel {
    val winner = if (incoming.receivedAt >= existing.receivedAt) incoming else existing
    return winner.copy(picked = existing.picked || incoming.picked)
}

private fun mergeSameId(
    existing: ExpressParcel,
    incoming: ExpressParcel,
): ExpressParcel {
    val winner = newerWithPicked(existing, incoming)
    return winner.copy(
        id = existing.id,
        recipientSuffix = winner.recipientSuffix
            .ifBlank { existing.recipientSuffix }
            .ifBlank { incoming.recipientSuffix },
        templateType = winner.templateType
            .ifBlank { existing.templateType }
            .ifBlank { incoming.templateType },
        needsConfirmation = existing.needsConfirmation,
    )
}

class ExpressSmsStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = AtomicFile(File(context.noBackupFilesDir, "express-sms.bin"))

    /**
     * UI 兼容入口：读失败时与明确空表一样返回空列表，但不代表磁盘内容为空。
     * 需要区分时必须使用 [readResult]，写操作也只在成功读取后才落盘。
     */
    fun read(): List<ExpressParcel> = when (val result = readResult()) {
        is ExpressSmsReadResult.Success -> result.parcels
        is ExpressSmsReadResult.Failure -> emptyList()
    }

    internal fun readResult(): ExpressSmsReadResult = synchronized(LOCK) {
        readLocked()
    }

    /**
     * 供短信接收器和收件箱扫描使用。读取失败时返回空词典；
     * 后续写入仍会因原文件无法读取而中止，不会覆盖旧数据。
     */
    fun readKnownEntities(): ExpressKnownEntities = synchronized(LOCK) {
        when (val result = readLocked()) {
            is ExpressSmsReadResult.Success -> result.knownEntities
            is ExpressSmsReadResult.Failure -> ExpressKnownEntities()
        }
    }

    private fun readLocked(): ExpressSmsReadResult = try {
        // readFully 会在主文件缺失时恢复 .bak；只有主文件和备份均不存在才算明确空表。
        val bytes = try {
            file.readFully()
        } catch (_: FileNotFoundException) {
            return ExpressSmsReadResult.Success(emptyList())
        }
        require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        cipher.updateAAD(AAD)
        val json = String(
            cipher.doFinal(bytes.copyOfRange(16, bytes.size)),
            Charsets.UTF_8,
        )
        val stored = parseExpressSmsStoredData(json)
        ExpressSmsReadResult.Success(stored.parcels, stored.knownEntities)
    } catch (error: Exception) {
        ExpressSmsReadResult.Failure(error)
    }

    /**
     * 读旧记录失败时抛出 [IOException] 且不写文件，避免把无法解密/解析的旧数据
     * 被新短信覆盖。调用方捕获异常后保留原文件，下一次再重试。
     */
    fun merge(parcels: Iterable<ExpressParcel>): List<ExpressParcel> = synchronized(LOCK) {
        when (val result = readLocked()) {
            is ExpressSmsReadResult.Success -> write(
                mergeExpressSmsParcels(result.parcels, parcels),
                result.knownEntities,
            )
            is ExpressSmsReadResult.Failure -> {
                throw IOException("取件记录读取失败，已保留原文件", result.cause)
            }
        }
    }

    /**
     * 读失败时不写入、返回空列表（调用方是主线程点击事件，不能抛异常导致崩溃）。
     * 原文件保持不变，后续可通过 [readResult] 或重新导入恢复。
     */
    fun markPicked(id: String): List<ExpressParcel> = synchronized(LOCK) {
        when (val result = readLocked()) {
            is ExpressSmsReadResult.Failure -> emptyList()
            is ExpressSmsReadResult.Success -> write(
                result.parcels.map { if (it.id == id) it.copy(picked = true) else it }
                    .sortedByDescending(ExpressParcel::receivedAt),
                result.knownEntities,
            )
        }
    }

    /** 用户确认“识别无误”：清除待确认状态，并记住其中标为 NEW 的公司和地点。 */
    fun confirmParcel(id: String): List<ExpressParcel> = synchronized(LOCK) {
        when (val result = readLocked()) {
            is ExpressSmsReadResult.Failure -> emptyList()
            is ExpressSmsReadResult.Success -> {
                var known = result.knownEntities
                val updated = result.parcels.map { parcel ->
                    if (parcel.id != id) {
                        parcel
                    } else {
                        val confirmation = confirmExpressParcelWithLearning(parcel, known)
                        known = confirmation.knownEntities
                        confirmation.parcel
                    }
                }.sortedByDescending(ExpressParcel::receivedAt)
                write(updated, known)
            }
        }
    }

    fun clear() {
        synchronized(LOCK) {
            file.delete()
            clearLegacyExpressFeedback(appContext)
        }
    }

    private fun write(
        parcels: List<ExpressParcel>,
        knownEntities: ExpressKnownEntities,
    ): List<ExpressParcel> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(
            encodeExpressSmsStoredData(
                ExpressSmsStoredData(parcels, knownEntities),
            ).toByteArray(Charsets.UTF_8)
        )
        val bytes = ByteBuffer.allocate(16 + encrypted.size)
            .put(HEADER)
            .put(cipher.iv)
            .put(encrypted)
            .array()
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
        return parcels
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
        }.generateKey()
    }

    private companion object {
        const val ALIAS = "SuesCampus.express-sms.v1"
        val HEADER = byteArrayOf(83, 67, 69, 1)
        val AAD = "sues-campus/express-sms/v1".toByteArray()
        /** 所有实例（Receiver 与 ViewModel）共享同一把进程内锁。 */
        val LOCK = Any()
    }
}
