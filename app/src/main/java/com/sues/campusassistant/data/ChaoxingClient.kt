package com.sues.campusassistant.data

import android.util.Log
import android.webkit.CookieManager
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ChaoxingSessionExpiredException(message: String) : Exception(message)
class ChaoxingVerificationRequiredException(val verifyUrl: String) :
    Exception("学习通要求完成安全验证")
class ChaoxingDataUnavailableException(message: String) : Exception(message)

data class ChaoxingCourse(
    val courseId: String,
    val classId: String,
    val cpi: String,
    val name: String,
    val retired: Boolean,
    val pageUrl: String = "",
)

/** 一次成功拉取的 (课程, 类型) 范围；只有该范围内的旧数据才允许被替换。 */
data class ChaoxingScope(
    val course: String,
    val kind: LearningItemKind,
)

/**
 * 一次学习通抓取的可信结果。未知/失败的范围没有进入 [trustedScopes]，
 * 合并时必须保留旧缓存，而不能当成“确实为空”。
 */
data class ChaoxingFetchResult(
    val displayName: String,
    val items: List<LearningItem>,
    val trustedScopes: Set<ChaoxingScope>,
    val attemptedCourses: Set<String>,
    val isCourseListComplete: Boolean,
    val hasUnknownScopes: Boolean,
) {
    fun mergedSnapshot(
        existing: LearningSnapshot?,
        now: Long = System.currentTimeMillis(),
    ): LearningSnapshot {
        val mergedItems = buildList {
            existing?.items
                ?.filterNot { item ->
                    ChaoxingScope(item.course, item.kind) in trustedScopes ||
                        (isCourseListComplete && item.course !in attemptedCourses)
                }
                ?.let(::addAll)
            addAll(items)
        }
            .distinctBy { listOf(it.kind, it.id, it.course, it.title) }
            .sortedWith(
                compareBy<LearningItem> { if (it.active) 0 else 1 }
                    .thenBy { it.kind.ordinal }
                    .thenByDescending { it.detail }
            )
        return LearningSnapshot(
            displayName = displayName.ifBlank { existing?.displayName.orEmpty() },
            items = mergedItems,
            fetchedAt = now,
        )
    }
}

class ChaoxingClient(
    private val http: OkHttpClient,
    private val cookieProvider: (String) -> String,
) {
    constructor() : this(
        http = sharedHttp,
        cookieProvider = { url -> CookieManager.getInstance().getCookie(url).orEmpty() },
    )

    suspend fun fetch(
        courses: List<ChaoxingCourse>? = null,
        homeworkUrls: Map<String, String> = emptyMap(),
        onProgress: (String) -> Unit = {},
    ): ChaoxingFetchResult {
        onProgress("验证学习通登录状态")
        val displayName = fetchDisplayName()
        onProgress("读取学习通课程")
        val allCourses = (courses ?: fetchCourses()).filterNot(ChaoxingCourse::retired)
        val activeCourses = allCourses.take(20)
        val attemptedCourses = activeCourses.map { it.name }.toSet()
        // 旧快照里未被尝试的课程，只有在课程列表完整时才说明它们已不在当前课程中。
        val isCourseListComplete = allCourses.size <= 20
        val trustedScopes = mutableSetOf<ChaoxingScope>()
        var unknownCount = 0
        val items = mutableListOf<LearningItem>()
        fun record(courseName: String, kind: LearningItemKind, fetched: List<LearningItem>?) {
            if (fetched == null) {
                unknownCount += 1
            } else {
                trustedScopes += ChaoxingScope(courseName, kind)
                items += fetched
            }
        }
        activeCourses.forEachIndexed { index, course ->
            currentCoroutineContext().ensureActive()
            val prefix = "[${index + 1}/${activeCourses.size}] ${course.name}"
            onProgress("$prefix · 作业")
            record(
                course.name,
                LearningItemKind.HOMEWORK,
                perCourse(course.name) { fetchHomework(course, homeworkUrls[course.identityKey()]) },
            )
            onProgress("$prefix · 考试")
            record(course.name, LearningItemKind.EXAM, perCourse(course.name) { fetchExams(course) })
            onProgress("$prefix · 签到")
            record(course.name, LearningItemKind.SIGN_IN, perCourse(course.name) { fetchSignIns(course) })
        }
        if (activeCourses.isEmpty() || trustedScopes.isEmpty()) {
            throw ChaoxingDataUnavailableException("学习通返回的数据无法识别")
        }
        return ChaoxingFetchResult(
            displayName = displayName,
            items = items
                .distinctBy { listOf(it.kind, it.id, it.course, it.title) }
                .sortedWith(
                    compareBy<LearningItem> { if (it.active) 0 else 1 }
                        .thenBy { it.kind.ordinal }
                        .thenByDescending { it.detail }
                ),
            trustedScopes = trustedScopes.toSet(),
            attemptedCourses = attemptedCourses,
            isCourseListComplete = isCourseListComplete,
            hasUnknownScopes = unknownCount > 0,
        )
    }

    suspend fun fetchCurrentCourses(): List<ChaoxingCourse> =
        fetchCourses().filterNot(ChaoxingCourse::retired)

    suspend fun fetchDisplayName(): String {
        val root = JSONObject(
            get("https://sso.chaoxing.com/apis/login/userLogin4Uname.do")
        )
        if (root.optInt("result") != 1) {
            throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
        }
        return root.optJSONObject("msg")?.optString("name").orEmpty()
    }

    private suspend fun fetchCourses(): List<ChaoxingCourse> {
        val currentBody = postForm(
            "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/courselistdata",
            mapOf(
                "courseType" to "1",
                "courseFolderId" to "0",
                "query" to "",
                "superstarClass" to "0",
            ),
            referer = "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction",
        )
        val currentCourses = ChaoxingParser.parseCourseListHtml(currentBody)
        if (currentCourses.isNotEmpty()) return currentCourses

        val url = "https://mooc1-api.chaoxing.com/mycourse/backclazzdata".toHttpUrl()
            .newBuilder()
            .addQueryParameter("view", "json")
            .addQueryParameter("rss", "1")
            .addQueryParameter("pageSize", "100")
            .addQueryParameter("pageIndex", "1")
            .build()
        val courseBody = get(url.toString(), referer = "https://i.chaoxing.com/base?ws=1")
        val root = JSONObject(courseBody)
        if (root.optInt("result") != 1) {
            throw ChaoxingSessionExpiredException("学习通课程列表需要重新登录")
        }
        return ChaoxingParser.parseCourses(root)
    }

    private suspend fun fetchHomework(course: ChaoxingCourse, resolvedUrl: String?): List<LearningItem>? {
        val candidates = buildList {
            resolvedUrl?.takeIf(String::isNotBlank)?.let(::add)
            add(workListUrl("https://mooc1.chaoxing.com/mooc2/work/list", course, true))
            add(workListUrl("https://mooc1.chaoxing.com/work/list", course, false))
        }.distinct()
        var confirmedEmpty = false
        for (url in candidates) {
            val html = try {
                get(url, referer = course.pageUrl.ifBlank { courseReferer(course) })
            } catch (error: CancellationException) {
                throw error
            } catch (error: ChaoxingSessionExpiredException) {
                throw error
            } catch (error: ChaoxingVerificationRequiredException) {
                throw error
            } catch (error: Exception) {
                // 候选 URL 逐个兜底：换下一个入口，同时记录原因便于排查解析规则失效。
                Log.w("ChaoxingClient", "作业列表入口不可用：$url", error)
                continue
            }
            if (html.contains("passport2.chaoxing.com")) {
                throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
            }
            val items = ChaoxingParser.parseHomeworkOrNull(
                html = html,
                courseName = course.name,
                baseUrl = url,
            )
            if (items != null) {
                if (items.isNotEmpty()) return items
                // 至少有一个入口被确认解析为空；其余入口失败时仍可相信为空。
                confirmedEmpty = true
            }
        }
        return if (confirmedEmpty) emptyList() else null
    }

    private suspend fun fetchExams(course: ChaoxingCourse): List<LearningItem>? {
        val url = courseUrl("https://mooc1.chaoxing.com/exam-ans/mooc2/exam/exam-list", course)
        val html = get(url, referer = courseReferer(course))
        if (html.contains("passport2.chaoxing.com")) {
            throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
        }
        return ChaoxingParser.parseExamsOrNull(
            html = html,
            courseName = course.name,
            baseUrl = url,
        )
    }

    private suspend fun fetchSignIns(course: ChaoxingCourse): List<LearningItem>? {
        val url = "https://mobilelearn.chaoxing.com/v2/apis/active/student/activelist"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("fid", "0")
            .addQueryParameter("courseId", course.courseId)
            .addQueryParameter("classId", course.classId)
            .addQueryParameter("_", System.currentTimeMillis().toString())
            .build()
        val root = JSONObject(get(url.toString(), referer = courseReferer(course)))
        if (root.optInt("result") != 1) return null
        val data = root.optJSONObject("data") ?: return null
        if (data.optJSONArray("activeList") == null) return null
        return ChaoxingParser.parseSignIns(root, course.name)
    }

    private fun courseUrl(base: String, course: ChaoxingCourse): String =
        base.toHttpUrl().newBuilder()
            .addQueryParameter("courseid", course.courseId)
            .addQueryParameter("clazzid", course.classId)
            .addQueryParameter("cpi", course.cpi)
            .addQueryParameter("ut", "s")
            .addQueryParameter("t", System.currentTimeMillis().toString())
            .build()
            .toString()

    private fun workListUrl(
        base: String,
        course: ChaoxingCourse,
        useCamelCase: Boolean,
    ): String {
        val courseKey = if (useCamelCase) "courseId" else "courseid"
        val classKey = if (useCamelCase) "classId" else "clazzid"
        return base.toHttpUrl().newBuilder()
            .addQueryParameter(courseKey, course.courseId)
            .addQueryParameter(classKey, course.classId)
            .addQueryParameter("cpi", course.cpi)
            .addQueryParameter("ut", "s")
            .build()
            .toString()
    }

    private fun courseReferer(course: ChaoxingCourse): String =
        "https://mooc2-ans.chaoxing.com/mooc2-ans/mycourse/stu".toHttpUrl()
            .newBuilder()
            .addQueryParameter("courseid", course.courseId)
            .addQueryParameter("clazzid", course.classId)
            .addQueryParameter("cpi", course.cpi)
            .addQueryParameter("ut", "s")
            .build()
            .toString()

    private suspend fun get(
        url: String,
        referer: String = "https://i.chaoxing.com/",
    ): String {
        currentCoroutineContext().ensureActive()
        val cookie = cookieProvider(url)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", PC_USER_AGENT)
            .header("Accept", "application/json, text/html, */*")
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .apply { if (cookie.isNotBlank()) header("Cookie", cookie) }
            .get()
            .build()
        val response = execute(request)
        if (response.code == 401 || response.code == 403) {
            throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
        }
        if (
            response.code == 202 ||
            response.url.contains("antispider", ignoreCase = true)
        ) {
            throw ChaoxingVerificationRequiredException(response.url)
        }
        if (!response.isSuccessful) error("学习通服务暂不可用（HTTP ${response.code}）")
        if (
            response.body.contains("passport2.chaoxing.com") &&
            (response.body.contains("fanyalogin") || response.body.contains("name=\"uname\""))
        ) {
            throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
        }
        return response.body
    }

    private suspend fun postForm(
        url: String,
        fields: Map<String, String>,
        referer: String,
    ): String {
        currentCoroutineContext().ensureActive()
        val cookie = cookieProvider(url)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", PC_USER_AGENT)
            .header("Accept", "text/html, */*")
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .apply { if (cookie.isNotBlank()) header("Cookie", cookie) }
            .post(
                FormBody.Builder().apply {
                    fields.forEach { (key, value) -> add(key, value) }
                }.build()
            )
            .build()
        val response = execute(request)
        if (response.code == 401 || response.code == 403) {
            throw ChaoxingSessionExpiredException("学习通登录已失效，请重新登录")
        }
        if (!response.isSuccessful) error("学习通课程列表暂不可用（HTTP ${response.code}）")
        return response.body
    }

    /**
     * 用 enqueue + suspendCancellableCoroutine 取代阻塞的 execute：
     * 协程/Worker 被取消时立即 cancel OkHttp Call，正在读取的响应也会中断。
     */
    private suspend fun execute(request: Request): ChaoxingHttpResult =
        suspendCancellableCoroutine { continuation ->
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
                            val result = ChaoxingHttpResult(
                                code = res.code,
                                url = res.request.url.toString(),
                                body = res.body?.string().orEmpty(),
                                isSuccessful = res.isSuccessful,
                            )
                            if (continuation.isActive) continuation.resume(result)
                        }
                    } catch (error: Throwable) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
                }
            })
        }

    private suspend fun perCourse(
        courseName: String,
        block: suspend () -> List<LearningItem>?,
    ): List<LearningItem>? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: ChaoxingSessionExpiredException) {
            throw error
        } catch (error: ChaoxingVerificationRequiredException) {
            throw error
        } catch (error: Exception) {
            // 单门课程的解析失败不应拖垮整轮同步，但要留下可诊断的日志。
            Log.w("ChaoxingClient", "课程「$courseName」拉取失败，已跳过", error)
            null
        }

    private companion object {
        // 连接池和调度线程由 OkHttpClient 持有，客户端实例应复用同一份。
        val sharedHttp: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .callTimeout(35, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
        const val PC_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
    }
}

private data class ChaoxingHttpResult(
    val code: Int,
    val url: String,
    val body: String,
    val isSuccessful: Boolean,
)

fun ChaoxingCourse.identityKey(): String =
    "${courseId}_${classId}_${cpi}"

object ChaoxingParser {
    fun parseCourses(root: JSONObject): List<ChaoxingCourse> {
        val channels = root.optJSONArray("channelList") ?: JSONArray()
        return buildList {
            for (index in 0 until channels.length()) {
                val channel = channels.optJSONObject(index) ?: continue
                val content = channel.optJSONObject("content") ?: continue
                val course = content.optJSONObject("course") ?: continue
                val data = course.optJSONArray("data")?.optJSONObject(0) ?: continue
                val courseId = firstText(
                    data.optString("courseId"),
                    data.optString("id"),
                    channel.optString("key"),
                )
                val classId = firstText(
                    content.optString("id"),
                    channel.optString("key"),
                    data.optString("classId"),
                )
                if (courseId.isBlank() || classId.isBlank()) continue
                add(
                    ChaoxingCourse(
                        courseId = courseId,
                        classId = classId,
                        cpi = firstText(content.optString("cpi"), data.optString("cpi")),
                        name = firstText(
                            data.optString("name"),
                            data.optString("courseName"),
                            "课程 $courseId",
                        ),
                        retired = content.optInt("isretire") == 1,
                        pageUrl = coursePageUrl(courseId, classId, firstText(content.optString("cpi"), data.optString("cpi"))),
                    )
                )
            }
        }.distinctBy { it.courseId to it.classId }
    }

    fun parseHomework(html: String, courseName: String, baseUrl: String): List<LearningItem> =
        parseHomeworkOrNull(html, courseName, baseUrl).orEmpty()

    fun parseExams(html: String, courseName: String, baseUrl: String): List<LearningItem> =
        parseExamsOrNull(html, courseName, baseUrl).orEmpty()

    /** 列表无法识别时返回 null（未知），与“确认没有待办”的空列表区分。 */
    fun parseHomeworkOrNull(html: String, courseName: String, baseUrl: String): List<LearningItem>? =
        parseListRowsOrNull(html, LearningItemKind.HOMEWORK, courseName, baseUrl)

    fun parseExamsOrNull(html: String, courseName: String, baseUrl: String): List<LearningItem>? =
        parseListRowsOrNull(html, LearningItemKind.EXAM, courseName, baseUrl)

    fun parseCourseListHtml(
        html: String,
        now: LocalDate = LocalDate.now(),
    ): List<ChaoxingCourse> {
        val cardPattern = Regex(
            """<div\b[^>]*class=["'][^"']*\bcourse\b[^"']*\bclearfix\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        val starts = cardPattern.findAll(html).map { it.range.first }.toList()
        return starts.mapIndexedNotNull { index, start ->
            val end = starts.getOrNull(index + 1) ?: html.length
            val block = html.substring(start, end)
            val rawUrl = decodeEntities(
                Regex("""href=["']([^"']*stucoursemiddle[^"']*)["']""", RegexOption.IGNORE_CASE)
                    .find(block)
                    ?.groupValues
                    ?.getOrNull(1)
                    .orEmpty()
                    .replace("&amp;", "&")
            )
            val url = when {
                rawUrl.startsWith("//") -> "https:$rawUrl"
                rawUrl.startsWith("/") -> "https://mooc1.chaoxing.com$rawUrl"
                else -> rawUrl
            }.toHttpUrlOrNull() ?: return@mapIndexedNotNull null
            val courseId = url.queryParameter("courseid").orEmpty()
            val classId = url.queryParameter("clazzid").orEmpty()
            if (courseId.isBlank() || classId.isBlank()) return@mapIndexedNotNull null
            val name = decodeEntities(
                Regex(
                    """<span\b[^>]*class=["'][^"']*course-name[^"']*["'][^>]*title=["']([^"']+)["']""",
                    RegexOption.IGNORE_CASE,
                ).find(block)?.groupValues?.getOrNull(1).orEmpty()
            )
            if (name.isBlank()) return@mapIndexedNotNull null
            val dateMatch = Regex(
                """开课时间[:：]\s*(\d{4}-\d{2}-\d{2})\s*[～~]\s*(\d{4}-\d{2}-\d{2})"""
            ).find(block)
            val startDate = dateMatch?.groupValues?.getOrNull(1)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val endDate = dateMatch?.groupValues?.getOrNull(2)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val current = if (startDate != null && endDate != null) {
                !endDate.isBefore(now.minusDays(30)) && !startDate.isBefore(now.minusMonths(7))
            } else {
                false
            }
            if (!current) return@mapIndexedNotNull null
            ChaoxingCourse(
                courseId = courseId,
                classId = classId,
                cpi = url.queryParameter("cpi").orEmpty(),
                name = name.take(80),
                retired = false,
                pageUrl = url.toString(),
            )
        }.distinctBy { it.courseId to it.classId }.toList()
    }

    fun parseSignIns(root: JSONObject, courseName: String): List<LearningItem> {
        val list = root.optJSONObject("data")?.optJSONArray("activeList") ?: JSONArray()
        val now = System.currentTimeMillis()
        return buildList {
            for (index in 0 until list.length()) {
                val item = list.optJSONObject(index) ?: continue
                if (item.optInt("activeType") != 2) continue
                val statusCode = item.optInt("status")
                val start = epochMillis(item.opt("startTime"))
                val end = epochMillis(item.opt("endTime"))
                val referenceTime = end.takeIf { it > 0 } ?: start
                if (
                    statusCode != 1 &&
                    (referenceTime == 0L || referenceTime < now - SIGN_IN_HISTORY_MS)
                ) {
                    continue
                }
                val type = signType(item.optInt("otherId"), item.optInt("ifphoto"))
                val active = statusCode == 1
                add(
                    LearningItem(
                        id = firstText(item.optString("id"), item.optString("activeId"), "$courseName-$index"),
                        kind = LearningItemKind.SIGN_IN,
                        title = firstText(item.optString("nameOne"), item.optString("name"), "签到"),
                        course = courseName,
                        status = when {
                            active -> "进行中"
                            statusCode in 2..3 -> "已结束"
                            else -> "请查看"
                        },
                        detail = listOfNotNull(
                            type,
                            start.takeIf { it > 0 }?.let { formatTime(it) },
                            end.takeIf { it > 0 }?.let { "至 ${formatTime(it)}" },
                        ).joinToString(" · "),
                        active = active,
                        eventAt = end.takeIf { it > 0 } ?: start.takeIf { it > 0 },
                    )
                )
            }
        }
    }

    private fun parseListRowsOrNull(
        html: String,
        kind: LearningItemKind,
        courseName: String,
        baseUrl: String,
    ): List<LearningItem>? {
        if (html.isBlank() || html.contains("passport2.chaoxing.com")) return null
        val listPattern = Regex("""<li\b([^>]*)>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val titleClass = if (kind == LearningItemKind.HOMEWORK) "overHidden2" else "right-content"
        var recognized = false
        val items = listPattern.findAll(html).mapNotNull { match ->
            val attributes = match.groupValues[1]
            val body = match.groupValues[2]
            if (!body.contains(titleClass, ignoreCase = true) && !body.contains("bottomList", ignoreCase = true)) {
                return@mapNotNull null
            }
            recognized = true
            val title = firstNonBlank(
                captureText(body, Regex("""<p[^>]*class=["'][^"']*overHidden2[^"']*["'][^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)),
                captureText(body, Regex("""<p[^>]*title=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)),
                captureText(body, Regex("""<p[^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)),
            )
            if (title.isBlank()) return@mapNotNull null
            val status = captureText(
                body,
                Regex("""<p[^>]*class=["'][^"']*status[^"']*["'][^>]*>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE),
            ).ifBlank { if (kind == LearningItemKind.HOMEWORK) "未交" else "待查看" }
            if (isFinished(status)) return@mapNotNull null
            val rawUrl = Regex("""\bdata\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(attributes)
                ?.groupValues
                ?.getOrNull(1)
                .orEmpty()
            val url = when {
                rawUrl.startsWith("http") -> rawUrl
                rawUrl.startsWith("/") -> "https://mooc1.chaoxing.com$rawUrl"
                else -> baseUrl
            }
            val rowText = cleanHtml(body)
            val id = when (kind) {
                LearningItemKind.HOMEWORK ->
                    Regex("""workId=(\d+)""", RegexOption.IGNORE_CASE).find(rawUrl)?.groupValues?.get(1)
                LearningItemKind.EXAM ->
                    Regex("""examId=(\d+)""", RegexOption.IGNORE_CASE).find(rawUrl)?.groupValues?.get(1)
                LearningItemKind.SIGN_IN -> null
            } ?: "${courseName}-${kind.name}-${title.hashCode()}"
            LearningItem(
                id = id,
                kind = kind,
                title = title,
                course = courseName,
                status = status,
                detail = rowText.replace(title, "").replace(status, "").trim().take(160),
                url = url,
                active = true,
                eventAt = parseEventTime(rowText),
            )
        }.distinctBy { listOf(it.title, it.course, it.url) }
            .take(40)
            .toList()
        return if (recognized) items else null
    }

    private fun captureText(value: String, pattern: Regex): String =
        pattern.find(value)?.groupValues?.getOrNull(1).orEmpty().let(::cleanHtml)

    private fun cleanHtml(value: String): String = decodeEntities(
        value
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<[^>]+>"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    )

    private fun decodeEntities(value: String): String {
        val named = mapOf(
            "&nbsp;" to " ",
            "&amp;" to "&",
            "&lt;" to "<",
            "&gt;" to ">",
            "&quot;" to "\"",
            "&#39;" to "'",
        )
        var result = value
        named.forEach { (raw, actual) -> result = result.replace(raw, actual) }
        return Regex("""&#(\d+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
        }
    }

    private fun isFinished(status: String): Boolean = listOf(
        "已完成",
        "已交",
        "待批阅",
        "已互评",
        "已结束",
        "已过期",
        "已批阅",
    ).any(status::contains)

    fun parseEventTime(
        value: String,
        now: Long = System.currentTimeMillis(),
    ): Long? {
        val relative = Regex(
            """剩余\s*(?:(\d+)\s*天)?\s*(?:(\d+)\s*小时)?\s*(?:(\d+)\s*分钟)?"""
        ).find(value)
        if (relative != null) {
            val days = relative.groupValues.getOrNull(1)?.toLongOrNull() ?: 0L
            val hours = relative.groupValues.getOrNull(2)?.toLongOrNull() ?: 0L
            val minutes = relative.groupValues.getOrNull(3)?.toLongOrNull() ?: 0L
            val duration = ((days * 24 + hours) * 60 + minutes) * 60_000
            if (duration > 0) return now + duration
        }
        val absolute = Regex(
            """20\d{2}[-/年]\d{1,2}[-/月]\d{1,2}(?:日)?\s+\d{1,2}:\d{2}"""
        ).find(value)?.value ?: return null
        val normalized = absolute
            .replace("年", "-")
            .replace("月", "-")
            .replace("日", "")
            .replace('/', '-')
        return listOf(
            "yyyy-M-d H:mm",
            "yyyy-M-d HH:mm",
        ).firstNotNullOfOrNull { pattern ->
            runCatching {
                java.time.LocalDateTime.parse(
                    normalized,
                    DateTimeFormatter.ofPattern(pattern),
                ).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
        }
    }

    private fun signType(otherId: Int, photo: Int): String = when (otherId) {
        2 -> "二维码签到"
        3 -> "手势签到"
        4 -> "位置签到"
        5 -> "签到码签到"
        else -> if (photo == 1) "拍照签到" else "普通签到"
    }

    private fun epochMillis(value: Any?): Long {
        val number = value?.toString()?.toLongOrNull() ?: return 0L
        return if (number < 10_000_000_000L) number * 1000 else number
    }

    private fun formatTime(value: Long): String =
        DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(value))

    private fun firstNonBlank(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }.orEmpty()

    private const val SIGN_IN_HISTORY_MS = 7L * 24 * 60 * 60 * 1000

    private fun firstText(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }.orEmpty()

    private fun coursePageUrl(courseId: String, classId: String, cpi: String): String =
        "https://mooc1.chaoxing.com/visit/stucoursemiddle".toHttpUrl().newBuilder()
            .addQueryParameter("courseid", courseId)
            .addQueryParameter("clazzid", classId)
            .addQueryParameter("cpi", cpi)
            .addQueryParameter("ismooc2", "1")
            .addQueryParameter("v", "2")
            .build()
            .toString()
}
