package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.model.UjingSession
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class UjingState(
    val session: UjingSession,
    val order: LaundryOrder?,
    val history: List<UjingUsageRecord> = emptyList(),
)

class UjingStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "ujing-laundry.bin"))

    fun read(): UjingState? = synchronized(LOCK) {
        runCatching {
        if (!file.baseFile.exists()) return null
        val bytes = file.readFully()
        require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        cipher.updateAAD(AAD)
        val root = JSONObject(
            String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8)
        )
        UjingState(
            session = UjingSession(
                token = root.getString("token"),
                phone = root.getString("phone"),
                savedAt = root.getLong("savedAt"),
            ),
            order = root.optJSONObject("order")?.toOrder(),
            history = root.optJSONArray("history")?.toHistory().orEmpty(),
        )
        }.getOrNull()
    }

    fun write(state: UjingState) {
        synchronized(LOCK) {
        val root = JSONObject()
            .put("token", state.session.token)
            .put("phone", state.session.phone)
            .put("savedAt", state.session.savedAt)
            .put("order", state.order?.toJson())
            .put(
                "history",
                org.json.JSONArray().apply {
                    state.history.forEach { put(it.toJson()) }
                },
            )
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(root.toString().toByteArray(Charsets.UTF_8))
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
        }
    }

    fun clear() {
        synchronized(LOCK) { file.delete() }
    }

    private fun LaundryOrder.toJson(): JSONObject = JSONObject()
        .put("orderId", orderId)
        .put("status", status)
        .put("statusRemark", statusRemark)
        .put("workMinutes", workMinutes)
        .put("remainSeconds", remainSeconds)
        .put("washStartTime", washStartTime.orEmpty())
        .put("createAt", createAt.orEmpty())
        .put("deviceNo", deviceNo.orEmpty())
        .put("storeName", storeName.orEmpty())
        .put("deviceTypeId", deviceTypeId ?: JSONObject.NULL)
        .put("deviceTypeName", deviceTypeName.orEmpty())
        .put("fetchedAt", fetchedAt)

    private fun JSONObject.toOrder(): LaundryOrder = LaundryOrder(
        orderId = optString("orderId"),
        status = optInt("status"),
        statusRemark = optString("statusRemark"),
        workMinutes = optInt("workMinutes"),
        remainSeconds = optInt("remainSeconds"),
        washStartTime = optString("washStartTime").takeIf(String::isNotBlank),
        createAt = optString("createAt").takeIf(String::isNotBlank),
        deviceNo = optString("deviceNo").takeIf(String::isNotBlank),
        storeName = optString("storeName").takeIf(String::isNotBlank),
        deviceTypeId = if (isNull("deviceTypeId")) null else optInt("deviceTypeId"),
        deviceTypeName = optString("deviceTypeName").takeIf(String::isNotBlank),
        fetchedAt = optLong("fetchedAt"),
    )

    private fun UjingUsageRecord.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("title", title)
        .put("storeName", storeName.orEmpty())
        .put("createdAt", createdAt)
        .put("statusText", statusText)
        .put("amount", amount?.toPlainString().orEmpty())
        .put("amountUnit", amountUnit)

    private fun org.json.JSONArray.toHistory(): List<UjingUsageRecord> = buildList {
        for (index in 0 until length()) {
            val row = optJSONObject(index) ?: continue
            val id = row.optString("id")
            if (id.isBlank()) continue
            add(
                UjingUsageRecord(
                    id = id,
                    kind = runCatching {
                        UjingUsageKind.valueOf(row.optString("kind"))
                    }.getOrDefault(UjingUsageKind.OTHER),
                    title = row.optString("title"),
                    storeName = row.optString("storeName").takeIf(String::isNotBlank),
                    createdAt = row.optLong("createdAt"),
                    statusText = row.optString("statusText"),
                    amount = row.optString("amount").takeIf(String::isNotBlank)
                        ?.let(::BigDecimal),
                    amountUnit = row.optString("amountUnit").ifBlank { "元" },
                )
            )
        }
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
        val LOCK = Any()
        const val ALIAS = "SuesCampus.ujing.laundry.v1"
        val HEADER = byteArrayOf(83, 67, 85, 1)
        val AAD = "sues-campus/ujing-laundry/v1".toByteArray()
    }
}
