package com.sues.campusassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class LearningRouteSession(
    val displayName: String,
    val courses: List<ChaoxingCourse>,
    val homeworkUrls: Map<String, String>,
    val savedAt: Long,
)

/**
 * 保存前台 WebView 已经解析出的课程路由和作业入口。
 * 后台 Worker 复用这些路由，避免重复做需要页面上下文的 iframe 解析。
 *
 * 内容含课程名和内部页面地址，按会话数据处理：AES/GCM 加密后写入
 * noBackup 文件；旧版本明文 SharedPreferences 会在首次读取时迁移。
 */
class LearningSessionStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "learning-session-v2.bin"))
    private val legacy = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(): LearningRouteSession? = synchronized(LOCK) {
        val encrypted = runCatching { readEncrypted() }.getOrNull()
        if (encrypted != null) return@synchronized encrypted
        val migrated = readLegacy() ?: return null
        if (runCatching { writeInternal(migrated) }.isSuccess) {
            legacy.edit().clear().apply()
        }
        migrated
    }

    fun write(
        displayName: String,
        courses: List<ChaoxingCourse>,
        homeworkUrls: Map<String, String>,
    ) {
        synchronized(LOCK) {
        writeInternal(
            LearningRouteSession(
                displayName = displayName,
                courses = courses,
                homeworkUrls = homeworkUrls,
                savedAt = System.currentTimeMillis(),
            )
        )
        legacy.edit().clear().apply()
        }
    }

    fun clear() {
        synchronized(LOCK) {
            file.delete()
            legacy.edit().clear().apply()
        }
    }

    private fun readEncrypted(): LearningRouteSession? {
        if (!file.baseFile.exists()) return null
        val bytes = file.readFully()
        require(bytes.size > 28 && bytes.copyOfRange(0, 4).contentEquals(HEADER))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        cipher.updateAAD(AAD)
        return decode(
            JSONObject(String(cipher.doFinal(bytes.copyOfRange(16, bytes.size)), Charsets.UTF_8))
        )
    }

    private fun readLegacy(): LearningRouteSession? {
        val raw = legacy.getString(KEY_SESSION, null) ?: return null
        return runCatching { decode(JSONObject(raw)) }.getOrNull()
    }

    private fun writeInternal(session: LearningRouteSession) {
        val root = encode(session)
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

    private fun encode(session: LearningRouteSession): JSONObject = JSONObject()
        .put("displayName", session.displayName)
        .put("savedAt", session.savedAt)
        .put(
            "courses",
            JSONArray().apply {
                session.courses.forEach { course ->
                    put(
                        JSONObject()
                            .put("courseId", course.courseId)
                            .put("classId", course.classId)
                            .put("cpi", course.cpi)
                            .put("name", course.name)
                            .put("pageUrl", course.pageUrl)
                    )
                }
            }
        )
        .put("homeworkUrls", JSONObject(session.homeworkUrls))

    private fun decode(root: JSONObject): LearningRouteSession {
        val courseRows = root.optJSONArray("courses") ?: JSONArray()
        val courses = buildList {
            for (index in 0 until courseRows.length()) {
                val row = courseRows.optJSONObject(index) ?: continue
                val courseId = row.optString("courseId")
                val classId = row.optString("classId")
                if (courseId.isBlank() || classId.isBlank()) continue
                add(
                    ChaoxingCourse(
                        courseId = courseId,
                        classId = classId,
                        cpi = row.optString("cpi"),
                        name = row.optString("name"),
                        retired = false,
                        pageUrl = row.optString("pageUrl"),
                    )
                )
            }
        }
        val urls = root.optJSONObject("homeworkUrls") ?: JSONObject()
        val homeworkUrls = buildMap {
            val keys = urls.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = urls.optString(key)
                if (value.isNotBlank()) put(key, value)
            }
        }
        return LearningRouteSession(
            displayName = root.optString("displayName"),
            courses = courses,
            homeworkUrls = homeworkUrls,
            savedAt = root.optLong("savedAt"),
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

    private companion object {
        val LOCK = Any()
        const val PREFS = "learning-session"
        const val KEY_SESSION = "route-session-v1"
        const val ALIAS = "SuesCampus.learning.session.v1"
        val HEADER = byteArrayOf(83, 67, 76, 1)
        val AAD = "sues-campus/learning-session/v1".toByteArray()
    }
}
