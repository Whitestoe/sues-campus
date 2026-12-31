package com.sues.campusassistant.data

import android.util.Log
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.model.UjingSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 运行中订单的三态结果：Unknown 表示无法确认，不等于“确认没有订单”。 */
sealed class RunningOrderState {
    data class Known(val order: LaundryOrder?) : RunningOrderState()
    data object Unknown : RunningOrderState()
}

class UjingClient {
    private val http: OkHttpClient get() = sharedHttp
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun sendCode(phone: String) {
        val request = Request.Builder()
            .url(
                url(
                    "/api/v1/captcha",
                    mapOf(
                        "mobile" to phone,
                        "sessionId" to "AFS_SWITCH_OFF",
                        "sig" to "AFS_SWITCH_OFF",
                        "token" to "AFS_SWITCH_OFF",
                        "type" to "1",
                    ),
                )
            )
            .headersMap(loginHeaders())
            .get()
            .build()
        val root = execute(request)
        requireSuccess(root, "验证码发送失败")
    }

    suspend fun login(phone: String, code: String): UjingSession {
        val body = JSONObject()
            .put("captcha", code)
            .put("mobile", phone)
            .toString()
            .toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(url("/api/v1/login"))
            .headersMap(loginHeaders())
            .post(body)
            .build()
        val root = execute(request)
        requireSuccess(root, "U净登录失败")
        val token = root.optJSONObject("data")?.optString("token").orEmpty()
        if (token.isBlank()) throw UjingException("U净登录未返回 token")
        return UjingSession(token = token, phone = phone, savedAt = System.currentTimeMillis())
    }

    suspend fun fetchRunningOrder(session: UjingSession): LaundryOrder? =
        (fetchRunningOrderState(session) as? RunningOrderState.Known)?.order

    suspend fun fetchRunningOrderState(session: UjingSession): RunningOrderState {
        val request = Request.Builder()
            .url(url("/api/v1/orders/running"))
            .headersMap(businessHeaders(session.token))
            .get()
            .build()
        val root = execute(request)
        requireSuccess(root, "读取洗衣订单失败", authenticated = true)
        if (!UjingResponseParser.hasRunningList(root)) return RunningOrderState.Unknown
        val orderId = UjingResponseParser.runningOrderId(root)
            ?: return RunningOrderState.Known(null)
        val detail = Request.Builder()
            .url(
                url(
                    "/api/v1/orders/$orderId/detail",
                    mapOf("additional" to "price"),
                )
            )
            .headersMap(businessHeaders(session.token))
            .get()
            .build()
        val detailRoot = execute(detail)
        requireSuccess(detailRoot, "读取洗衣订单详情失败", authenticated = true)
        var order = UjingResponseParser.orderDetail(detailRoot) ?: return RunningOrderState.Unknown
        if (order.kind == UjingUsageKind.OTHER) {
            val deviceId = UjingResponseParser.orderDeviceId(detailRoot)
            if (!deviceId.isNullOrBlank()) {
                val type = try {
                    fetchDeviceType(session, deviceId)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
                type?.let {
                    order = order.copy(
                        deviceTypeId = it.first ?: order.deviceTypeId,
                        deviceTypeName = it.second ?: order.deviceTypeName,
                    )
                }
            }
        }
        return RunningOrderState.Known(order)
    }

    private suspend fun fetchDeviceType(
        session: UjingSession,
        deviceId: String,
    ): Pair<Int?, String?> {
        val request = Request.Builder()
            .url(
                url(
                    "/api/v1/app/washer/devices/program/info",
                    mapOf("deviceId" to deviceId),
                )
            )
            .headersMap(businessHeaders(session.token))
            .get()
            .build()
        val root = execute(request)
        requireSuccess(root, "读取设备类型失败", authenticated = true)
        return UjingResponseParser.deviceType(root)
    }

    suspend fun fetchHistory(
        session: UjingSession,
        now: Long = System.currentTimeMillis(),
    ): List<UjingUsageRecord> {
        val cutoff = now - HISTORY_DAYS * 24 * 60 * 60 * 1_000L
        val records = mutableListOf<UjingUsageRecord>()
        for (page in 1..MAX_HISTORY_PAGES) {
            val request = Request.Builder()
                .url(
                    url(
                        "/api/v1/orders/history",
                        mapOf("page" to page.toString(), "size" to HISTORY_PAGE_SIZE.toString()),
                    )
                )
                .headersMap(businessHeaders(session.token))
                .get()
                .build()
            val root = execute(request)
            requireSuccess(root, "读取 U净洗衣/烘干历史失败", authenticated = true)
            if (!UjingResponseParser.hasHistoryRows(root)) {
                throw UjingException("U净返回了无法识别的数据")
            }
            val batch = UjingResponseParser.history(root)
            records += batch.filter { it.createdAt >= cutoff }
            if (batch.size < HISTORY_PAGE_SIZE || batch.any { it.createdAt < cutoff }) break
        }
        val targets = records.distinctBy(UjingUsageRecord::id)
            .sortedByDescending(UjingUsageRecord::createdAt)
            .take(MAX_DETAIL_RECORDS)
        val startedAt = System.currentTimeMillis()
        // 订单详情逐单查询，限制并发以压缩弱网等待；任一请求明确失效时取消其余请求。
        val detailPermits = Semaphore(4)
        val amounts = coroutineScope {
            targets.map { record ->
                async {
                    val orderId = record.id.removePrefix("W")
                    try {
                        detailPermits.withPermit { fetchWasherAmount(session, orderId) }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: UjingException) {
                        if (error.authorizationFailure) throw error
                        null
                    } catch (_: IOException) {
                        null
                    }
                }
            }.awaitAll()
        }
        Log.i(
            "UjingTiming",
            "washt detail ${targets.size} orders in ${System.currentTimeMillis() - startedAt}ms",
        )
        return targets.mapIndexed { index, record ->
            record.copy(amount = amounts[index], amountUnit = "元")
        }
    }

    suspend fun fetchWaterHistory(
        session: UjingSession,
        now: Long = System.currentTimeMillis(),
    ): List<UjingUsageRecord> {
        val cutoff = now - HISTORY_DAYS * 24 * 60 * 60 * 1_000L
        val records = mutableListOf<UjingUsageRecord>()
        for (page in 0 until MAX_HISTORY_PAGES) {
            val skip = page * HISTORY_PAGE_SIZE
            val body = JSONObject()
                .put("skip", skip)
                .put("limit", HISTORY_PAGE_SIZE)
                .toString()
                .toRequestBody(jsonMedia)
            val request = Request.Builder()
                .url(url("/api/v1/water/waterOrderList"))
                .headersMap(businessHeaders(session.token))
                .post(body)
                .build()
            val root = execute(request)
            requireSuccess(root, "读取 U净饮水记录失败", authenticated = true)
            if (!UjingResponseParser.hasHistoryRows(root)) {
                throw UjingException("U净返回了无法识别的数据")
            }
            val batch = UjingResponseParser.waterHistory(root)
            records += batch.filter { it.createdAt >= cutoff }
            if (batch.size < HISTORY_PAGE_SIZE || batch.any { it.createdAt < cutoff }) break
        }
        return records.distinctBy(UjingUsageRecord::id)
            .sortedByDescending(UjingUsageRecord::createdAt)
    }

    private suspend fun fetchWasherAmount(session: UjingSession, orderId: String): BigDecimal? {
        val request = Request.Builder()
            .url(
                url(
                    "/api/v1/orders/$orderId/detail",
                    mapOf("additional" to "price"),
                )
            )
            .headersMap(businessHeaders(session.token))
            .get()
            .build()
        val root = execute(request)
        requireSuccess(root, "读取 U净订单金额失败", authenticated = true)
        return UjingResponseParser.orderAmount(root)
    }

    private suspend fun execute(request: Request): JSONObject =
        suspendCancellableCoroutine { continuation ->
            val call = http.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val result = runCatching {
                            response.use { parseResponse(it) }
                        }
                        if (!continuation.isActive) return
                        result.fold(
                            onSuccess = { continuation.resume(it) },
                            onFailure = { continuation.resumeWithException(it) },
                        )
                    }
                }
            )
        }

    private fun parseResponse(response: Response): JSONObject {
        val body = response.body?.string().orEmpty()
        val root = runCatching { JSONObject(body) }.getOrElse {
            throw UjingException(
                if (response.isSuccessful) "U净返回了无法识别的数据" else "HTTP ${response.code}"
            )
        }
        if (!response.isSuccessful) {
            throw UjingException(
                root.optString("message")
                    .ifBlank { root.optString("reason") }
                    .ifBlank { "HTTP ${response.code}" },
                authorizationFailure = response.code == 401,
            )
        }
        return root
    }

    private fun requireSuccess(
        root: JSONObject,
        fallback: String,
        authenticated: Boolean = false,
    ) {
        val code = root.optInt("code", 0)
        if (code == 0 || code == 200) return
        val message = root.optString("message")
            .ifBlank { root.optString("reason") }
        throw UjingException(
            message.ifBlank { "$fallback（code=$code）" },
            authorizationFailure = isUjingAuthorizationFailure(
                code = code,
                message = message,
                authenticated = authenticated,
            ),
        )
    }

    private fun url(path: String, query: Map<String, String> = emptyMap()): HttpUrl {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host("phoenix.ujing.online")
            .addPathSegments(path.trimStart('/'))
        query.forEach(builder::addQueryParameter)
        return builder.build()
    }

    private fun loginHeaders(): Map<String, String> = mapOf(
        "x-app-code" to "ZI",
        "x-app-version" to "2.4.3",
        "User-Agent" to USER_AGENT,
        "x-mobile-brand" to "apple",
        "x-mobile-model" to "iPhone14,5",
        "x-user-geo" to "-180.000000,-180.000000",
        "Content-Type" to "application/json",
    )

    private fun businessHeaders(token: String): Map<String, String> = mapOf(
        "x-app-code" to "BI",
        "x-app-version" to "2.4.2",
        "weex-version" to "1.1.30",
        "User-Agent" to USER_AGENT,
        "x-mobile-brand" to "apple",
        "x-mobile-model" to "iPhone14,5",
        "x-user-geo" to "-180.000000,-180.000000",
        "Content-Type" to "application/json",
        "Authorization" to "Bearer $token",
    )

    private fun Request.Builder.headersMap(headers: Map<String, String>): Request.Builder =
        apply { headers.forEach { (name, value) -> header(name, value) } }

    private companion object {
        val sharedHttp: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
        const val USER_AGENT = "U jing/2.4.3 (iPhone; iOS 17.3; Scale/3.00)"
        const val HISTORY_PAGE_SIZE = 30
        const val MAX_HISTORY_PAGES = 10
        const val HISTORY_DAYS = 30L
        const val MAX_DETAIL_RECORDS = 60
    }
}

class UjingException(
    override val message: String,
    val authorizationFailure: Boolean = false,
) : IOException(message)

private val UJING_AUTH_FAILURE_MARKERS = listOf(
    "登录已失效",
    "登录失效",
    "登录过期",
    "登录已过期",
    "登录状态失效",
    "登录状态已失效",
    "未登录",
    "请重新登录",
    "会话失效",
    "会话过期",
    "会话已过期",
    "token失效",
    "token 失效",
    "token过期",
    "token 过期",
    "token无效",
    "token 无效",
    "token已失效",
    "token 已失效",
    "token已过期",
    "token 已过期",
)

/**
 * 只有明确的鉴权失败才允许调用方清理会话；业务失败（如订单不存在、服务繁忙）
 * 必须保留登录状态。登录/验证码接口没有已有会话可失效，额外传入 [authenticated]。
 */
internal fun isUjingAuthorizationFailure(
    code: Int,
    message: String,
    authenticated: Boolean = true,
): Boolean {
    if (code == 401) return true
    if (!authenticated || message.isBlank()) return false
    val normalized = message.lowercase(Locale.ROOT)
    return UJING_AUTH_FAILURE_MARKERS.any { it in normalized }
}

internal object UjingResponseParser {
    private fun JSONObject.runningRows(): JSONArray? =
        data()?.optJSONArray("items")
            ?: dataAsArray()
            ?: optJSONArray("data")
            ?: optJSONArray("items")

    fun hasRunningList(root: JSONObject): Boolean = root.runningRows() != null

    fun runningOrderId(root: JSONObject): String? {
        val rows = root.runningRows()
        if (rows == null) return null
        for (index in 0 until rows.length()) {
            val orderId = rows.optJSONObject(index)?.value("orderId")
            if (!orderId.isNullOrBlank()) return orderId
        }
        return null
    }

    fun orderDetail(root: JSONObject, fetchedAt: Long = System.currentTimeMillis()): LaundryOrder? {
        val data = root.data() ?: root
        val orderId = data.value("orderId") ?: return null
        val device = data.optJSONObject("device")
        return LaundryOrder(
            orderId = orderId,
            status = data.intValue("status"),
            statusRemark = data.optString("statusRemark"),
            workMinutes = data.intValue("workTime"),
            remainSeconds = data.intValue("remainTime").coerceAtLeast(0),
            washStartTime = data.optString("washStartTime").takeIf(String::isNotBlank)
                ?: data.optString("userClickWashStartTime").takeIf(String::isNotBlank),
            createAt = data.optString("createAt").takeIf(String::isNotBlank),
            deviceNo = data.optString("deviceNo").takeIf(String::isNotBlank),
            storeName = data.optString("storeName").takeIf(String::isNotBlank),
            deviceTypeId = data.intValueOrNull("deviceTypeId")
                ?: device?.intValueOrNull("deviceTypeId"),
            deviceTypeName = data.optString("deviceTypeName").takeIf(String::isNotBlank)
                ?: data.optString("customDeviceType").takeIf(String::isNotBlank)
                ?: device?.optString("deviceTypeName")?.takeIf(String::isNotBlank),
            fetchedAt = fetchedAt,
        )
    }

    fun orderDeviceId(root: JSONObject): String? {
        val data = root.data() ?: root
        return data.value("deviceId")
            ?: data.optJSONObject("device")?.value("deviceId")
    }

    fun deviceType(root: JSONObject): Pair<Int?, String?> {
        val data = root.data() ?: root
        val device = data.optJSONObject("device")
        return (data.intValueOrNull("deviceTypeId")
            ?: device?.intValueOrNull("deviceTypeId")) to
            (data.optString("deviceTypeName").takeIf(String::isNotBlank)
                ?: data.optString("customDeviceType").takeIf(String::isNotBlank)
                ?: device?.optString("deviceTypeName")?.takeIf(String::isNotBlank))
    }

    private fun JSONObject.historyRows(): JSONArray? =
        optJSONArray("data")
            ?: optJSONObject("data")?.optJSONArray("items")
            ?: optJSONArray("items")

    fun hasHistoryRows(root: JSONObject): Boolean = root.historyRows() != null

    fun history(root: JSONObject): List<UjingUsageRecord> {
        val rows = root.historyRows() ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val orderId = row.value("orderId") ?: continue
                val createdAt = parseTime(row.optString("createAt")) ?: continue
                val deviceType = row.optString("deviceTypeName")
                add(
                    UjingUsageRecord(
                        id = "W$orderId",
                        kind = washerKind(deviceType),
                        title = listOfNotNull(
                            row.optString("deviceNo").takeIf(String::isNotBlank)
                                ?.let { "${it}号" },
                            deviceType.takeIf(String::isNotBlank),
                        ).joinToString(" · ").ifBlank { "洗衣设备" },
                        storeName = row.optString("storeName").takeIf(String::isNotBlank),
                        createdAt = createdAt,
                        statusText = washerStatusName(row.intValue("status")),
                        amount = null,
                        amountUnit = "元",
                    )
                )
            }
        }.sortedByDescending(UjingUsageRecord::createdAt)
    }

    fun waterHistory(root: JSONObject): List<UjingUsageRecord> {
        val rows = root.historyRows() ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val id = row.value("id")
                    ?: row.value("orderId")
                    ?: continue
                val createdAt = parseTime(row.optString("createAt")) ?: continue
                val no = row.optString("no").takeIf(String::isNotBlank)
                val payment = row.optString("payment").toBigDecimalOrNull()
                val unit = row.optString("unit").takeIf(String::isNotBlank).orEmpty()
                add(
                    UjingUsageRecord(
                        id = "D$id",
                        kind = UjingUsageKind.WATER,
                        title = no?.let { "${it}号饮水机" } ?: "饮水设备",
                        storeName = row.optString("storeName").takeIf(String::isNotBlank),
                        createdAt = createdAt,
                        statusText = row.optString("payModeName")
                            .takeIf(String::isNotBlank) ?: "饮水记录",
                        amount = payment,
                        amountUnit = unit.ifBlank { "元" },
                    )
                )
            }
        }.sortedByDescending(UjingUsageRecord::createdAt)
    }

    private fun parseTime(raw: String): Long? {
        val value = raw.trim()
        if (value.isBlank()) return null
        return runCatching { Instant.parse(value).toEpochMilli() }
            .recoverCatching {
                LocalDateTime.parse(value.replace(' ', 'T'))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
            .recoverCatching {
                LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
            .getOrNull()
    }

    private fun JSONObject.data(): JSONObject? = optJSONObject("data")

    private fun JSONObject.dataAsArray(): JSONArray? =
        if (opt("data") is JSONArray) optJSONArray("data") else null

    private fun JSONObject.value(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return opt(key)?.toString()?.trim()?.takeIf(String::isNotBlank)
    }

    private fun JSONObject.intValue(key: String): Int {
        val raw = opt(key)?.toString().orEmpty()
        return raw.toIntOrNull() ?: raw.toDoubleOrNull()?.toInt() ?: 0
    }

    private fun JSONObject.intValueOrNull(key: String): Int? {
        val raw = opt(key)?.toString().orEmpty()
        return raw.toIntOrNull() ?: raw.toDoubleOrNull()?.toInt()
    }

    fun orderAmount(root: JSONObject): BigDecimal? {
        val data = root.data() ?: root
        return sequenceOf("payPrice", "payment", "totalPayment")
            .mapNotNull { key -> data.optString(key).toBigDecimalOrNull() }
            .firstOrNull { it.signum() > 0 }
    }

    private fun washerKind(deviceType: String): UjingUsageKind = when {
        "烘干" in deviceType || "干衣" in deviceType -> UjingUsageKind.DRY
        "饮水" in deviceType || "开水" in deviceType || "水机" in deviceType ->
            UjingUsageKind.WATER
        deviceType.isNotBlank() -> UjingUsageKind.WASH
        else -> UjingUsageKind.OTHER
    }

    private fun washerStatusName(status: Int): String = when (status) {
        10 -> "已预约"
        20 -> "已支付"
        21 -> "启动中"
        22 -> "自洁启动中"
        24 -> "正在投放洗衣液"
        29 -> "退单保护"
        30 -> "自洁中"
        35 -> "自洁完成"
        40 -> "运行中"
        50 -> "订单完成"
        51 -> "超时未支付"
        52 -> "启动失败"
        53 -> "订单已取消"
        54 -> "超时未启动"
        60, 61 -> "故障中"
        else -> "状态 $status"
    }
}
