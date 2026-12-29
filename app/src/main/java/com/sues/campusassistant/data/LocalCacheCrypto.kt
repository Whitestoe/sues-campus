package com.sues.campusassistant.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * SharedPreferences 文本缓存的 AndroidKeyStore AES-GCM 封装。
 * 用前缀区分旧的明文 JSON，读取成功后由各 Store 原地迁移为密文。
 */
internal object LocalCacheCrypto {
    private const val PREFIX = "enc:v1:"
    private const val ALIAS = "SuesCampus.local-cache.v1"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val AAD = "sues-campus/local-cache/v1".toByteArray()

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == IV_BYTES)
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(IV_BYTES + encrypted.size)
        cipher.iv.copyInto(payload, 0)
        encrypted.copyInto(payload, IV_BYTES)
        return PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        require(isEncrypted(stored))
        val payload = Base64.decode(stored.removePrefix(PREFIX), Base64.DEFAULT)
        require(payload.size > IV_BYTES + TAG_BITS / 8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(TAG_BITS, payload.copyOfRange(0, IV_BYTES)),
        )
        cipher.updateAAD(AAD)
        return String(
            cipher.doFinal(payload.copyOfRange(IV_BYTES, payload.size)),
            Charsets.UTF_8,
        )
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
}
