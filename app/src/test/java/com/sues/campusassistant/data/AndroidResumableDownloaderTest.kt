package com.sues.campusassistant.data

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class AndroidResumableDownloaderTest {
    @Test
    fun `已有部分文件时发送 Range 并从断点续写`() = runBlocking {
        val server = MockWebServer()
        val temporary = File.createTempFile("update-resume", ".part")
        try {
            val payload = payload()
            val resumeAt = payload.size / 2
            temporary.writeBytes(payload.copyOfRange(0, resumeAt))
            val release = release(payload)
            server.enqueue(
                MockResponse()
                    .setBody(Buffer().write(payload.copyOfRange(resumeAt, payload.size)))
                    .setResponseCode(206)
                    .addHeader(
                        "Content-Range",
                        "bytes $resumeAt-${payload.lastIndex}/${payload.size}",
                    ),
            )
            server.start()

            AndroidResumableDownloader(
                http = OkHttpClient(),
                isTrustedSource = { true },
                isTrustedRedirect = { _, _ -> true },
            ).download(
                sources = listOf(server.url("/update.apk").toString()),
                release = release,
                temporary = temporary,
                onProgress = {},
            )

            assertArrayEquals(payload, temporary.readBytes())
            assertEquals("bytes=$resumeAt-", server.takeRequest().getHeader("Range"))
        } finally {
            temporary.delete()
            server.shutdown()
        }
    }

    @Test
    fun `服务器忽略 Range 时从头覆盖临时文件`() = runBlocking {
        val server = MockWebServer()
        val temporary = File.createTempFile("update-restart", ".part")
        try {
            val payload = payload()
            temporary.writeBytes(ByteArray(256) { 7 })
            val release = release(payload)
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            server.start()

            AndroidResumableDownloader(
                http = OkHttpClient(),
                isTrustedSource = { true },
                isTrustedRedirect = { _, _ -> true },
            ).download(
                sources = listOf(server.url("/update.apk").toString()),
                release = release,
                temporary = temporary,
                onProgress = {},
            )

            assertArrayEquals(payload, temporary.readBytes())
            assertEquals("bytes=256-", server.takeRequest().getHeader("Range"))
        } finally {
            temporary.delete()
            server.shutdown()
        }
    }

    @Test
    fun `首个下载源失败后切换到镜像源`() = runBlocking {
        val server = MockWebServer()
        val temporary = File.createTempFile("update-mirror", ".part")
        try {
            val payload = payload()
            val release = release(payload)
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            server.start()

            AndroidResumableDownloader(
                http = OkHttpClient(),
                isTrustedSource = { true },
                isTrustedRedirect = { _, _ -> true },
            ).download(
                sources = listOf(
                    server.url("/primary.apk").toString(),
                    server.url("/mirror.apk").toString(),
                ),
                release = release,
                temporary = temporary,
                onProgress = {},
            )

            assertArrayEquals(payload, temporary.readBytes())
            assertEquals(2, server.requestCount)
        } finally {
            temporary.delete()
            server.shutdown()
        }
    }

    @Test
    fun `SHA-256 不匹配时删除临时文件`() = runBlocking {
        val server = MockWebServer()
        val temporary = File.createTempFile("update-invalid", ".part")
        try {
            val payload = payload()
            val release = release(payload).copy(sha256 = "0".repeat(64))
            server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))
            server.start()

            val downloader = AndroidResumableDownloader(
                http = OkHttpClient(),
                isTrustedSource = { true },
                isTrustedRedirect = { _, _ -> true },
            )
            assertThrows(SecurityException::class.java) {
                runBlocking {
                    downloader.download(
                        sources = listOf(server.url("/update.apk").toString()),
                        release = release,
                        temporary = temporary,
                        onProgress = {},
                    )
                }
            }
            assertFalse(temporary.exists())
        } finally {
            temporary.delete()
            server.shutdown()
        }
    }

    @Test
    fun `Content-Range 必须匹配请求起点和文件总大小`() {
        assertEquals(128L, parseContentRangeStart("bytes 128-255/1024", 128, 1024))
        assertThrows(IOException::class.java) {
            parseContentRangeStart("bytes 1-255/1024", 128, 1024)
        }
        assertThrows(IOException::class.java) {
            parseContentRangeStart("bytes 128-255/2048", 128, 1024)
        }
    }

    private fun payload(): ByteArray = ByteArray(256 * 1024 + 37) { index ->
        (index % 251).toByte()
    }

    private fun release(payload: ByteArray): AndroidAppRelease {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }
        return AndroidAppRelease(
            versionName = "1.1.1",
            apkName = "SUES-Campus-1.1.1.apk",
            apkUrl = "https://github.com/Whitestoe/sues-campus/releases/download/" +
                "android-v1.1.1/SUES-Campus-1.1.1.apk",
            assetSize = payload.size.toLong(),
            sha256 = digest,
            releaseNotes = "",
        )
    }
}
