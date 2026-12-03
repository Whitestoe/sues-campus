package com.sues.campusassistant.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

private const val RELEASES_URL =
    "https://api.github.com/repos/Whitestoe/sues-campus/releases?per_page=100"
private const val REPOSITORY_DOWNLOAD_PREFIX =
    "/Whitestoe/sues-campus/releases/download/"
private const val MIRROR_GITHUB_PREFIX =
    "/https://github.com$REPOSITORY_DOWNLOAD_PREFIX"
private val APK_MIRROR_PREFIXES = listOf(
    "https://gh-proxy.com/",
    "https://ghfast.top/",
)
private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1_000L
private const val MAX_APK_BYTES = 100L * 1024L * 1024L
private const val RELEASE_CHECK_ATTEMPTS = 3
private const val BUFFER_BYTES = 64 * 1024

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
    private val nonAndroidPlatformPattern = Regex(
        """\b(iOS|iPhone|iPad|Apple|Xcode|TestFlight|IPA|Swift|Keychain|WebKit)\b""",
        RegexOption.IGNORE_CASE,
    )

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
                if (!isTrustedGitHubApkUrl(apkUrl)) continue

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
        val newerReleases = candidates
            .filter { compareVersions(it.versionName, currentVersion) > 0 }
            .sortedWith { left, right ->
                compareVersions(right.versionName, left.versionName)
            }
        val latest = newerReleases.firstOrNull() ?: return null
        val accumulatedNotes = newerReleases.joinToString("\n\n") { release ->
            "版本 ${release.versionName}\n${release.releaseNotes}"
        }.take(8_000)
        return latest.copy(releaseNotes = accumulatedNotes)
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

    internal fun conciseReleaseNotes(body: String): String {
        val normalized = body.lineSequence()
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
                    it.startsWith("Full Changelog", ignoreCase = true) ||
                    it == "---" ||
                    it.startsWith("对应完整源码", ignoreCase = true) ||
                    it.startsWith("Corresponding source", ignoreCase = true) ||
                    it.startsWith("许可证与第三方声明", ignoreCase = true) ||
                    it.startsWith("License bundle", ignoreCase = true) ||
                    it.startsWith("构建提交", ignoreCase = true) ||
                    it.startsWith("Build commit", ignoreCase = true) ||
                    it.startsWith(
                        "https://github.com/Whitestoe/sues-campus/releases/",
                        ignoreCase = true,
                    ) ||
                    it.startsWith(
                        "https://github.com/Whitestoe/sues-campus/tree/",
                        ignoreCase = true,
                    ) ||
                    nonAndroidPlatformPattern.containsMatchIn(it)
            }
            .toList()
            .dropWhile { heading ->
                heading == "更新内容" || heading == "更新说明" || heading == "更新日志"
            }
        return normalized
            .take(6)
            .joinToString("\n")
            .take(600)
            .ifBlank { "暂无更新说明" }
    }

}

internal fun buildDownloadSources(apkUrl: String): List<String> {
    if (!isTrustedGitHubApkUrl(apkUrl)) return emptyList()
    return buildList {
        add(apkUrl)
        APK_MIRROR_PREFIXES.forEach { prefix -> add(prefix + apkUrl) }
    }
}

private fun isTrustedGitHubApkUrl(value: String): Boolean = runCatching {
    val uri = URI(value)
    uri.scheme == "https" &&
        uri.host.equals("github.com", ignoreCase = true) &&
        uri.path.startsWith(REPOSITORY_DOWNLOAD_PREFIX)
}.getOrDefault(false)

internal fun isTrustedDownloadSource(value: String): Boolean = runCatching {
    val uri = URI(value)
    if (uri.scheme != "https") return@runCatching false
    when (uri.host.lowercase()) {
        "github.com" -> uri.path.startsWith(REPOSITORY_DOWNLOAD_PREFIX)
        "gh-proxy.com", "ghfast.top" -> uri.path.startsWith(MIRROR_GITHUB_PREFIX)
        else -> false
    }
}.getOrDefault(false)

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
    private val workManager = WorkManager.getInstance(application)
    private var checkedThisSession = false
    private var checkJob: Job? = null
    val currentVersionName: String =
        application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()

    var state by mutableStateOf(AndroidUpdateUiState())
        private set

    init {
        viewModelScope.launch {
            workManager.getWorkInfosForUniqueWorkFlow(ANDROID_UPDATE_WORK_NAME).collect { infos ->
                val info = infos.firstOrNull() ?: return@collect
                val release = state.release
                    ?: AndroidUpdateDownloadWorker.releaseFrom(info.progress)
                    ?: AndroidUpdateDownloadWorker.releaseFrom(info.outputData)
                if (
                    release != null &&
                    AndroidReleaseParser.compareVersions(release.versionName, currentVersionName) <= 0
                ) {
                    return@collect
                }
                when (info.state) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                        if (release != null) {
                            state = state.copy(
                                release = release,
                                downloading = true,
                                progress = null,
                                error = null,
                            )
                        }
                    }
                    WorkInfo.State.RUNNING -> {
                        if (release != null) {
                            state = state.copy(
                                release = release,
                                downloading = true,
                                progress = info.progress.getInt(KEY_UPDATE_PROGRESS, 0),
                                error = null,
                            )
                        }
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        val path = info.outputData.getString(KEY_UPDATE_FILE_PATH)
                        val file = path?.let(::File)?.takeIf(File::isFile)
                        if (release != null && file != null) {
                            state = state.copy(
                                release = release,
                                visible = true,
                                downloading = false,
                                progress = 100,
                                readyFile = file,
                                error = null,
                            )
                        }
                    }
                    WorkInfo.State.FAILED -> {
                        if (release != null) {
                            state = state.copy(
                                release = release,
                                visible = true,
                                downloading = false,
                                progress = null,
                                error = info.outputData.getString(KEY_UPDATE_ERROR)
                                    ?: "更新包下载失败",
                            )
                        }
                    }
                    WorkInfo.State.CANCELLED -> {
                        if (state.downloading) {
                            state = state.copy(
                                downloading = false,
                                progress = null,
                                statusMessage = "更新下载已取消",
                            )
                        }
                    }
                }
            }
        }
    }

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
        if (state.downloading) {
            state = state.copy(visible = true)
            return
        }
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
        state = state.copy(
            downloading = true,
            progress = null,
            readyFile = null,
            error = null,
            visible = true,
        )
        val request = OneTimeWorkRequestBuilder<AndroidUpdateDownloadWorker>()
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                20,
                TimeUnit.SECONDS,
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                workDataOf(
                    KEY_UPDATE_VERSION to release.versionName,
                    KEY_UPDATE_APK_NAME to release.apkName,
                    KEY_UPDATE_APK_URL to release.apkUrl,
                    KEY_UPDATE_ASSET_SIZE to release.assetSize,
                    KEY_UPDATE_SHA256 to release.sha256,
                    KEY_UPDATE_NOTES to release.releaseNotes,
                )
            )
            .build()
        workManager.enqueueUniqueWork(
            ANDROID_UPDATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelDownload() {
        workManager.cancelUniqueWork(ANDROID_UPDATE_WORK_NAME)
        state = state.copy(
            downloading = false,
            progress = null,
            statusMessage = "更新下载已取消",
        )
    }

    fun hideDialog() {
        checkJob?.cancel()
        checkJob = null
        state = state.copy(visible = false)
    }

    fun dismiss() = hideDialog()

    fun openFromNotification() {
        if (state.release != null) {
            state = state.copy(visible = true)
        } else {
            checkManually()
        }
    }
}

internal class AndroidUpdateClient(context: Context) {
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
        AndroidUpdateStorage.cleanupExpired(appContext)
    }

    fun shouldCheckAutomatically(now: Long = System.currentTimeMillis()): Boolean =
        now - preferences.getLong("last_check_at", 0L) >= UPDATE_CHECK_INTERVAL_MS

    fun markChecked(now: Long = System.currentTimeMillis()) {
        preferences.edit().putLong("last_check_at", now).apply()
    }

    suspend fun checkForUpdate(): AndroidAppRelease? = withContext(Dispatchers.IO) {
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val currentVersion = packageInfo.versionName ?: return@withContext null
        val freshBody = try {
            fetchReleaseJson()
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            null
        }
        if (freshBody != null) {
            preferences.edit().putString("last_release_json", freshBody).apply()
        }
        val body = freshBody
            ?: preferences.getString("last_release_json", null)
            ?: throw IOException("GitHub Release 检查失败，且没有可用缓存")
        AndroidReleaseParser.latest(body, currentVersion)
    }

    private suspend fun fetchReleaseJson(): String {
        val request = Request.Builder()
            .url(RELEASES_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SUES-Campus-Android-Updater")
            .build()
        var lastError: IOException? = null
        repeat(RELEASE_CHECK_ATTEMPTS) { attempt ->
            try {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("GitHub Release 检查失败：HTTP ${response.code}")
                    }
                    return response.body?.string()
                        ?: throw IOException("GitHub Release 返回空响应")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                lastError = error
                if (attempt < RELEASE_CHECK_ATTEMPTS - 1) {
                    delay(400L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException("GitHub Release 检查失败")
    }

    suspend fun download(
        release: AndroidAppRelease,
        onProgress: suspend (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val sources = buildDownloadSources(release.apkUrl)
        if (sources.isEmpty()) error("更新地址不是受信任的 GitHub Release")

        val updateDir = File(appContext.filesDir, "updates").apply { mkdirs() }
        if (!updateDir.isDirectory) error("无法创建更新缓存目录")
        if (updateDir.usableSpace < release.assetSize + 8L * 1024L * 1024L) {
            error("设备存储空间不足")
        }

        val destination = File(updateDir, release.apkName)
        val temporary = File(updateDir, "${release.apkName}.part")
        if (destination.isFile && verifyDownloadedAsset(destination, release)) {
            onProgress(100)
            return@withContext destination
        }
        destination.delete()
        if (temporary.length() > release.assetSize) temporary.delete()
        if (temporary.length() == release.assetSize) {
            if (verifyDownloadedAsset(temporary, release)) {
                moveIntoPlace(temporary, destination)
                onProgress(100)
                return@withContext destination
            }
            temporary.delete()
        }

        onProgress(
            ((temporary.length() * 100L) / release.assetSize)
                .coerceIn(0L, 99L)
                .toInt()
        )
        var lastError: Throwable? = null
        for (source in sources) {
            try {
                downloadFromSource(source, release, temporary, onProgress)
                if (temporary.length() != release.assetSize) {
                    throw IOException("更新包下载不完整")
                }
                if (!verifyDownloadedAsset(temporary, release)) {
                    temporary.delete()
                    destination.delete()
                    throw SecurityException("更新包 SHA-256 校验失败")
                }
                moveIntoPlace(temporary, destination)
                onProgress(100)
                return@withContext destination
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                temporary.delete()
                destination.delete()
                throw error
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw (lastError as? IOException)
            ?: IOException("所有更新下载地址均不可用", lastError)
    }

    private suspend fun downloadFromSource(
        source: String,
        release: AndroidAppRelease,
        temporary: File,
        onProgress: suspend (Int?) -> Unit,
    ) {
        if (!isTrustedDownloadSource(source)) throw IOException("更新下载地址不受信任")
        val resumeAt = temporary.length()
            .takeIf { it in 1 until release.assetSize }
            ?: 0L
        val request = Request.Builder()
            .url(source)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "SUES-Campus-Android-Updater")
            .apply {
                if (resumeAt > 0L) header("Range", "bytes=$resumeAt-")
            }
            .build()
        val call = http.newCall(request)
        val cancellationHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) call.cancel()
        }
        try {
            call.execute().use { response ->
                val finalHost = response.request.url.host.lowercase()
                if (!isTrustedFinalHost(source, finalHost)) {
                    throw IOException("更新包被重定向到不受信任的地址")
                }
                if (response.code == 416 && resumeAt > 0L) {
                    throw IOException("服务器拒绝断点续传请求")
                }
                if (!response.isSuccessful) {
                    throw IOException("更新包下载失败：HTTP ${response.code}")
                }
                val contentType = response.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                if (contentType == "text/html" || contentType == "text/plain") {
                    throw IOException("下载地址返回了网页而不是 APK")
                }
                val body = response.body ?: throw IOException("更新包返回空响应")
                val actualStart = when (response.code) {
                    206 -> parseContentRangeStart(
                        response.header("Content-Range"),
                        resumeAt,
                        release.assetSize,
                    )
                    200 -> 0L
                    else -> throw IOException("更新包下载返回异常状态：HTTP ${response.code}")
                }
                if (actualStart > release.assetSize) {
                    throw IOException("更新包断点位置无效")
                }
                onProgress(((actualStart * 100L) / release.assetSize).toInt())
                RandomAccessFile(temporary, "rw").use { file ->
                    if (actualStart == 0L) file.setLength(0L)
                    file.seek(actualStart)
                    var received = actualStart
                    var lastProgress = -1
                    body.byteStream().use { input ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            if (received > MAX_APK_BYTES ||
                                received > release.assetSize
                            ) {
                                throw IOException("更新包超过允许大小")
                            }
                            file.write(buffer, 0, count)
                            val progress = ((received * 100L) / release.assetSize)
                                .coerceIn(0L, 100L)
                                .toInt()
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                    if (received != release.assetSize) {
                        throw IOException("更新包下载中断，已保留断点")
                    }
                }
            }
        } finally {
            cancellationHandle?.dispose()
        }
    }

    private fun parseContentRangeStart(
        value: String?,
        requestedStart: Long,
        expectedSize: Long,
    ): Long {
        val match = Regex("""bytes\s+(\d+)-(\d+)/(\d+)""").matchEntire(value.orEmpty())
            ?: throw IOException("断点续传响应缺少有效 Content-Range")
        val start = match.groupValues[1].toLongOrNull()
            ?: throw IOException("断点续传响应格式错误")
        val end = match.groupValues[2].toLongOrNull()
            ?: throw IOException("断点续传响应格式错误")
        val total = match.groupValues[3].toLongOrNull()
            ?: throw IOException("断点续传响应格式错误")
        if (
            start != requestedStart ||
            end < start ||
            total != expectedSize
        ) {
            throw IOException("断点续传响应与当前更新包不匹配")
        }
        return start
    }

    private fun isTrustedFinalHost(source: String, finalHost: String): Boolean {
        val sourceHost = URI(source).host.lowercase()
        return if (sourceHost == "github.com") {
            finalHost == "github.com" || finalHost.endsWith(".githubusercontent.com")
        } else {
            finalHost == sourceHost
        }
    }

    private fun verifyDownloadedAsset(file: File, release: AndroidAppRelease): Boolean =
        runCatching {
            if (file.length() != release.assetSize) return@runCatching false
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).buffered().use { input ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            actual.equals(release.sha256, ignoreCase = true)
        }.getOrDefault(false)

    private fun moveIntoPlace(temporary: File, destination: File) {
        if (!temporary.renameTo(destination)) {
            temporary.copyTo(destination, overwrite = true)
            temporary.delete()
        }
    }

}
