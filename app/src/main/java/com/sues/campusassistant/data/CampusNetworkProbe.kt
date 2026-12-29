package com.sues.campusassistant.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 检测当前网络能否直接访问校内教务入口。
 *
 * 这里只发起不带 Cookie 的只读请求，不携带账号、会话或其他业务数据。
 */
object CampusNetworkProbe {
    private const val PROBE_URL = "https://jxfw.sues.edu.cn/student/login"
    private const val PROBE_HOST = "jxfw.sues.edu.cn"
    private const val USER_AGENT = "SUES-Campus-Network-Probe/1.0"

    private val client = OkHttpProvider.shared.newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        val head = runCatching { request("HEAD") }.getOrNull()
        when {
            head != null && isReachableResponse(head.status, head.host) -> true
            head?.status == 405 || head?.status == 501 ->
                runCatching { request("GET") }
                    .getOrNull()
                    ?.let { isReachableResponse(it.status, it.host) } == true
            else -> false
        }
    }

    private fun request(method: String): ProbeResponse {
        val request = Request.Builder()
            .url(PROBE_URL)
            .header("User-Agent", USER_AGENT)
            .method(method, null)
            .build()
        return client.newCall(request).execute().use { response ->
            ProbeResponse(
                status = response.code,
                host = response.request.url.host,
            )
        }
    }

    internal fun isReachableResponse(status: Int, host: String): Boolean =
        host.equals(PROBE_HOST, ignoreCase = true) && status in 200..399

    private data class ProbeResponse(val status: Int, val host: String)
}
