package com.sues.campusassistant.data

import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.PerfectCampusSession
import com.sues.campusassistant.model.TransactionCategory
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class PendingLogin(
    val deviceId: String,
    val sessionId: String,
    val appKey: String,
)

class CampusException(message: String) : Exception(message)

class PerfectCampusClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun beginLogin(deviceId: String): PendingLogin {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
        val publicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        val response = postJson(
            LOGIN_BASE + "exchangeSecretkey.action",
            JSONObject().put("key", publicKey),
        )
        val info = JSONObject(decryptRsa(response, keyPair))
        val sessionId = info.optString("session").takeIf { it.isNotBlank() }
            ?: throw CampusException("完美校园未返回有效会话")
        val appKey = info.optString("key").take(24)
        if (appKey.length != 24) throw CampusException("完美校园返回了无效的会话密钥")
        return PendingLogin(deviceId, sessionId, appKey)
    }

    fun sendCode(pending: PendingLogin, phone: String) {
        val payload = JSONObject()
            .put("action", "registAndLogin")
            .put("deviceId", pending.deviceId)
            .put("mobile", phone)
            .put("requestMethod", "cam_iface46/gainMatrixCaptcha.action")
            .put("type", "sms")
        requireSuccess(postEncrypted("gainMatrixCaptcha.action", payload, pending), "验证码发送失败")
    }

    fun loginWithSms(pending: PendingLogin, phone: String, code: String): PerfectCampusSession {
        val payload = JSONObject()
            .put("appCode", "M002")
            .put("deviceId", pending.deviceId)
            .put("netWork", "wifi")
            .put("qudao", "guanwang")
            .put("requestMethod", "cam_iface46/registerUsersByTelAndLoginNew.action")
            .put("shebeixinghao", "sues-campus")
            .put("sms", code)
            .put("systemType", "android")
            .put("telephoneInfo", "14")
            .put("telephoneModel", "SUES Campus")
            .put("mobile", phone)
            .put("type", "2")
            .put("wanxiaoVersion", 10558101)
        val result = postEncrypted("registerUsersByTelAndLoginNew.action", payload, pending)
        requireSuccess(result, "短信登录失败")
        return session(pending, phone, result)
    }

    fun loginWithPassword(pending: PendingLogin, phone: String, password: String): PerfectCampusSession {
        val passwords = password.map { encryptTripleDes(it.toString(), pending.appKey, TRIPLE_DES_IV) }
        val payload = JSONObject()
            .put("appCode", "M002")
            .put("deviceId", pending.deviceId)
            .put("netWork", "wifi")
            .put("password", JSONArray(passwords))
            .put("qudao", "guanwang")
            .put("requestMethod", "cam_iface46/loginnew.action")
            .put("shebeixinghao", "sues-campus")
            .put("systemType", "android")
            .put("telephoneInfo", "14")
            .put("telephoneModel", "SUES Campus")
            .put("type", "1")
            .put("userName", phone)
            .put("wanxiaoVersion", 10558101)
        val result = postEncrypted("loginnew.action", payload, pending)
        requireSuccess(result, "密码登录失败")
        return session(pending, phone, result)
    }

    fun fetchCard(session: PerfectCampusSession): CampusCard {
        val result = cardRequest(session, "XYK_BASE_INFO", JSONObject())
        val card = CampusCardParser.parse(result, System.currentTimeMillis())
        val today = LocalDate.now()
        val params = JSONObject()
            .put("beginDate", today.withDayOfMonth(1).toString())
            .put("endDate", today.toString())
            .put("beginIndex", 0)
            .put("count", 100)
        // 明细接口单独故障时仍保留已成功读取的余额。
        val transactions = runCatching {
            CampusCardParser.parseTransactions(
                cardRequest(session, "XYK_TRADE_DETAIL", params)
            )
        }.getOrDefault(emptyList())
        return card.copy(transactions = transactions)
    }

    fun probeCloudPaymentSession(session: PerfectCampusSession): String {
        val url = CLOUD_PAYMENT_BASE.toHttpUrl().newBuilder()
            .addQueryParameter("customerId", session.schoolCustomerId.orEmpty())
            .addQueryParameter("systemType", "android")
            .addQueryParameter("UAinfo", "wanxiao")
            .addQueryParameter("versioncode", "10558101")
            .addQueryParameter("token", session.sessionId)
            .build()
        val client = OkHttpClient.Builder()
            .followRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        client.newCall(
            Request.Builder()
                .url(url)
                .header("User-Agent", WEB_USER_AGENT)
                .header("X-Requested-With", "com.newcapec.mobile.ncp")
                .get()
                .build()
        ).execute().use { response ->
            val cookieNames = response.headers("Set-Cookie")
                .map { it.substringBefore('=') }
                .distinct()
                .joinToString(",")
            val cookieValues = response.headers("Set-Cookie")
                .map { it.substringBefore(';') }
                .toMutableList()
            val location = response.header("Location").orEmpty()
            val sessionCookie = response.headers("Set-Cookie")
                .firstOrNull { it.startsWith("SESSION=") }
                ?.substringBefore(';')
                .orEmpty()
            if (response.code !in 300..399 || location.isBlank() || sessionCookie.isBlank()) {
                return "status=${response.code} cookies=$cookieNames locationPresent=${location.isNotBlank()}"
            }
            val nextUrl = url.resolve(location) ?: return "resolve=false"
            val page = client.newCall(
                Request.Builder()
                    .url(nextUrl)
                    .header("Cookie", sessionCookie)
                    .header("User-Agent", WEB_USER_AGENT)
                    .header("X-Requested-With", "com.newcapec.mobile.ncp")
                    .get()
                    .build()
            ).execute().use {
                cookieValues += it.headers("Set-Cookie").map { cookie -> cookie.substringBefore(';') }
                it.body?.string().orEmpty()
            }
            val cookieHeader = cookieValues.distinct().joinToString("; ")
            val title = Regex("""<title[^>]*>(.*?)</title>""", RegexOption.IGNORE_CASE)
                .find(page)
                ?.groupValues
                ?.getOrNull(1)
                .orEmpty()
                .trim()
            val payIds = Regex("""payProId[=/](\d+)""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.groupValues[1] }
                .distinct()
                .take(10)
                .joinToString(",")
            val schoolCodes = Regex("""schoolcode[=/](\d+)""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.groupValues[1] }
                .distinct()
                .take(10)
                .joinToString(",")
            val links = Regex("""href=["']([^"']+)""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.groupValues[1] }
                .distinct()
                .take(20)
                .joinToString(" | ")
            val plain = page
                .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<[^>]+>"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .take(2200)
            val scripts = Regex("""<script[^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.groupValues[1].replace(Regex("""\s+"""), " ").trim() }
                .filter(String::isNotBlank)
                .joinToString(" || ")
                .take(3500)
            val scriptSources = Regex("""<script[^>]+src=["']([^"']+)""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.groupValues[1] }
                .distinct()
                .joinToString(" | ")
            val inputs = Regex("""<input\b[^>]*>""", RegexOption.IGNORE_CASE)
                .findAll(page)
                .map { it.value }
                .filter {
                    Regex("""(?:id|name)=["'](?:customer|school|pay|user|account)""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(it)
                }
                .take(30)
                .joinToString(" | ")
            val projects = client.newCall(
                Request.Builder()
                    .url(CLOUD_PAYMENT_PROJECTS)
                    .header("Cookie", cookieHeader)
                    .header("User-Agent", WEB_USER_AGENT)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Accept", "application/json")
                    .header(
                        "Referer",
                        "https://h5cloud.17wanxiao.com:18443/CloudPayment/bill/type.do",
                    )
                    .get()
                    .build()
            ).execute().use { it.body?.string().orEmpty() }
            val campusResponse = client.newCall(
                Request.Builder()
                    .url(CLOUD_PAYMENT_CAMPUS)
                    .header("Cookie", cookieHeader)
                    .header("User-Agent", WEB_USER_AGENT)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Accept", "application/json")
                    .header(
                        "Referer",
                        "https://h5cloud.17wanxiao.com:18443/CloudPayment/bill/type.do",
                    )
                    .get()
                    .build()
            ).execute().use { it.body?.string().orEmpty() }
            val roomProbeUrl = CLOUD_PAYMENT_ROOMS.toHttpUrl().newBuilder()
                .addQueryParameter("payProId", "1104")
                .addQueryParameter("schoolcode", session.schoolCustomerId.orEmpty())
                .addQueryParameter("optype", "2")
                .addQueryParameter("areaid", "1")
                .addQueryParameter("buildid", "0")
                .addQueryParameter("unitid", "0")
                .addQueryParameter("levelid", "0")
                .addQueryParameter("businesstype", "2")
                .build()
            val roomProbe = client.newCall(
                Request.Builder()
                    .url(roomProbeUrl)
                    .header("Cookie", cookieHeader)
                    .header("User-Agent", WEB_USER_AGENT)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Accept", "application/json")
                    .header(
                        "Referer",
                        "https://h5cloud.17wanxiao.com:18443/CloudPayment/bill/type.do",
                    )
                    .get()
                    .build()
            ).execute().use { it.body?.string().orEmpty() }
            val projectText = runCatching {
                val root = JSONObject(projects)
                val list = root.optJSONArray("payprolist") ?: JSONArray()
                (0 until list.length()).mapNotNull(list::optJSONObject)
                    .take(20)
                    .joinToString(",") { item ->
                        val keys = listOf(
                            "id", "payproname", "txcode", "interurl", "schoolcode",
                            "amtflag", "payamt", "subid",
                        )
                        keys.joinToString(";") { key ->
                            "$key=${item.opt(key)?.toString().orEmpty()}"
                        }
                    }
            }.getOrDefault("parseError=${projects.take(300)}")
            return "status=302 locationPath=${nextUrl.encodedPath} page=${page.length} title=$title payIds=$payIds schoolcodes=$schoolCodes inputs=$inputs projects=$projectText campus=$campusResponse rooms=$roomProbe links=$links scriptSrcs=$scriptSources text=$plain scripts=$scripts"
        }
    }

    private fun session(
        pending: PendingLogin,
        phone: String,
        loginResult: JSONObject,
    ): PerfectCampusSession {
        val user = runCatching {
            val encrypted = loginResult.optString("data")
                .replace("\r", "")
                .replace("\n", "")
                .trim()
            val plain = decryptTripleDes(encrypted, pending.appKey, TRIPLE_DES_IV)
            JSONObject(plain).optJSONObject("user") ?: JSONObject(plain)
        }.getOrNull()
        return PerfectCampusSession(
            deviceId = pending.deviceId,
            sessionId = pending.sessionId,
            appKey = pending.appKey,
            phone = phone,
            studentNo = user?.optString("authStuNo")
                ?.takeUnless { it == "null" || it.isBlank() }
                ?: user?.optString("studentNo")?.takeUnless { it == "null" || it.isBlank() },
            schoolCustomerId = user?.optString("customId")
                ?.takeUnless { it == "null" || it.isBlank() }
                ?: user?.optString("customerId")?.takeUnless { it == "null" || it.isBlank() },
            savedAt = System.currentTimeMillis(),
        )
    }

    private fun postEncrypted(path: String, payload: JSONObject, pending: PendingLogin): JSONObject {
        val encrypted = encryptTripleDes(payload.toString(), pending.appKey, TRIPLE_DES_IV)
        val upload = JSONObject()
            .put("session", pending.sessionId)
            .put("data", encrypted)
        val body = upload.toString()
        return executeJson(
            Request.Builder()
                .url(LOGIN_BASE + path)
                .header("User-Agent", USER_AGENT)
                .header("campusSign", sha256(body))
                .post(body.toRequestBody(jsonType))
                .build()
        )
    }

    private fun cardRequest(session: PerfectCampusSession, method: String, param: JSONObject): JSONObject {
        val body = FormBody.Builder()
            .add("token", session.sessionId)
            .add("method", method)
            .add("param", param.toString())
            .build()
        val result = executeJson(
            Request.Builder()
                .url(CARD_URL)
                .header("User-Agent", WEB_USER_AGENT)
                .header("Referer", "https://server.17wanxiao.com/YKT_Interface/v2/index.html?utm_source=app&utm_medium=card&UAinfo=wanxiao")
                .post(body)
                .build()
        )
        requireSuccess(result, "校园卡查询失败")
        return result
    }

    private fun postJson(url: String, body: JSONObject): String = executeText(
        Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .post(body.toString().toRequestBody(jsonType))
            .build()
    )

    private fun executeJson(request: Request) = JSONObject(executeText(request))

    private fun executeText(request: Request): String {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw CampusException("完美校园服务暂不可用（HTTP ${response.code}）")
            }
            if (text.isBlank()) throw CampusException("完美校园返回了空响应")
            return text
        }
    }

    private fun decryptRsa(value: String, keyPair: KeyPair): String {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.DECRYPT_MODE, keyPair.private)
        return String(cipher.doFinal(Base64.getDecoder().decode(value.trim())), Charsets.UTF_8)
    }

    private fun decryptTripleDes(value: String, key: String, iv: String): String {
        val cipher = Cipher.getInstance("DESede/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key.toByteArray(Charsets.UTF_8), "DESede"),
            IvParameterSpec(iv.toByteArray(Charsets.UTF_8)),
        )
        return String(cipher.doFinal(Base64.getDecoder().decode(value)), Charsets.UTF_8)
    }

    private fun requireSuccess(value: JSONObject, fallback: String) {
        val success = value.optBoolean("result_", value.optString("result_") == "true")
        if (!success) {
            val message = value.optString("message_").ifBlank {
                value.optString("message").ifBlank { fallback }
            }
            throw CampusException(message)
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private const val LOGIN_BASE = "https://app.17wanxiao.com/campus/cam_iface46/"
        private const val CARD_URL = "https://server.17wanxiao.com/YKT_Interface/xyk"
        private const val CLOUD_PAYMENT_BASE =
            "https://h5cloud.17wanxiao.com:18443/CloudPayment/user/pay.do"
        private const val CLOUD_PAYMENT_PROJECTS =
            "https://h5cloud.17wanxiao.com:18443/CloudPayment/bill/querySelfPayList.do"
        private const val CLOUD_PAYMENT_CAMPUS =
            "https://h5cloud.17wanxiao.com:18443/CloudPayment/bill/getCampus.do"
        private const val CLOUD_PAYMENT_ROOMS =
            "https://h5cloud.17wanxiao.com:18443/CloudPayment/user/getRoom.do"
        private const val TRIPLE_DES_IV = "66666666"
        private const val USER_AGENT = "Dalvik/2.1.0 (Linux; U; Android 14; SUES Campus)"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

        internal fun encryptTripleDes(value: String, key: String, iv: String): String {
            val cipher = Cipher.getInstance("DESede/CBC/PKCS5Padding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key.toByteArray(Charsets.UTF_8), "DESede"),
                IvParameterSpec(iv.toByteArray(Charsets.UTF_8)),
            )
            return Base64.getEncoder().encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)))
        }
    }
}

object CampusCardParser {
    private val dateText = Regex("""\d{4}[-/年]\d{1,2}[-/月]\d{1,2}|\d{1,2}[-/月]\d{1,2}""")

    fun parse(value: JSONObject, fetchedAt: Long): CampusCard {
        val body = bodyObject(value)
        val main = decimal(body, "mainFare") ?: BigDecimal.ZERO
        val subsidy = decimal(body, "subsidyFare") ?: BigDecimal.ZERO
        return CampusCard(
            balance = decimal(body, "balance", "cardBalance", "money") ?: main.add(subsidy),
            cardNumber = text(body, "outid", "cardNo", "cardNumber"),
            expiresOn = text(body, "nouseDate", "expireDate", "validDate"),
            transactions = emptyList(),
            fetchedAt = fetchedAt,
        )
    }

    fun parseTransactions(value: JSONObject): List<CardTransaction> {
        val body = bodyValue(value)
        val rows = when (body) {
            is JSONArray -> body
            is JSONObject -> firstArray(body, "items", "list", "rows", "data", "details") ?: JSONArray()
            else -> JSONArray()
        }
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val time = text(row, "businessopdt", "opdt", "tradeTime", "transTime", "time", "date")
                ?: rowString(row) { dateText.containsMatchIn(it) }
                .orEmpty()
            val descriptions = listOf(
                text(row, "accdscrp"),
                text(row, "description"),
                text(row, "termName"),
                text(row, "dscrp", "place", "merchant", "name", "summary", "tradeName"),
            ).filterNotNull()
                .map(String::trim)
                .filter { it.isNotBlank() && it != "#" }
                .distinct()
            val place = descriptions.joinToString(" · ")
                .ifBlank {
                    rowString(row) { !dateText.containsMatchIn(it) && !it.toBigDecimalOrNull().isNumeric() }
                        ?: "校园卡交易"
                }
            val rawAmount = findAmount(row)
            val isExpense = isExpense(row, rawAmount)
            val amount = rawAmount?.let { if (isExpense) it.abs().negate() else it.abs() }
            val category = TransactionClassifier.classify(place, isExpense, row.toString())
            if (time.isBlank() && place == "校园卡交易" && amount == null) null
            else CardTransaction(time, place, amount, category, isExpense)
        }
    }

    private fun isExpense(row: JSONObject, amount: BigDecimal?): Boolean {
        val flag = row.opt("flag")?.takeUnless { it == JSONObject.NULL }?.toString()
        if (flag != null) {
            when (flag.lowercase()) {
                "true", "1", "expense", "debit" -> return true
                "false", "0", "income", "credit" -> return false
            }
        }
        val opfare = row.optString("opfare").trim()
        if (opfare.startsWith("-") || opfare.startsWith("+-")) return true
        if (opfare.startsWith("+")) return false
        return amount?.signum() == -1
    }

    private fun findAmount(row: JSONObject): BigDecimal? {
        val explicit = decimal(
            row,
            "tranamt", "tranAmt", "transAmount", "amount", "money", "paymoney",
            "tradeMoney", "tradeAmount", "consumeAmount", "opfare", "je",
        )
        if (explicit != null) return explicit
        val keys = row.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lower = key.lowercase()
            if (
                listOf("amt", "amount", "money", "fee", "fare", "price", "je", "金额").any(lower::contains) &&
                listOf("balance", "remain", "left", "available", "card").none(lower::contains)
            ) {
                parseDecimal(row.opt(key))?.let { return it }
            }
        }
        return null
    }

    private fun rowString(row: JSONObject, predicate: (String) -> Boolean): String? {
        val keys = row.keys()
        while (keys.hasNext()) {
            val value = row.opt(keys.next())?.toString()?.trim() ?: continue
            if (value.isNotBlank() && value.length <= 120 && predicate(value)) return value
        }
        return null
    }

    private fun bodyObject(value: JSONObject): JSONObject = (bodyValue(value) as? JSONObject) ?: value

    private fun bodyValue(value: JSONObject): Any? {
        val raw = value.opt("body") ?: return value.opt("data")
        if (raw is String) {
            return runCatching {
                val trimmed = raw.trim()
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            }.getOrNull()
        }
        return raw.takeUnless { it == JSONObject.NULL }
    }

    private fun firstArray(value: JSONObject, vararg names: String): JSONArray? =
        names.firstNotNullOfOrNull(value::optJSONArray)

    private fun text(value: JSONObject, vararg names: String): String? =
        names.firstNotNullOfOrNull { name ->
            value.opt(name)?.takeUnless { it == JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() }
        }

    private fun decimal(value: JSONObject, vararg names: String): BigDecimal? =
        names.firstNotNullOfOrNull { name -> parseDecimal(value.opt(name)) }
}

object TransactionClassifier {
    fun classify(place: String, isExpense: Boolean, raw: String = ""): TransactionCategory {
        val text = "$place $raw"
        return when {
            listOf("电费", "购电", "电控", "电表", "宿舍电").any(text::contains) ->
                TransactionCategory.ELECTRICITY
            listOf("水费", "热水", "开水", "饮水", "洗浴", "淋浴").any(text::contains) ->
                TransactionCategory.WATER
            listOf("食堂", "餐厅", "餐饮", "食品", "饭", "面", "粉", "饮", "奶茶", "咖啡", "面包", "水果")
                .any(text::contains) -> TransactionCategory.FOOD
            !isExpense -> TransactionCategory.RECHARGE
            else -> TransactionCategory.OTHER
        }
    }
}

private fun parseDecimal(value: Any?): BigDecimal? {
    if (value == null || value == JSONObject.NULL) return null
    val text = value.toString().replace(",", "").trim()
    return Regex("""-?\d+(?:\.\d+)?""").find(text)?.value?.toBigDecimalOrNull()
}

private fun BigDecimal?.isNumeric(): Boolean = this != null
