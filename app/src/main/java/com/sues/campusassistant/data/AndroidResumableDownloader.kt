package com.sues.campusassistant.data

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URI
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import okhttp3.OkHttpClient
import okhttp3.Request

internal const val MAX_APK_BYTES = 100L * 1024L * 1024L
internal const val BUFFER_BYTES = 64 * 1024

internal class AndroidResumableDownloader(
    private val http: OkHttpClient,
    private val isTrustedSource: (String) -> Boolean = ::isTrustedDownloadSource,
    private val isTrustedRedirect: (String, String) -> Boolean = ::isTrustedFinalHost,
) {
    suspend fun download(
        sources: List<String>,
        release: AndroidAppRelease,
        temporary: File,
        onProgress: suspend (Int?) -> Unit,
    ): File {
        if (sources.isEmpty()) error("没有可用的更新下载地址")
        var lastError: Throwable? = null
        for (source in sources) {
            try {
                downloadFromSource(source, release, temporary, onProgress)
                if (temporary.length() != release.assetSize) {
                    throw IOException("更新包下载不完整")
                }
                if (!verifyDownloadedAsset(temporary, release)) {
                    temporary.delete()
                    throw SecurityException("更新包 SHA-256 校验失败")
                }
                return temporary
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                temporary.delete()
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
        if (!isTrustedSource(source)) throw IOException("更新下载地址不受信任")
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
                if (!isTrustedRedirect(source, finalHost)) {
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
                            if (received > MAX_APK_BYTES || received > release.assetSize) {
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
}

internal fun parseContentRangeStart(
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
    if (start != requestedStart || end < start || total != expectedSize) {
        throw IOException("断点续传响应与当前更新包不匹配")
    }
    return start
}

internal fun isTrustedFinalHost(source: String, finalHost: String): Boolean {
    val sourceHost = URI(source).host.lowercase()
    return if (sourceHost == "github.com") {
        finalHost == "github.com" || finalHost.endsWith(".githubusercontent.com")
    } else {
        finalHost == sourceHost
    }
}

internal fun verifyDownloadedAsset(file: File, release: AndroidAppRelease): Boolean =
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
        digest.digest().joinToString("") { "%02x".format(it) }
            .equals(release.sha256, ignoreCase = true)
    }.getOrDefault(false)
