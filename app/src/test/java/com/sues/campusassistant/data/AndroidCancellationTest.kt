package com.sues.campusassistant.data

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidCancellationTest {
    @Test
    fun `cancelling download interrupts blocked read and never publishes partial apk`() = runBlocking {
        val server = MockWebServer()
        val temporary = File.createTempFile("update-cancel", ".part")
        val client = OkHttpClient.Builder()
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        try {
            val payload = ByteArray(128 * 1024) { index -> (index % 251).toByte() }
            val release = release(payload)
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(Buffer().write(payload))
                    .throttleBody(4096, 600, TimeUnit.MILLISECONDS)
            )
            server.start()
            val progress = CompletableDeferred<Int>()
            val downloader = AndroidResumableDownloader(
                http = client,
                isTrustedSource = { true },
                isTrustedRedirect = { _, _ -> true },
            )
            val job = launch(Dispatchers.Default) {
                downloader.download(
                    sources = listOf(server.url("/update.apk").toString()),
                    release = release,
                    temporary = temporary,
                    onProgress = { value ->
                        if (value != null && value >= 1 && !progress.isCompleted) progress.complete(value)
                    },
                )
            }

            val observed = withTimeout(5_000) { progress.await() }
            assertTrue(observed in 1..50)
            val cancelStarted = System.nanoTime()
            job.cancelAndJoin()
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cancelStarted)

            assertTrue(job.isCancelled)
            assertTrue("取消应立刻打断阻塞读取，实际耗时 ${elapsedMs}ms", elapsedMs < 1_000)
            assertFalse("取消后不能留下校验通过的 APK", verifyDownloadedAsset(temporary, release))
            assertTrue(
                "取消时未完成下载，不能写入完整长度",
                !temporary.exists() || temporary.length() < payload.size,
            )
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
            server.shutdown()
            temporary.delete()
        }
    }

    @Test
    fun `cancelling update check interrupts blocked response body read`() = runBlocking {
        val server = MockWebServer()
        val client = OkHttpClient.Builder()
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        try {
            val payload = ByteArray(128 * 1024) { index -> (index % 251).toByte() }
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(Buffer().write(payload))
                    .throttleBody(4096, 600, TimeUnit.MILLISECONDS)
            )
            server.start()
            val request = Request.Builder().url(server.url("/releases")).build()
            val job = launch(Dispatchers.Default) {
                executeOkHttpCancellable(client, request)
            }
            val recorded = withContext(Dispatchers.IO) {
                server.takeRequest(3, TimeUnit.SECONDS)
            }
            assertNotNull("请求应已发出并开始接收慢响应", recorded)
            delay(200)

            val cancelStarted = System.nanoTime()
            job.cancelAndJoin()
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cancelStarted)

            assertTrue(job.isCancelled)
            assertTrue("取消应立刻打断阻塞读响应体，实际耗时 ${elapsedMs}ms", elapsedMs < 1_000)
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
            server.shutdown()
        }
    }

    private fun release(payload: ByteArray): AndroidAppRelease {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }
        return AndroidAppRelease(
            versionName = "1.2.2",
            apkName = "SUES-Campus-1.2.2.apk",
            apkUrl = "https://github.com/Whitestoe/sues-campus/releases/download/" +
                "android-v1.2.2/SUES-Campus-1.2.2.apk",
            assetSize = payload.size.toLong(),
            sha256 = digest,
            releaseNotes = "",
        )
    }
}
