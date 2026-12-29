package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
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
    data class Success(val parcels: List<ExpressParcel>) : ExpressSmsReadResult
    data class Failure(val cause: Throwable) : ExpressSmsReadResult
}

internal const val EXPRESS_SMS_MAX_ITEMS = 200

/** 只解析已经成功解密的完整 JSON；格式错误必须抛出，不能伪装成空列表。 */
internal fun parseExpressSmsJson(json: String): List<ExpressParcel> {
    val array = JSONArray(json)
    return buildList {
        for (index in 0 until array.length()) {
            val row = array.optJSONObject(index) ?: continue
            // 单条坏记录只跳过自己，不能让整张取件列表被清空。
            val id = row.optString("id")
            if (id.isBlank()) continue
            add(
                ExpressParcel(
                    id = id,
                    courier = row.optString("courier"),
                    shelfCode = row.optString("shelfCode").ifBlank {
                        row.optString("pickupCode")
                    },
                    location = row.optString("location"),
                    deadline = row.optString("deadline"),
                    receivedAt = row.optLong("receivedAt"),
                    source = row.optString("source"),
                    picked = row.optBoolean("picked", false),
                )
            )
        }
    }
}

internal fun encodeExpressSmsJson(parcels: List<ExpressParcel>): String =
    JSONArray().apply {
        parcels.forEach { parcel ->
            put(
                JSONObject()
                    .put("id", parcel.id)
                    .put("courier", parcel.courier)
                    .put("shelfCode", parcel.shelfCode)
                    .put("location", parcel.location)
                    .put("deadline", parcel.deadline)
                    .put("receivedAt", parcel.receivedAt)
                    .put("source", parcel.source)
                    .put("picked", parcel.picked)
            )
        }
    }.toString()

internal fun mergeExpressSmsParcels(
    existing: List<ExpressParcel>,
    incoming: Iterable<ExpressParcel>,
    maxItems: Int = EXPRESS_SMS_MAX_ITEMS,
): List<ExpressParcel> {
    val merged = existing.associateBy(ExpressParcel::id).toMutableMap()
    incoming.forEach { parcel ->
        val previous = merged[parcel.id]
        merged[parcel.id] = if (previous == null) parcel else {
            if (parcel.receivedAt >= previous.receivedAt) {
                parcel.copy(picked = previous.picked)
            } else {
                previous
            }
        }
    }
    return merged.values.sortedByDescending(ExpressParcel::receivedAt).take(maxItems)
}

class ExpressSmsStore(context: Context) {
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
        ExpressSmsReadResult.Success(parseExpressSmsJson(json))
    } catch (error: Exception) {
        ExpressSmsReadResult.Failure(error)
    }

    /**
     * 读旧记录失败时抛出 [IOException] 且不写文件，避免把无法解密/解析的旧数据
     * 被新短信覆盖。调用方捕获异常后保留原文件，下一次再重试。
     */
    fun merge(parcels: Iterable<ExpressParcel>): List<ExpressParcel> = synchronized(LOCK) {
        val existing = when (val result = readLocked()) {
            is ExpressSmsReadResult.Success -> result.parcels
            is ExpressSmsReadResult.Failure -> {
                throw IOException("取件记录读取失败，已保留原文件", result.cause)
            }
        }
        write(mergeExpressSmsParcels(existing, parcels))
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
                    .sortedByDescending(ExpressParcel::receivedAt)
            )
        }
    }

    fun clear() {
        synchronized(LOCK) { file.delete() }
    }

    private fun write(parcels: List<ExpressParcel>): List<ExpressParcel> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(
            encodeExpressSmsJson(parcels).toByteArray(Charsets.UTF_8)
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
