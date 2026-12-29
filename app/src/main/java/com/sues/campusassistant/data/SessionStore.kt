package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Log
import com.sues.campusassistant.model.PerfectCampusSession
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionStore(private val context: Context) {
    private val sessionFile = AtomicFile(File(context.noBackupFilesDir, "perfect-campus-session.bin"))
    private val preferences = context.getSharedPreferences("device", Context.MODE_PRIVATE)

    @Synchronized
    fun readResult(): CacheReadResult<PerfectCampusSession> {
        val result = cacheRead(sessionFile.baseFile.exists()) {
            val bytes = sessionFile.readFully()
            require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
            cipher.updateAAD(AAD)
            val payload = String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8)
            parseSessionJson(payload)
        }
        if (result is CacheReadResult.Corrupt) {
            Log.w(TAG, "Ignoring unreadable session cache", result.cause)
        }
        return result
    }

    @Synchronized
    fun read(): PerfectCampusSession? = readResult().valueOrNull()

    @Synchronized
    fun write(value: PerfectCampusSession) {
        val json = JSONObject()
            .put("deviceId", value.deviceId)
            .put("sessionId", value.sessionId)
            .put("appKey", value.appKey)
            .put("phone", value.phone)
            .put("studentNo", value.studentNo ?: "")
            .put("schoolCustomerId", value.schoolCustomerId ?: "")
            .put("savedAt", value.savedAt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == 12)
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val bytes = ByteBuffer.allocate(16 + encrypted.size)
            .put(HEADER)
            .put(cipher.iv)
            .put(encrypted)
            .array()
        val stream = sessionFile.startWrite()
        try {
            stream.write(bytes)
            sessionFile.finishWrite(stream)
        } catch (error: Exception) {
            sessionFile.failWrite(stream)
            throw error
        }
    }

    @Synchronized
    fun clear() {
        sessionFile.delete()
    }

    fun clearDeviceId() {
        preferences.edit().clear().apply()
    }

    fun deviceId(): String {
        preferences.getString(KEY_DEVICE_ID, null)?.let { return it }
        val value = UUID.randomUUID().toString()
        preferences.edit().putString(KEY_DEVICE_ID, value).apply()
        return value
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

    companion object {
        private const val TAG = "SessionStore"
        private const val ALIAS = "SuesCampus.perfect-campus.v2"
        private const val KEY_DEVICE_ID = "perfect-campus-device-id"
        private val HEADER = byteArrayOf(83, 67, 80, 2)
        private val AAD = "sues-campus/perfect-campus/v2".toByteArray()
    }
}

internal fun parseSessionJson(raw: String): PerfectCampusSession {
    val json = JSONObject(raw)
    return PerfectCampusSession(
        deviceId = json.getString("deviceId"),
        sessionId = json.getString("sessionId"),
        appKey = json.getString("appKey"),
        phone = json.getString("phone"),
        studentNo = json.optString("studentNo").takeIf { it.isNotBlank() },
        schoolCustomerId = json.optString("schoolCustomerId").takeIf { it.isNotBlank() },
        savedAt = json.getLong("savedAt"),
    )
}
