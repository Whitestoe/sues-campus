package com.sues.campusassistant

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.sues.campusassistant.data.AcademicCredential
import com.sues.campusassistant.data.AcademicCredentials
import com.sues.campusassistant.data.AcademicParser
import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.data.AcademicStore
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.LocalStorageExecutor
import com.sues.campusassistant.data.ParsedCourses
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.ui.theme.SuesMaterialShapes
import com.sues.campusassistant.ui.theme.SuesMaterialTypography
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AcademicSyncMode(@StringRes val labelRes: Int) {
    COURSES(R.string.str_0242),
    EXAMS(R.string.str_0211),
    GRADES(R.string.str_0213),
    ALL(R.string.str_0738),
}

private data class CourseSyncResult(
    val courses: ParsedCourses,
    val studentInternalId: String,
)

class AcademicWebActivity : ComponentActivity() {
    private var webView: WebView? = null
    private val academicStore by lazy { AcademicStore(applicationContext) }
    private val academicCredentials by lazy { AcademicCredentials(applicationContext) }
    private var loginAttempted = false
    private var autoLoginInFlight = false
    private var coursePageStarted = false
    private var examPageStarted = false
    private var courseExtractionStarted = false
    private var examExtractionStarted = false
    private var semesterIds: List<String> = emptyList()
    private var studentInternalId: String = ""
    private var parsedCourses: ParsedCourses? = null
    private var completed = false
    private var requestBrowser: (String) -> Unit = {}
    private val syncTimeoutHandler = Handler(Looper.getMainLooper())
    private val syncTimeoutTask = Runnable {
        if (!completed) {
            completed = true
            AcademicSyncStatus.stop(this)
            Toast.makeText(
                this,
                getString(R.string.str_0694),
                Toast.LENGTH_LONG,
            ).show()
            finish()
        }
    }
    private val syncMode by lazy {
        intent.getStringExtra(EXTRA_MODE)
            ?.let { runCatching { AcademicSyncMode.valueOf(it) }.getOrNull() }
            ?: AcademicSyncMode.COURSES
    }

    /** 非空表示本次只抓这个学期的考试（历史学期查看）。 */
    private val requestedTermId: String by lazy {
        intent.getStringExtra(EXTRA_TERM_ID).orEmpty()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageSettings.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageSettings.applyTo(this)
        super.onCreate(savedInstanceState)
        AcademicSyncStatus.start(this, L10n.str(syncMode.labelRes))
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        syncTimeoutHandler.postDelayed(syncTimeoutTask, SYNC_TIMEOUT_MS)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        setContent { AcademicScreen() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AcademicScreen() {
        var progress by remember { mutableIntStateOf(0) }
        var title by remember { mutableStateOf(getString(R.string.str_0695)) }
        var status by remember { mutableStateOf(getString(R.string.str_0696)) }
        var showBrowser by remember { mutableStateOf(false) }
        requestBrowser = { reason ->
            // 自动同步已交还给用户手动接管，本轮不再算“同步中”，否则首页顶部
            // 的“成绩同步中…”会一直停留到 Activity 销毁（用户留在浏览器里时尤其明显）。
            syncTimeoutHandler.removeCallbacks(syncTimeoutTask)
            AcademicSyncStatus.stop(this)
            status = reason
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            showBrowser = true
        }
        BackHandler {
            if (showBrowser && webView?.canGoBack() == true) webView?.goBack() else finish()
        }
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Color(0xFF67C2FF),
                background = Color(0xFF071320),
                surface = Color(0xFF102235),
                onSurface = Color(0xFFEAF6FF),
                onBackground = Color(0xFFEAF6FF),
            ),
            typography = SuesMaterialTypography,
            shapes = SuesMaterialShapes,
        ) {
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = if (showBrowser) {
                        Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp)
                    } else {
                        Modifier
                            .size(1.dp)
                            .alpha(0f)
                    },
                    factory = { context ->
                        createWebView(
                            context = context,
                            onTitle = { newTitle ->
                                if (newTitle.isNotBlank() && !newTitle.contains("登录")) {
                                    title = newTitle
                                }
                            },
                            onStatus = { status = it },
                            onProgress = { newProgress ->
                                progress = newProgress
                                AcademicSyncStatus.updateProgress(newProgress)
                            },
                        ).also {
                            webView = it
                            it.loadUrl(LOGIN_URL)
                        }
                    },
                )
                if (showBrowser) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(title, fontSize = 14.sp, maxLines = 1)
                                Text(
                                    status,
                                    fontSize = 12.sp,
                                    color = Color(0xFF9CB6CC),
                                    maxLines = 1,
                                )
                            }
                        },
                        navigationIcon = {
                            TextButton(onClick = ::finish) { Text(stringResource(R.string.str_0697)) }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color(0xFF071320),
                            titleContentColor = Color(0xFFEAF6FF),
                        ),
                    )
                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 64.dp),
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(
        context: Context,
        onTitle: (String) -> Unit,
        onStatus: (String) -> Unit,
        onProgress: (Int) -> Unit,
    ) =
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // 登录页可能有图形验证码，不能屏蔽图片，否则自动/手动登录都会失败。
            settings.blockNetworkImage = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setBackgroundColor(android.graphics.Color.WHITE)
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    onProgress(newProgress)
                    val pageUrl = view.url.orEmpty()
                    if (!AcademicWebLogic.isAllowedAcademicUrl(pageUrl)) return
                    val path = Uri.parse(pageUrl).path.orEmpty()
                    if (
                        syncMode != AcademicSyncMode.COURSES &&
                        path.contains("/student/for-std/exam-arrange/info/")
                    ) {
                        studentInternalId = path.substringAfter("/info/").substringBefore("/")
                    }
                    if (
                        !completed &&
                        syncMode != AcademicSyncMode.COURSES &&
                        !examExtractionStarted &&
                        newProgress >= 20 &&
                        path.contains("/student/for-std/exam-arrange/info/")
                    ) {
                        extractExams(view, onStatus)
                    }
                }

                override fun onReceivedTitle(view: WebView, title: String?) {
                    onTitle(title.orEmpty())
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val url = request.url.toString()
                    // 子框架不允许导航到自动登录页，避免登录页被嵌入或误触发自动填充。
                    if (!request.isForMainFrame && AcademicWebLogic.isAutoLoginPage(url)) {
                        return true
                    }
                    return !AcademicWebLogic.isAllowedAcademicUrl(url)
                }

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    if (completed) return
                    val path = Uri.parse(url).path.orEmpty()
                    onStatus(getString(R.string.str_0698, path.ifBlank { getString(R.string.str_0725) }))
                    if (!AcademicWebLogic.isAllowedAcademicUrl(url)) return
                    if (
                        syncMode != AcademicSyncMode.COURSES &&
                        path.contains("/student/for-std/exam-arrange/info/")
                    ) {
                        studentInternalId = path.substringAfter("/info/").substringBefore("/")
                    }
                    if (syncMode == AcademicSyncMode.EXAMS && path.contains("/student/home")) {
                        view.post { openExamPage(view, onStatus) }
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: android.webkit.WebResourceError,
                ) {
                    if (request.isForMainFrame) {
                        onStatus(getString(R.string.str_0699))
                        Toast.makeText(
                            this@AcademicWebActivity,
                            getString(R.string.str_0699),
                            Toast.LENGTH_LONG,
                        ).show()
                        // 手动模式下错误页仍要可操作，不能直接结束把用户刚填的内容丢掉。
                        requestBrowser(getString(R.string.str_0699))
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (completed) return
                    if (!AcademicWebLogic.isAllowedAcademicUrl(url)) return
                    installViewportFix(view)
                    handlePage(view, url, onStatus)
                    CookieManager.getInstance().flush()
                }
            }
        }

    private fun handlePage(view: WebView, url: String, onStatus: (String) -> Unit) {
        // 只处理允许的教务域名。onPageFinished 按 Android 文档只会为主框架回调。
        if (!AcademicWebLogic.isAllowedAcademicUrl(url)) return
        val path = Uri.parse(url).path.orEmpty()
        when {
            // 自动填充凭据只限 https://jxfw.sues.edu.cn/student/login；其它 sucs 子域只浏览。
            // onPageFinished 没有 isMainFrame 参数：同时核对回调 URL 与 WebView 当前主框架 URL。
            AcademicWebLogic.isAutoLoginUrl(url, isMainFrame = true) &&
                AcademicWebLogic.isAutoLoginUrl(view.url.orEmpty(), isMainFrame = true) ->
                autoLogin(view, onStatus)
            path.contains("/student/for-std/course-table") &&
                syncMode != AcademicSyncMode.EXAMS -> extractCourses(view, onStatus)
            path.contains("/student/for-std/exam-arrange/info/") ->
                if (syncMode != AcademicSyncMode.COURSES) {
                    studentInternalId = path.substringAfter("/info/").substringBefore("/")
                    extractExams(view, onStatus)
                }
            path.endsWith("/student/for-std/exam-arrange") ->
                onStatus(getString(R.string.str_0700))
            path.contains("/student/home") -> openTargetPage(view, onStatus)
        }
    }

    private fun openTargetPage(view: WebView, onStatus: (String) -> Unit) {
        if (syncMode != AcademicSyncMode.EXAMS) {
            openCoursePage(view, onStatus)
        } else {
            openExamPage(view, onStatus)
        }
    }

    private fun autoLogin(view: WebView, onStatus: (String) -> Unit) {
        if (loginAttempted) {
            // 凭据读取或表单重试尚未结束时，页面可能再次 onPageFinished；
            // 此时继续等待当前尝试，不要在用户无操作的情况下突然放出浏览器。
            if (!autoLoginInFlight) requestBrowser(getString(R.string.str_0701))
            return
        }
        loginAttempted = true
        autoLoginInFlight = true
        lifecycleScope.launch {
            val credential = try {
                withContext(Dispatchers.IO) { academicCredentials.read() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (isFinishing || isDestroyed) {
                autoLoginInFlight = false
                return@launch
            }
            if (credential == null) {
                autoLoginInFlight = false
                requestBrowser(getString(R.string.str_0702))
                return@launch
            }
            fillLoginForm(view, onStatus, credential, 0)
        }
    }

    private fun fillLoginForm(
        view: WebView,
        onStatus: (String) -> Unit,
        credential: AcademicCredential,
        attempt: Int,
    ) {
        if (isFinishing || isDestroyed) {
            autoLoginInFlight = false
            return
        }
        // 延迟重试可能发生在页面跳转之后，注入凭据前必须再次确认当前仍在预期登录页。
        if (!AcademicWebLogic.isAutoLoginUrl(view.url.orEmpty(), isMainFrame = true)) {
            autoLoginInFlight = false
            return
        }
        onStatus(getString(R.string.str_0703))
        val username = JSONObject.quote(credential.username)
        val password = JSONObject.quote(credential.password)
        view.evaluateJavascript(
            """
            (() => {
              const inputs = [...document.querySelectorAll('input')].filter(input =>
                !input.disabled && input.type !== 'hidden' &&
                (input.offsetWidth > 0 || input.offsetHeight > 0)
              );
              const password = inputs.find(input => input.type === 'password');
              const username = inputs.find(input =>
                input !== password && !['checkbox','radio','button','submit'].includes(input.type) &&
                /user|account|login|student|name|no|id/i.test(
                  [input.name, input.id, input.placeholder, input.autocomplete].join(' ')
                )
              ) || inputs.find(input =>
                input !== password && ['text','tel',''].includes(input.type)
              );
              if (!username || !password) return 'NO_FORM';
              const setValue = (input, value) => {
                const setter = Object.getOwnPropertyDescriptor(
                  HTMLInputElement.prototype, 'value'
                ).set;
                setter.call(input, value);
                ['input','change','blur'].forEach(type =>
                  input.dispatchEvent(new Event(type, { bubbles: true }))
                );
              };
              setValue(username, $username);
              setValue(password, $password);
              const controls = [...document.querySelectorAll('button,input[type=submit]')];
              const submit = controls.find(control =>
                /登录|登\s*录|sign\s*in/i.test(
                  [control.innerText, control.value, control.id, control.className].join(' ')
                )
              );
              if (submit) {
                submit.click();
                return 'SUBMITTED';
              }
              const form = password.closest('form');
              if (form) {
                if (form.requestSubmit) form.requestSubmit();
                else form.submit();
                return 'SUBMITTED';
              }
              return 'NO_SUBMIT';
            })();
            """.trimIndent(),
        ) { result ->
            if (isFinishing || isDestroyed) {
                autoLoginInFlight = false
                return@evaluateJavascript
            }
            when (decodeJavascriptResult(result)) {
                "SUBMITTED" -> {
                    autoLoginInFlight = false
                    onStatus(getString(R.string.str_0704))
                }
                "NO_FORM" -> {
                    if (attempt < 5) {
                        onStatus(getString(R.string.str_0705))
                        view.postDelayed(
                            {
                                if (!isFinishing && !isDestroyed) {
                                    fillLoginForm(view, onStatus, credential, attempt + 1)
                                }
                            },
                            800,
                        )
                    } else {
                        autoLoginInFlight = false
                        requestBrowser(getString(R.string.str_0706))
                    }
                }
                "NO_SUBMIT" -> {
                    autoLoginInFlight = false
                    requestBrowser(getString(R.string.str_0707))
                }
                else -> {
                    autoLoginInFlight = false
                    requestBrowser(getString(R.string.str_0708))
                }
            }
        }
    }

    private fun openCoursePage(view: WebView, onStatus: (String) -> Unit) {
        if (coursePageStarted || completed || isFinishing || isDestroyed) return
        coursePageStarted = true
        ensureSyncStatusRunning()
        onStatus(getString(R.string.str_0709))
        view.postDelayed(
            { if (!completed && !isFinishing && !isDestroyed) view.loadUrl(COURSE_URL) },
            500,
        )
    }

    private fun openExamPage(view: WebView, onStatus: (String) -> Unit) {
        if (examPageStarted || completed || isFinishing || isDestroyed) return
        examPageStarted = true
        ensureSyncStatusRunning()
        onStatus(getString(R.string.str_0710))
        val url = if (requestedTermId.isBlank()) {
            EXAM_URL
        } else {
            "$EXAM_URL?semester=$requestedTermId"
        }
        view.postDelayed(
            { if (!completed && !isFinishing && !isDestroyed) view.loadUrl(url) },
            250,
        )
    }

    private fun extractCourses(view: WebView, onStatus: (String) -> Unit) {
        if (courseExtractionStarted) return
        courseExtractionStarted = true
        ensureSyncStatusRunning()
        onStatus(getString(R.string.str_0711))
        view.evaluateJavascript(SEMESTER_IDS_SCRIPT) { result ->
            semesterIds = runCatching {
                val value = decodeJavascriptResult(result).orEmpty()
                val array = JSONArray(value)
                List(array.length()) { index -> array.optString(index) }
                    .filter(String::isNotBlank)
            }.getOrDefault(emptyList())
        }
        view.evaluateJavascript(AcademicWebLogic.courseScript()) { }
        awaitJavascriptValue(view, "__suesCourseData", remaining = 400, intervalMs = 100) { encoded ->
            lifecycleScope.launch {
                val raw = decodeBase64Text(encoded)
                if (raw.isNullOrBlank()) {
                    fail(onStatus, getString(R.string.str_0712))
                    return@launch
                }
                val parsed = runCatching { AcademicParser.parseCourses(raw) }.getOrElse {
                    fail(onStatus, getString(R.string.str_0713))
                    return@launch
                }
                if (syncMode == AcademicSyncMode.GRADES) {
                    completed = true
                }
                // 读取旧快照、合并与落盘作为一个应用级任务立即排队；
                // 页面销毁只会取消等待，不会取消已经开始的持久化。
                val saved = LocalStorageExecutor.async {
                    val previous = runCatching { academicStore.read() }.getOrNull()
                    val currentWeek = AcademicRules.currentWeek(
                        parsed.semesterStartDate.ifBlank { previous?.semesterStartDate },
                        parsed.currentWeek.takeIf { it > 0 } ?: previous?.currentWeek ?: 0,
                    )
                    val filtered = parsed.copy(
                        currentWeek = currentWeek,
                    )
                    if (syncMode == AcademicSyncMode.GRADES) {
                        academicStore.write(
                            AcademicSnapshot(
                                semester = filtered.semester.ifBlank { previous?.semester.orEmpty() },
                                currentWeek = currentWeek,
                                courses = previous?.courses.orEmpty(),
                                exams = previous?.exams.orEmpty(),
                                fetchedAt = previous?.fetchedAt ?: 0,
                                semesterStartDate = filtered.semesterStartDate.ifBlank {
                                    previous?.semesterStartDate.orEmpty()
                                },
                                student = previous?.student,
                                scores = previous?.scores.orEmpty(),
                                courseDetails = previous?.courseDetails.orEmpty(),
                                terms = filtered.terms.ifEmpty { previous?.terms.orEmpty() },
                                coursesByTerm = previous?.coursesByTerm.orEmpty(),
                                currentTermId = previous?.currentTermId.orEmpty()
                                    .ifBlank { filtered.termId },
                            )
                        )
                    } else {
                        val termId = filtered.termId
                        // 一次刷新带回多个学期的课：按学期名分组，各自入库，当前学期同时作为默认展示。
                        val terms = filtered.terms
                        val grouped = filtered.entries.groupBy { entry ->
                            terms.firstOrNull { it.name == entry.semester }?.id.orEmpty()
                        }.filterKeys(String::isNotBlank)
                        val currentCourses = grouped[termId] ?: filtered.entries
                        val coursesByTerm = previous?.coursesByTerm.orEmpty() + grouped
                        academicStore.write(
                            AcademicSnapshot(
                                semester = filtered.semester.ifBlank { previous?.semester.orEmpty() },
                                currentWeek = currentWeek,
                                courses = currentCourses,
                                exams = previous?.exams.orEmpty(),
                                fetchedAt = System.currentTimeMillis(),
                                semesterStartDate = filtered.semesterStartDate.ifBlank {
                                    previous?.semesterStartDate.orEmpty()
                                },
                                courseDetails = filtered.courseDetails.ifEmpty {
                                    previous?.courseDetails.orEmpty()
                                },
                                student = previous?.student,
                                scores = previous?.scores.orEmpty(),
                                terms = terms.ifEmpty { previous?.terms.orEmpty() },
                                coursesByTerm = coursesByTerm,
                                currentTermId = termId.ifBlank { previous?.currentTermId.orEmpty() },
                            )
                        )
                    }
                    CourseSyncResult(
                        courses = filtered,
                        studentInternalId = filtered.studentInternalId.ifBlank {
                            previous?.student?.internalId.orEmpty()
                        },
                    )
                }.await()
                parsedCourses = saved.courses
                studentInternalId = saved.studentInternalId
                if (syncMode == AcademicSyncMode.GRADES) {
                    fetchStudentAndScores(view, onStatus, getString(R.string.str_0714))
                    return@launch
                }
                if (syncMode == AcademicSyncMode.ALL) {
                    onStatus(getString(R.string.str_0715))
                    view.postDelayed({ openExamPage(view, onStatus) }, 200)
                    return@launch
                }
                completed = true
                val message = getString(R.string.str_0716)
                onStatus(message)
                Toast.makeText(this@AcademicWebActivity, message, Toast.LENGTH_SHORT).show()
                view.postDelayed({ finish() }, 700)
            }
        }
    }

    private fun extractExams(view: WebView, onStatus: (String) -> Unit) {
        if (examExtractionStarted) return
        examExtractionStarted = true
        ensureSyncStatusRunning()
        onStatus(getString(R.string.str_0717))
        view.evaluateJavascript(EXAM_SCRIPT) { }
        awaitJavascriptValue(
            view,
            "__suesExamHtml",
            remaining = 150,
            intervalMs = 100,
        ) { encoded ->
            val html = decodeBase64Text(encoded)
            if (html.isNullOrBlank()) {
                fail(onStatus, getString(R.string.str_0718))
                return@awaitJavascriptValue
            }
            saveExamHtml(view, html, onStatus)
        }
    }

    private fun saveExamHtml(view: WebView, html: String, onStatus: (String) -> Unit) {
        lifecycleScope.launch {
            val parsed = runCatching { AcademicParser.parseExamHtml(html) }.getOrElse {
                fail(onStatus, getString(R.string.str_0719))
                return@launch
            }
            if (!parsed.loaded) {
                fail(onStatus, getString(R.string.str_0720))
                return@launch
            }
            val courses = parsedCourses
            LocalStorageExecutor.async {
                val previous = runCatching { academicStore.read() }.getOrNull()
                // 按学期落库：教务考试页可能忽略 semester 参数，因此历史学期若解析结果
                // 与当前学期完全一致，就当作"该学期没有单独数据"，不覆盖写。
                val termKey = requestedTermId.ifBlank { previous?.currentTermId.orEmpty() }
                val currentExams = previous?.exams.orEmpty()
                val looksLikeCurrentTerm = termKey.isNotBlank() &&
                    previous?.currentTermId.orEmpty().isNotBlank() &&
                    termKey != previous?.currentTermId &&
                    parsed.entries.isNotEmpty() &&
                    parsed.entries.map { it.course + it.time + it.location + it.type } ==
                    currentExams.map { it.course + it.time + it.location + it.type }
                val examsByTerm = previous?.examsByTerm.orEmpty().toMutableMap().apply {
                    if (termKey.isNotBlank() && !looksLikeCurrentTerm) {
                        put(termKey, parsed.entries)
                    }
                }
                val snapshot = AcademicSnapshot(
                    semester = courses?.semester.orEmpty()
                        .ifBlank { previous?.semester.orEmpty() },
                    currentWeek = courses?.currentWeek?.takeIf { it > 0 }
                        ?: previous?.currentWeek ?: 0,
                    courses = courses?.entries ?: previous?.courses.orEmpty(),
                    exams = if (requestedTermId.isBlank() || requestedTermId == previous?.currentTermId) {
                        parsed.entries
                    } else {
                        previous?.exams.orEmpty()
                    },
                    fetchedAt = System.currentTimeMillis(),
                    semesterStartDate = courses?.semesterStartDate.orEmpty().ifBlank {
                        previous?.semesterStartDate.orEmpty()
                    },
                    student = previous?.student,
                    scores = previous?.scores.orEmpty(),
                    courseDetails = previous?.courseDetails.orEmpty(),
                    terms = previous?.terms.orEmpty(),
                    coursesByTerm = previous?.coursesByTerm.orEmpty(),
                    currentTermId = previous?.currentTermId.orEmpty(),
                    examsByTerm = examsByTerm,
                )
                academicStore.write(snapshot)
            }.await()
            completed = true
            if (syncMode == AcademicSyncMode.ALL && studentInternalId.isNotBlank()) {
                fetchStudentAndScores(view, onStatus, getString(R.string.str_0721))
                return@launch
            }
            val message = if (syncMode == AcademicSyncMode.ALL) {
                getString(R.string.str_0721)
            } else {
                getString(R.string.str_0722)
            }
            finishAcademicUpdate(view, onStatus, message)
        }
    }

    private fun fetchStudentAndScores(
        view: WebView,
        onStatus: (String) -> Unit,
        successMessage: String,
    ) {
        ensureSyncStatusRunning()
        onStatus(getString(R.string.str_0723))
        val script = AcademicWebLogic.profileScoresScript(
            studentIdJson = JSONObject.quote(studentInternalId),
            semesterIdsJson = JSONArray(semesterIds).toString(),
        )
        view.evaluateJavascript(script) { }
        awaitJavascriptValue(
            view,
            "__suesProfileScores",
            remaining = 200,
            intervalMs = 100,
        ) { encoded ->
            lifecycleScope.launch {
                val raw = decodeBase64Text(encoded)
                if (raw == null) {
                    fail(onStatus, getString(R.string.str_0748))
                    return@launch
                }
                val saved = try {
                    LocalStorageExecutor.async {
                        val current = academicStore.read() ?: return@async false
                        val termNames = current.terms
                            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                            .associate { it.id to it.name }
                            .toMutableMap()
                        if (
                            current.currentTermId.isNotBlank() &&
                            current.semester.isNotBlank() &&
                            current.currentTermId !in termNames
                        ) {
                            termNames[current.currentTermId] = current.semester
                        }
                        val merged = AcademicWebLogic.mergeProfileScores(
                            rawJson = raw,
                            previousScores = current.scores,
                            termNames = termNames,
                        )
                        academicStore.write(
                            current.copy(
                                student = merged.student ?: current.student,
                                scores = merged.scores,
                                fetchedAt = System.currentTimeMillis(),
                            )
                        )
                        true
                    }.await()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    false
                }
                if (!saved) {
                    fail(onStatus, getString(R.string.str_0748))
                    return@launch
                }
                finishAcademicUpdate(view, onStatus, successMessage)
            }
        }
    }

    private fun finishAcademicUpdate(
        view: WebView,
        onStatus: (String) -> Unit,
        message: String,
    ) {
        // 成功提示出现后立即结束全局同步态，不等 250ms 后的 finish/onDestroy，
        // 避免返回首页的瞬间仍看到“成绩同步中…”。
        completed = true
        syncTimeoutHandler.removeCallbacks(syncTimeoutTask)
        AcademicSyncStatus.stop(this)
        onStatus(message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        view.postDelayed({ finish() }, 250)
    }

    private fun awaitJavascriptValue(
        view: WebView,
        variable: String,
        remaining: Int = 60,
        intervalMs: Long = 250,
        onReady: (String) -> Unit,
    ) {
        if (isFinishing || isDestroyed) return
        view.evaluateJavascript("window['$variable'] || ''") { result ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            val value = decodeJavascriptResult(result).orEmpty()
            when {
                value.isNotBlank() -> onReady(value)
                remaining > 0 -> view.postDelayed(
                    {
                        awaitJavascriptValue(
                            view,
                            variable,
                            remaining - 1,
                            intervalMs,
                            onReady,
                        )
                    },
                    intervalMs,
                )
                else -> onReady("")
            }
        }
    }

    private fun fail(onStatus: (String) -> Unit, message: String) {
        onStatus(getString(R.string.str_0724, message))
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        // 失败后不能让整页停留在不可点击状态：交还 WebView，让用户手动接管。
        requestBrowser(message)
    }

    /**
     * 手动接管会暂停全局同步提示；若用户登录后自动化流程继续执行，
     * 重新挂上当前 Activity 的同步状态，成功/失败时再统一收尾。
     */
    private fun ensureSyncStatusRunning() {
        if (!completed && !AcademicSyncStatus.running) {
            AcademicSyncStatus.start(this, L10n.str(syncMode.labelRes))
        }
    }

    private fun installViewportFix(view: WebView) {
        view.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            view.evaluateJavascript(
                """
                (() => {
                  const h = window.innerHeight + 'px';
                  document.documentElement.style.setProperty('height', h, 'important');
                  document.body.style.setProperty('height', h, 'important');
                  document.body.style.setProperty('min-height', h, 'important');
                  document.body.style.setProperty('overflow', 'auto', 'important');
                  document.body.style.setProperty('transform', 'translateZ(0)', 'important');
                })();
                """.trimIndent(),
            ) {
                if (!isDestroyed) {
                    view.invalidate()
                    view.requestLayout()
                }
            }
        }, 350)
    }

    private fun decodeJavascriptResult(value: String?): String? {
        if (value == null || value == "null" || value == "undefined") return null
        return runCatching {
            when (val decoded = JSONTokener(value).nextValue()) {
                is String -> decoded
                JSONObject.NULL -> null
                else -> decoded.toString()
            }
        }.getOrNull()
    }

    private fun decodeBase64Text(value: String?): String? =
        value?.takeIf { it.isNotBlank() && it != "ERROR" }?.let { encoded ->
            runCatching { String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8) }
                .getOrNull()
        }

    override fun onDestroy() {
        completed = true
        autoLoginInFlight = false
        syncTimeoutHandler.removeCallbacks(syncTimeoutTask)
        AcademicSyncStatus.stop(this)
        webView?.apply {
            stopLoading()
            destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val SYNC_TIMEOUT_MS = 60_000L
        private const val LOGIN_URL = "https://jxfw.sues.edu.cn/student/login"
        private const val COURSE_URL = "https://jxfw.sues.edu.cn/student/for-std/course-table"
        private const val EXAM_URL = "https://jxfw.sues.edu.cn/student/for-std/exam-arrange"

        private val SEMESTER_IDS_SCRIPT = """
            (() => {
              const select = document.getElementById('add-drop-take-semesters');
              if (!select) return '[]';
              return JSON.stringify(
                Array.from(select.querySelectorAll('option'))
                  .map(option => option.value)
                  .filter(value => value && value !== 'all')
              );
            })();
        """.trimIndent()

        private val EXAM_SCRIPT = """
            window.__suesExamHtml = '';
            (() => {
              const publish = () => {
                const table = document.querySelector('#exams');
                if (!table) return false;
                window.__suesExamHtml =
                  btoa(unescape(encodeURIComponent(table.outerHTML)));
                return true;
              };
              if (publish()) return 'READY';
              const observer = new MutationObserver(() => {
                if (publish()) observer.disconnect();
              });
              observer.observe(document.documentElement, {
                childList: true,
                subtree: true
              });
              setTimeout(() => {
                observer.disconnect();
                if (!window.__suesExamHtml) window.__suesExamHtml = 'ERROR';
              }, 15000);
              return 'WAITING';
            })();
        """.trimIndent()

        fun intent(context: Context): Intent =
            Intent(context, AcademicWebActivity::class.java)

        fun intent(context: Context, mode: AcademicSyncMode): Intent =
            intent(context).putExtra(EXTRA_MODE, mode.name)

        /** 指定学期抓取考试；termId 为空时就是教务默认的当前学期。 */
        fun intent(context: Context, mode: AcademicSyncMode, termId: String): Intent =
            intent(context, mode).putExtra(EXTRA_TERM_ID, termId)

        private const val EXTRA_MODE = "academic-sync-mode"
        private const val EXTRA_TERM_ID = "academic-term-id"
    }
}
