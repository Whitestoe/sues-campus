package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.TransactionCategory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CampusCardStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "perfect-campus-card.bin"))

    @Synchronized
    fun read(): CampusCard? = runCatching {
        if (!file.baseFile.exists()) return null
        val bytes = file.readFully()
        require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        cipher.updateAAD(AAD)
        val root = JSONObject(
            String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8)
        )
        CampusCard(
                    balance = root.optString("balance").toBigDecimalOrNull() ?: BigDecimal.ZERO,
            cardNumber = root.optString("cardNumber").takeIf(String::isNotBlank),
            expiresOn = root.optString("expiresOn").takeIf(String::isNotBlank),
            transactions = root.optJSONArray("transactions").mapTransactions(),
            fetchedAt = root.getLong("fetchedAt"),
        )
    }.getOrNull()

    @Synchronized
    fun write(value: CampusCard) {
        val root = JSONObject()
            .put("balance", value.balance.toPlainString())
            .put("cardNumber", value.cardNumber.orEmpty())
            .put("expiresOn", value.expiresOn.orEmpty())
            .put("fetchedAt", value.fetchedAt)
            .put("transactions", JSONArray().apply {
                value.transactions.forEach { transaction ->
                    put(
                        JSONObject()
                            .put("time", transaction.time)
                            .put("place", transaction.place)
                            .put("amount", transaction.amount?.toPlainString().orEmpty())
                            .put("category", transaction.category.name)
                            .put("isExpense", transaction.isExpense)
                    )
                }
            })
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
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

    @Synchronized
    fun clear() {
        file.delete()
    }

    private fun JSONArray?.mapTransactions(): List<CardTransaction> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(
                    CardTransaction(
                        time = item.optString("time"),
                        place = item.optString("place"),
                        amount = item.optString("amount").takeIf(String::isNotBlank)
                            ?.let(::BigDecimal),
                        category = runCatching {
                            TransactionCategory.valueOf(item.optString("category"))
                        }.getOrDefault(TransactionCategory.OTHER),
                        isExpense = item.optBoolean("isExpense", true),
                    )
                )
            }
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

    companion object {
        private const val ALIAS = "SuesCampus.card-cache.v1"
        private val HEADER = byteArrayOf(83, 67, 67, 1)
        private val AAD = "sues-campus/card-cache/v1".toByteArray()
    }
}