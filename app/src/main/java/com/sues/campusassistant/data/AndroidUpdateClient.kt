package com.sues.campusassistant.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

private const val RELEASES_URL =
    "https://api.github.com/repos/Whitestoe/sues-campus/releases?per_page=100"
private const val REPOSITORY_DOWNLOAD_PREFIX =
    "/Whitestoe/sues-campus/releases/download/"
private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1_000L
private const val MAX_APK_BYTES = 100L * 1024L * 1024L

data class AndroidAppRelease(
    val versionName: String,
    val apkName: String,
    val apkUrl: String,
    val assetSize: Long,
    val sha256: String,
    val releaseNotes: String,
)

internal object AndroidReleaseParser {
    private val tagPattern = Regex("""^android-v(\d+\.\d+\.\d+)$""")
    private val apkPattern = Regex("""^SUES-Campus-(\d+\.\d+\.\d+)\.apk$""")
    private val sha256Pattern = Regex("""^[0-9a-fA-F]{64}$""")

    fun latest(json: String, currentVersion: String): AndroidAppRelease? {
        val releases = JSONArray(json)
        val candidates = buildList<AndroidAppRelease> {
            for (index in 0 until releases.length()) {
                val release = releases.optJSONObject(index) ?: continue
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue

                val tagName = release.optString("tag_name")
                val versionName = tagPattern.matchEntire(tagName)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?: continue
                val assets = release.optJSONArray("assets") ?: continue
                val apkAsset = findApkAsset(assets, versionName) ?: continue
                val apkUrl = apkAsset.optString("browser_download_url")
                if (!isTrustedApkUrl(apkUrl)) continue

                val digest = apkAsset.optString("digest")
                val sha256 = digest.removePrefix("sha256:").takeIf(sha256Pattern::matches)
                    ?: continue
                val assetSize = apkAsset.optLong("size")
                if (assetSize !in 1..MAX_APK_BYTES) continue

                add(AndroidAppRelease(
                    versionName = versionName,
                    apkName = apkAsset.optString("name"),
                    apkUrl = apkUrl,
                    assetSize = assetSize,
                    sha256 = sha256.lowercase(),
                    releaseNotes = conciseReleaseNotes(release.optString("body")),
                ))
            }
        }
        val latest = candidates.maxWithOrNull { left, right ->
            compareVersions(left.versionName, right.versionName)
        } ?: return null
        return latest.takeIf { compareVersions(it.versionName, currentVersion) > 0 }
    }

    fun compareVersions(left: String, right: String): Int {
        val leftParts = parseVersion(left)
        val rightParts = parseVersion(right)
        for (index in 0..2) {
            val comparison = leftParts[index].compareTo(rightParts[index])
            if (comparison != 0) return comparison
        }
        return 0
    }

    private fun findApkAsset(assets: JSONArray, versionName: String) =
        (0 until assets.length())
            .mapNotNull(assets::optJSONObject)
            .firstOrNull { asset ->
                val name = asset.optString("name")
                val match = apkPattern.matchEntire(name) ?: return@firstOrNull false
                match.groupValues[1] == versionName
            }

    private fun parseVersion(value: String): List<Long> =
        value.split('.')
            .take(3)
            .map { part -> part.toLongOrNull() ?: 0L }
            .let { parts -> parts + List(3 - parts.size) { 0L } }

    internal fun conciseReleaseNotes(body: String): String =
        body.lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .map { line ->
                line.trimStart('#')
                    .trim()
                    .removePrefix("- ")
                    .removePrefix("* ")
                    .trim()
            }
            .filterNot {
                it.startsWith("**Full Changelog**", ignoreCase = true) ||
                    it.startsWith("Full Changelog", ignoreCase = true)
            }
            .take(6)
            .joinToString("\n")
            .take(600)
            .ifBlank { "暂无更新说明" }

    private fun isTrustedApkUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme == "https" &&
            uri.host == "github.com" &&
            uri.path.startsWith(REPOSITORY_DOWNLOAD_PREFIX)
    }.getOrDefault(false)
}

data class AndroidUpdateUiState(
    val release: AndroidAppRelease? = null,
    val visible: Boolean = false,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int? = null,
    val readyFile: File? = null,
    val error: String? = null,
    val statusMessage: String? = null,
)

class AndroidUpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val client = AndroidUpdateClient(application)
    private var checkedThisSession = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    val currentVersionName: String =
        application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()

    var state by mutableStateOf(AndroidUpdateUiState())
        private set

    fun checkAutomatically() {
        if (checkedThisSession) return
        checkedThisSession = true
        if (!client.shouldCheckAutomatically()) return

        checkJob = viewModelScope.launch {
            try {
                val release = client.checkForUpdate()
                client.markChecked()
                if (release != null) {
                    state = AndroidUpdateUiState(release = release, visible = true)
                }
            } catch (error: CancellationException) {
                checkedThisSession = false
                throw error
            } catch (_: Throwable) {
                // 网络不可用时保留上次成功检查时间，下次启动可再次尝试。
                checkedThisSession = false
            }
        }
    }

    fun checkManually() {
        if (downloadJob?.isActive == true) return
        checkJob?.cancel()
        checkedThisSession = true
        state = AndroidUpdateUiState(visible = true, checking = true)
        checkJob = viewModelScope.launch {
            try {
                val release = client.checkForUpdate()
                client.markChecked()
                state = AndroidUpdateUiState(
                    release = release,
                    visible = true,
                    statusMessage = if (release == null) {
                        "当前已是最新版本 $currentVersionName"
                    } else {
                        null
                    },
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                checkedThisSession = false
                state = AndroidUpdateUiState(
                    visible = true,
                    error = "检查更新失败，请检查网络后重试",
                )
            }
        }
    }

    fun download() {
        val release = state.release ?: return
        if (downloadJob?.isActive == true) return
        state = state.copy(
            downloading = true,
            progress = null,
            readyFile = null,
            error = null,
            visible = true,
        )
        downloadJob = viewModelScope.launch {
            try {
                val file = client.download(release) { progress ->
                    withContext(Dispatchers.Main.immediate) {
                        state = state.copy(progress = progress)
                    }
                }
                state = state.copy(
                    downloading = false,
                    progress = 100,
                    readyFile = file,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                state = state.copy(
                    downloading = false,
                    progress = null,
                    error = error.message ?: "更新包下载失败",
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        state = state.copy(
            downloading = false,
            progress = null,
        )
    }

    fun dismiss() {
        checkJob?.cancel()
        checkJob = null
        cancelDownload()
        state = state.copy(visible = false)
    }
}

private class AndroidUpdateClient(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        "android-update-check",
        Context.MODE_PRIVATE,
    )
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    init {
        cleanupOldDownloads()
    }

    fun shouldCheckAutomatically(now: Long = System.currentTimeMillis()): Boolean =
        now - preferences.getLong("last_check_at", 0L) >= UPDATE_CHECK_INTERVAL_MS

    fun markChecked(now: Long = System.currentTimeMillis()) {
        preferences.edit().putLong("last_check_at", now).apply()
    }

    suspend fun checkForUpdate(): AndroidAppRelease? = withContext(Dispatchers.IO) {
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val currentVersion = packageInfo.versionName ?: return@withContext null
        val request = Request.Builder()
            .url(RELEASES_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SUES-Campus-Android-Updater")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("GitHub Release 检查失败：HTTP ${response.code}")
            }
            val body = response.body?.string() ?: error("GitHub Release 返回空响应")
            AndroidReleaseParser.latest(body, currentVersion)
        }
    }

    suspend fun download(
        release: AndroidAppRelease,
        onProgress: suspend (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (!isTrustedApkUrl(release.apkUrl)) error("更新地址不是受信任的 GitHub Release")

        val updateDir = File(appContext.filesDir, "updates").apply { mkdirs() }
        if (!updateDir.isDirectory) error("无法创建更新缓存目录")
        if (updateDir.usableSpace < release.assetSize + 8L * 1024L * 1024L) {
            error("设备存储空间不足")
        }

        val destination = File(updateDir, release.apkName)
        val temporary = File(updateDir, "${release.apkName}.part")
        temporary.delete()
        destination.delete()

        val request = Request.Builder()
            .url(release.apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "SUES-Campus-Android-Updater")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("更新包下载失败：HTTP ${response.code}")
            }
            val finalHost = response.request.url.host
            if (finalHost != "github.com" && !finalHost.endsWith(".githubusercontent.com")) {
                error("更新包被重定向到非 GitHub 地址")
            }
            val body = response.body ?: error("更新包返回空响应")
            val total = body.contentLength().takeIf { it > 0 } ?: release.assetSize
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            var lastProgress = -1
            onProgress(0)

            try {
                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            if (received > MAX_APK_BYTES) error("更新包超过允许大小")
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            val progress = ((received * 100L) / total)
                                .coerceIn(0L, 100L)
                                .toInt()
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }

                if (received != release.assetSize) error("更新包大小不一致")
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha256.equals(release.sha256, ignoreCase = true)) {
                    error("更新包 SHA-256 校验失败")
                }
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = true)
                    temporary.delete()
                }
                onProgress(100)
                destination
            } catch (error: Throwable) {
                temporary.delete()
                destination.delete()
                throw error
            }
        }
    }

    private fun isTrustedApkUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme == "https" &&
            uri.host == "github.com" &&
            uri.path.startsWith(REPOSITORY_DOWNLOAD_PREFIX)
    }.getOrDefault(false)

    private fun cleanupOldDownloads() {
        val cutoff = System.currentTimeMillis() - UPDATE_CHECK_INTERVAL_MS
        File(appContext.filesDir, "updates")
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.lastModified() < cutoff }
            .forEach(File::delete)
    }
}
