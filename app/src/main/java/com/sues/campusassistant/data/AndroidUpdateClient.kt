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
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.sues.campusassistant.L10n
import com.sues.campusassistant.R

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
private const val RELEASE_CHECK_ATTEMPTS = 3

data class AndroidAppRelease(
    val versionName: String,
    val apkName: String,
    val apkUrl: String,
    val assetSize: Long,
    val sha256: String,
    val releaseNotes: String,
)

internal object AndroidReleaseParser {
    private const val VERSION_TOKEN = """(\d+\.\d+\.\d+(?:-test\.\d+)?)"""
    private val tagPattern = Regex("""^android-v$VERSION_TOKEN$""")
    private val apkPattern = Regex("""^SUES-Campus-$VERSION_TOKEN\.apk$""")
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
                if (release.optBoolean("draft")) continue

                val tagName = release.optString("tag_name")
                val versionName = tagPattern.matchEntire(tagName)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?: continue
                val testVersion = isTestVersion(versionName)
                if (testVersion != release.optBoolean("prerelease")) continue
                if (testVersion && !isTestVersion(currentVersion)) continue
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
        val leftVersion = parseVersion(left)
        val rightVersion = parseVersion(right)
        for (index in 0..2) {
            val comparison = leftVersion.numbers[index].compareTo(rightVersion.numbers[index])
            if (comparison != 0) return comparison
        }
        return when {
            leftVersion.testNumber == null && rightVersion.testNumber == null -> 0
            leftVersion.testNumber == null -> 1
            rightVersion.testNumber == null -> -1
            else -> leftVersion.testNumber.compareTo(rightVersion.testNumber)
        }
    }

    fun isTestVersion(value: String): Boolean = value.contains("-test.", ignoreCase = true)

    private fun findApkAsset(assets: JSONArray, versionName: String) =
        (0 until assets.length())
            .mapNotNull(assets::optJSONObject)
            .firstOrNull { asset ->
                val name = asset.optString("name")
                val match = apkPattern.matchEntire(name) ?: return@firstOrNull false
                match.groupValues[1] == versionName
            }

    private fun parseVersion(value: String): ParsedVersion {
        val match = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-test\.(\d+))?$""")
            .matchEntire(value.trim())
        if (match == null) return ParsedVersion(listOf(0L, 0L, 0L), null)
        return ParsedVersion(
            numbers = listOf(
                match.groupValues[1].toLongOrNull() ?: 0L,
                match.groupValues[2].toLongOrNull() ?: 0L,
                match.groupValues[3].toLongOrNull() ?: 0L,
            ),
            testNumber = match.groupValues[4].takeIf(String::isNotBlank)?.toLongOrNull(),
        )
    }

    private data class ParsedVersion(
        val numbers: List<Long>,
        val testNumber: Long?,
    )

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
            .ifBlank { L10n.str(R.string.str_0546) }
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
                                    ?: L10n.str(R.string.str_0547),
                            )
                        }
                    }
                    WorkInfo.State.CANCELLED -> {
                        if (state.downloading) {
                            state = state.copy(
                                downloading = false,
                                progress = null,
                                statusMessage = L10n.str(R.string.str_0548),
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
                        L10n.str(R.string.str_0728, currentVersionName)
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
                    error = L10n.str(R.string.str_0549),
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
            statusMessage = L10n.str(R.string.str_0550),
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
    private val http = OkHttpProvider.shared.newBuilder()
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
            ?: throw IOException(L10n.str(R.string.str_0551))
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
                return executeCancellable(request)
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                lastError = error
                if (attempt < RELEASE_CHECK_ATTEMPTS - 1) {
                    delay(400L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException(L10n.str(R.string.str_0553))
    }

    private suspend fun executeCancellable(request: Request): String =
        executeOkHttpCancellable(http, request)

    suspend fun download(
        release: AndroidAppRelease,
        onProgress: suspend (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val sources = buildDownloadSources(release.apkUrl)
        if (sources.isEmpty()) error(L10n.str(R.string.str_0554))

        val updateDir = File(appContext.filesDir, "updates").apply { mkdirs() }
        if (!updateDir.isDirectory) error(L10n.str(R.string.str_0555))
        if (updateDir.usableSpace < release.assetSize + 8L * 1024L * 1024L) {
            error(L10n.str(R.string.str_0556))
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
        AndroidResumableDownloader(http).download(
            sources = sources,
            release = release,
            temporary = temporary,
            onProgress = onProgress,
        )
        moveIntoPlace(temporary, destination)
        onProgress(100)
        destination
    }

    private fun moveIntoPlace(temporary: File, destination: File) {
        if (!temporary.renameTo(destination)) {
            temporary.copyTo(destination, overwrite = true)
            temporary.delete()
        }
    }

}

/**
 * OkHttp 官方的 suspend + enqueue 取消模式：协程取消时立即 cancel Call，
 * 让阻塞的连接/读 body 立刻抛出并关闭资源，而不是等阻塞结束才触发回调。
 */
internal suspend fun executeOkHttpCancellable(
    http: OkHttpClient,
    request: Request,
): String = suspendCancellableCoroutine { continuation ->
    val call = http.newCall(request)
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            if (!continuation.isActive) {
                response.close()
                return
            }
            try {
                response.use { res ->
                    if (!res.isSuccessful) {
                        throw IOException("GitHub Release 检查失败：HTTP ${res.code}")
                    }
                    val body = res.body?.string()
                        ?: throw IOException(L10n.str(R.string.str_0552))
                    if (continuation.isActive) continuation.resume(body)
                }
            } catch (error: Throwable) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
    })
}
