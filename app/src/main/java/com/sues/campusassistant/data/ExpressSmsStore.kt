package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.sues.campusassistant.model.ExpressParcel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

class ExpressSmsStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "express-sms.bin"))

    @Synchronized
    fun read(): List<ExpressParcel> = runCatching {
        if (!file.baseFile.exists()) return emptyList()
        val bytes = file.readFully()
        require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        cipher.updateAAD(AAD)
        val array = JSONArray(String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8))
        buildList {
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
    }.getOrDefault(emptyList())

    @Synchronized
    fun merge(parcels: Iterable<ExpressParcel>): List<ExpressParcel> {
        val merged = read().associateBy(ExpressParcel::id).toMutableMap()
        parcels.forEach { parcel ->
            val previous = merged[parcel.id]
            merged[parcel.id] = if (previous == null) parcel else {
                if (parcel.receivedAt >= previous.receivedAt) {
                    parcel.copy(picked = previous.picked)
                } else {
                    previous
                }
            }
        }
        return write(merged.values.sortedByDescending(ExpressParcel::receivedAt).take(MAX_ITEMS))
    }

    @Synchronized
    fun markPicked(id: String): List<ExpressParcel> =
        write(
            read().map { if (it.id == id) it.copy(picked = true) else it }
                .sortedByDescending(ExpressParcel::receivedAt)
        )

    @Synchronized
    fun clear() {
        file.delete()
    }

    private fun write(parcels: List<ExpressParcel>): List<ExpressParcel> {
        val array = JSONArray().apply {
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
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        val encrypted = cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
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
        const val MAX_ITEMS = 200
        const val ALIAS = "SuesCampus.express-sms.v1"
        val HEADER = byteArrayOf(83, 67, 69, 1)
        val AAD = "sues-campus/express-sms/v1".toByteArray()
    }
}