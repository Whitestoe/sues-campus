package com.sues.campusassistant.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChaoxingClientCancellationTest {
    @Test
    fun `cancellation during a course request is rethrown instead of being swallowed as a failed item`() =
        runBlocking {
            val server = MockWebServer()
            server.enqueue(jsonResponse("""{"result":1,"msg":{"name":"同学"}}"""))
            // 两路作业入口都返回空列表，随后考试请求在发出前由 cookieProvider 触发取消。
            server.enqueue(MockResponse().setResponseCode(200).setBody(""))
            server.enqueue(MockResponse().setResponseCode(200).setBody(""))
            server.start()
            val http = clientFor(server)
            try {
                val client = ChaoxingClient(
                    http = http,
                    cookieProvider = { url ->
                        if (url.contains("/exam-ans/")) throw CancellationException("测试取消")
                        "cookie"
                    },
                )
                val failure = runCatching {
                    client.fetch(
                        courses = listOf(testCourse("1")),
                        homeworkUrls = emptyMap(),
                    )
                }.exceptionOrNull()

                assertTrue(
                    "取消异常必须原样抛出，不能降级成空列表或单门课程失败",
                    failure is CancellationException,
                )
                assertEquals("测试取消", failure?.message)
                // 登录态 + 两路作业入口；考试请求被取消前不应再发出。
                assertEquals(3, server.requestCount)
            } finally {
                shutdown(http, server)
            }
        }

    @Test
    fun `cancelling fetch interrupts the in-flight response and stops iterating courses`() =
        runBlocking {
            val server = MockWebServer()
            server.enqueue(jsonResponse("""{"result":1,"msg":{"name":"同学"}}"""))
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody("x".repeat(128 * 1024))
                    .throttleBody(1024, 500, TimeUnit.MILLISECONDS),
            )
            server.start()
            val http = clientFor(server)
            val client = ChaoxingClient(http = http, cookieProvider = { "cookie" })
            val job = launch(Dispatchers.Default) {
                client.fetch(
                    courses = listOf(testCourse("1"), testCourse("2"), testCourse("3")),
                    homeworkUrls = emptyMap(),
                )
            }
            try {
                val loginRequest = withContext(Dispatchers.IO) {
                    server.takeRequest(3, TimeUnit.SECONDS)
                }
                val homeworkRequest = withContext(Dispatchers.IO) {
                    server.takeRequest(3, TimeUnit.SECONDS)
                }
                assertNotNull("应已发出登录态请求", loginRequest)
                assertNotNull("应已发出第一门课程的作业请求", homeworkRequest)

                val cancelStarted = System.nanoTime()
                val cancelledInTime = withTimeoutOrNull(2_000) {
                    job.cancelAndJoin()
                    true
                } ?: false
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cancelStarted)

                assertTrue("取消应立即打断在途 OkHttp 读取，实际耗时 ${elapsedMs}ms", cancelledInTime)
                assertTrue("协程应处于已取消状态", job.isCancelled)
                // 取消后不能继续发考试请求或进入下一门课程。
                delay(200)
                assertEquals(2, server.requestCount)
            } finally {
                job.cancel()
                shutdown(http, server)
            }
        }

    private fun clientFor(server: MockWebServer): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val target = server.url(original.url.encodedPath).newBuilder()
                    .encodedQuery(original.url.encodedQuery)
                    .build()
                chain.proceed(original.newBuilder().url(target).build())
            }
            .build()

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private fun testCourse(id: String) = ChaoxingCourse(
        courseId = id,
        classId = "200$id",
        cpi = "300$id",
        name = "测试课程$id",
        retired = false,
        pageUrl = "",
    )

    private fun shutdown(http: OkHttpClient, server: MockWebServer) {
        http.connectionPool.evictAll()
        http.dispatcher.executorService.shutdown()
        server.shutdown()
    }
}
