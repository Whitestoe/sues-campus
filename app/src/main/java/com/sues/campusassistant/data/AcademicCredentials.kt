package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AcademicCredential(val username: String, val password: String)

class AcademicCredentials(private val context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "academic-credentials.bin"))

    fun read(): AcademicCredential? = synchronized(lock) {
        runCatching {
            if (!file.baseFile.exists()) return null
            val bytes = file.readFully()
            require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
            require(bytes.copyOfRange(4, 16).size == 12)
            cipher.updateAAD(AAD)
            val json = JSONObject(
                String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8)
            )
            AcademicCredential(json.getString("username"), json.getString("password"))
        }.getOrNull()
    }

    fun write(username: String, password: String) = synchronized(lock) {
        val json = JSONObject().put("username", username).put("password", password)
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
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    fun clear() = synchronized(lock) {
        file.delete()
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
        private const val ALIAS = "SuesCampus.academic.credentials.v1"
        private val HEADER = byteArrayOf(83, 67, 65, 1)
        private val AAD = "sues-campus/academic-credentials/v1".toByteArray()
        private val lock = Any()
    }
}
