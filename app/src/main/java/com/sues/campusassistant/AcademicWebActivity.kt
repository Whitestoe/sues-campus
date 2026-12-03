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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sues.campusassistant.data.AcademicCredential
import com.sues.campusassistant.data.AcademicCredentials
import com.sues.campusassistant.data.AcademicParser
import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.data.AcademicStore
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.ParsedCourses
import com.sues.campusassistant.model.AcademicSnapshot
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

enum class AcademicSyncMode(val label: String) {
    COURSES("课表"),
    EXAMS("考试"),
    GRADES("成绩"),
    ALL("教务"),
}

class AcademicWebActivity : ComponentActivity() {
    private var webView: WebView? = null
    private val academicStore by lazy { AcademicStore(applicationContext) }
    private val academicCredentials by lazy { AcademicCredentials(applicationContext) }
    private var loginAttempted = false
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
            AcademicSyncStatus.stop()
            Toast.makeText(
                this,
                "教务刷新超时，请连接 VPN 后重试",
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AcademicSyncStatus.start(syncMode.label)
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
        var title by remember { mutableStateOf("同步课表与考试") }
        var status by remember { mutableStateOf("正在打开教务系统") }
        var showBrowser by remember { mutableStateOf(false) }
        requestBrowser = { reason ->
            syncTimeoutHandler.removeCallbacks(syncTimeoutTask)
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
            )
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
                                    fontSize = 9.sp,
                                    color = Color(0xFF9CB6CC),
                                    maxLines = 1,
                                )
                            }
                        },
                        navigationIcon = {
                            TextButton(onClick = ::finish) { Text("返回") }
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
            settings.blockNetworkImage = true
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
                    val path = Uri.parse(view.url.orEmpty()).path.orEmpty()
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
                ): Boolean = !isAllowedAcademicUrl(request.url.toString())

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    if (completed) return
                    val path = Uri.parse(url).path.orEmpty()
                    onStatus("正在打开 ${path.ifBlank { "教务页面" }}")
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
                        onStatus("页面加载失败，请检查校园网或 VPN")
                        Toast.makeText(
                            this@AcademicWebActivity,
                            "页面加载失败，请检查校园网或 VPN",
                            Toast.LENGTH_LONG,
                        ).show()
                        finish()
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (completed) return
                    installViewportFix(view)
                    handlePage(view, url, onStatus)
                    CookieManager.getInstance().flush()
                }
            }
        }

    private fun handlePage(view: WebView, url: String, onStatus: (String) -> Unit) {
        val path = Uri.parse(url).path.orEmpty()
        when {
            path.contains("/student/login") -> autoLogin(view, onStatus)
            path.contains("/student/for-std/course-table") &&
                syncMode != AcademicSyncMode.EXAMS -> extractCourses(view, onStatus)
            path.contains("/student/for-std/exam-arrange/info/") ->
                if (syncMode != AcademicSyncMode.COURSES) {
                    studentInternalId = path.substringAfter("/info/").substringBefore("/")
                    extractExams(view, onStatus)
                }
            path.endsWith("/student/for-std/exam-arrange") ->
                onStatus("正在打开考试详情")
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
            requestBrowser("自动登录未成功，请手动登录")
            return
        }
        val credential = academicCredentials.read()
        if (credential == null) {
            requestBrowser("请先手动登录；保存账号后可自动登录")
            return
        }
        loginAttempted = true
        fillLoginForm(view, onStatus, credential, 0)
    }

    private fun fillLoginForm(
        view: WebView,
        onStatus: (String) -> Unit,
        credential: AcademicCredential,
        attempt: Int,
    ) {
        onStatus("正在填写已保存的教务账号")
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
            when (decodeJavascriptResult(result)) {
                "SUBMITTED" -> onStatus("账号已填写，等待登录")
                "NO_FORM" -> {
                    if (attempt < 5) {
                        onStatus("等待教务登录框加载")
                        view.postDelayed(
                            { fillLoginForm(view, onStatus, credential, attempt + 1) },
                            800,
                        )
                    } else {
                        requestBrowser("未识别登录框，请手动登录")
                    }
                }
                "NO_SUBMIT" -> requestBrowser("未识别登录按钮，请手动登录")
                else -> requestBrowser("自动登录未完成，请手动登录")
            }
        }
    }

    private fun openCoursePage(view: WebView, onStatus: (String) -> Unit) {
        if (coursePageStarted) return
        coursePageStarted = true
        onStatus("登录成功，正在读取课程表")
        view.postDelayed({ view.loadUrl(COURSE_URL) }, 500)
    }

    private fun openExamPage(view: WebView, onStatus: (String) -> Unit) {
        if (examPageStarted) return
        examPageStarted = true
        onStatus("登录成功，正在读取考试")
        view.postDelayed({ view.loadUrl(EXAM_URL) }, 250)
    }

    private fun extractCourses(view: WebView, onStatus: (String) -> Unit) {
        if (courseExtractionStarted) return
        courseExtractionStarted = true
        onStatus("正在读取课程表")
        view.evaluateJavascript(SEMESTER_IDS_SCRIPT) { result ->
            semesterIds = runCatching {
                val value = decodeJavascriptResult(result).orEmpty()
                val array = JSONArray(value)
                List(array.length()) { index -> array.optString(index) }
                    .filter(String::isNotBlank)
            }.getOrDefault(emptyList())
        }
        view.evaluateJavascript(COURSE_SCRIPT) { }
        awaitJavascriptValue(view, "__suesCourseData") { encoded ->
            val raw = decodeBase64Text(encoded)
            if (raw.isNullOrBlank()) {
                fail(onStatus, "课程表接口未返回数据")
                return@awaitJavascriptValue
            }
            val parsed = runCatching { AcademicParser.parseCourses(raw) }.getOrElse {
                fail(onStatus, "课程表数据格式无法识别")
                return@awaitJavascriptValue
            }
            val previous = academicStore.read()
            val currentWeek = AcademicRules.currentWeek(
                parsed.semesterStartDate.ifBlank { previous?.semesterStartDate },
                parsed.currentWeek.takeIf { it > 0 } ?: previous?.currentWeek ?: 0,
            )
            val activeCourses = parsed.entries.filter {
                AcademicRules.hasNotFinished(it.weeks, currentWeek)
            }
            val filtered = parsed.copy(
                currentWeek = currentWeek,
                entries = activeCourses,
            )
            parsedCourses = filtered
            studentInternalId = filtered.studentInternalId.ifBlank {
                previous?.student?.internalId.orEmpty()
            }
            if (syncMode == AcademicSyncMode.GRADES) {
                completed = true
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
                    )
                )
                fetchStudentAndScores(view, onStatus, "成绩信息已更新")
                return@awaitJavascriptValue
            }
            academicStore.write(
                AcademicSnapshot(
                    semester = filtered.semester.ifBlank { previous?.semester.orEmpty() },
                    currentWeek = currentWeek,
                    courses = filtered.entries,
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
                )
            )
            if (syncMode == AcademicSyncMode.ALL) {
                onStatus("课程表已更新，正在读取考试")
                view.postDelayed({ openExamPage(view, onStatus) }, 200)
                return@awaitJavascriptValue
            }
            completed = true
            val message = "课程表已更新"
            NextClassWidgetProvider.updateAll(this)
            onStatus(message)
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            view.postDelayed({ finish() }, 700)
        }
    }

    private fun extractExams(view: WebView, onStatus: (String) -> Unit) {
        if (examExtractionStarted) return
        examExtractionStarted = true
        onStatus("正在读取考试安排")
        view.evaluateJavascript(EXAM_SCRIPT) { }
        awaitJavascriptValue(
            view,
            "__suesExamHtml",
            remaining = 150,
            intervalMs = 100,
        ) { encoded ->
            val html = decodeBase64Text(encoded)
            if (html.isNullOrBlank()) {
                fail(onStatus, "考试页面未返回数据")
                return@awaitJavascriptValue
            }
            saveExamHtml(view, html, onStatus)
        }
    }

    private fun saveExamHtml(view: WebView, html: String, onStatus: (String) -> Unit) {
        val parsed = runCatching { AcademicParser.parseExamHtml(html) }.getOrElse {
            fail(onStatus, "考试数据格式无法识别")
            return
        }
        if (!parsed.loaded) {
            fail(onStatus, "未找到考试表格")
            return
        }
        val previous = academicStore.read()
        val courses = parsedCourses
        val snapshot = AcademicSnapshot(
            semester = courses?.semester.orEmpty()
                .ifBlank { previous?.semester.orEmpty() },
            currentWeek = courses?.currentWeek?.takeIf { it > 0 }
                ?: previous?.currentWeek ?: 0,
            courses = courses?.entries ?: previous?.courses.orEmpty(),
            exams = parsed.entries,
            fetchedAt = System.currentTimeMillis(),
            semesterStartDate = courses?.semesterStartDate.orEmpty().ifBlank {
                previous?.semesterStartDate.orEmpty()
            },
            student = previous?.student,
            scores = previous?.scores.orEmpty(),
            courseDetails = previous?.courseDetails.orEmpty(),
        )
        academicStore.write(snapshot)
        completed = true
        if (syncMode == AcademicSyncMode.ALL && studentInternalId.isNotBlank()) {
            fetchStudentAndScores(view, onStatus, "教务信息已更新")
            return
        }
        val message = if (syncMode == AcademicSyncMode.ALL) {
            "教务信息已更新"
        } else {
            "考试信息已更新"
        }
        finishAcademicUpdate(view, onStatus, message)
    }

    private fun fetchStudentAndScores(
        view: WebView,
        onStatus: (String) -> Unit,
        successMessage: String,
    ) {
        onStatus("正在读取学生信息和成绩")
        val ids = JSONArray(semesterIds).toString()
        val script = PROFILE_SCORES_SCRIPT
            .replace("__STUDENT_ID__", JSONObject.quote(studentInternalId))
            .replace("__SEMESTER_IDS__", ids)
        view.evaluateJavascript(script) { }
        awaitJavascriptValue(
            view,
            "__suesProfileScores",
            remaining = 200,
            intervalMs = 100,
        ) { encoded ->
            val raw = decodeBase64Text(encoded)
            if (raw != null) {
                runCatching { AcademicParser.parseProfileScores(raw) }
                    .getOrNull()
                    ?.let { parsed ->
                        academicStore.read()?.let { current ->
                            academicStore.write(
                                current.copy(
                                    student = parsed.student ?: current.student,
                                    scores = parsed.scores.ifEmpty { current.scores },
                                    fetchedAt = System.currentTimeMillis(),
                                )
                            )
                        }
                    }
            }
            finishAcademicUpdate(view, onStatus, successMessage)
        }
    }

    private fun finishAcademicUpdate(
        view: WebView,
        onStatus: (String) -> Unit,
        message: String,
    ) {
        NextClassWidgetProvider.updateAll(this)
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
        view.evaluateJavascript("window['$variable'] || ''") { result ->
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
        onStatus("$message，可返回后重试")
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun installViewportFix(view: WebView) {
        view.postDelayed({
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
                view.invalidate()
                view.requestLayout()
            }
        }, 350)
    }

    private fun decodeJavascriptResult(value: String?): String? {
        if (value == null || value == "null" || value == "undefined") return null
        return when (val decoded = JSONTokener(value).nextValue()) {
            is String -> decoded
            JSONObject.NULL -> null
            else -> decoded.toString()
        }
    }

    private fun decodeBase64Text(value: String?): String? =
        value?.takeIf { it.isNotBlank() && it != "ERROR" }?.let { encoded ->
            runCatching { String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8) }
                .getOrNull()
        }

    private fun isAllowedAcademicUrl(value: String): Boolean {
        val uri = Uri.parse(value)
        val host = uri.host.orEmpty()
        return uri.scheme == "https" &&
            (host == "sues.edu.cn" || host.endsWith(".sues.edu.cn"))
    }

    override fun onDestroy() {
        syncTimeoutHandler.removeCallbacks(syncTimeoutTask)
        AcademicSyncStatus.stop()
        webView?.apply {
            stopLoading()
            destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val SYNC_TIMEOUT_MS = 30_000L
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

        private val PROFILE_SCORES_SCRIPT = """
            window.__suesProfileScores = '';
            (async () => {
              const suffix = 'vpn-12-o2-jxfw.sues.edu.cn';
              const studentId = __STUDENT_ID__;
              let semesterIds = __SEMESTER_IDS__;
              const getText = async (url) => {
                const response = await fetch(url, { credentials: 'include' });
                if (!response.ok) throw new Error('HTTP ' + response.status);
                return response.text();
              };
              if (!semesterIds.length) {
                try {
                  const coursePage = await getText('/student/for-std/course-table');
                  const pageDocument = new DOMParser().parseFromString(
                    coursePage,
                    'text/html'
                  );
                  const select = pageDocument.getElementById(
                    'add-drop-take-semesters'
                  );
                  semesterIds = select
                    ? Array.from(select.querySelectorAll('option'))
                        .map(option => option.value)
                        .filter(value => value && value !== 'all')
                    : [];
                } catch (_) {}
              }
              let student = null;
              const scores = {};
              if (semesterIds.length) {
                try {
                  const text = await getText(
                    '/student/for-std/course-table/semester/' +
                    encodeURIComponent(semesterIds[0]) + '/print-data?' + suffix +
                    '&semesterId=' + encodeURIComponent(semesterIds[0]) +
                    '&hasExperiment=true'
                  );
                  const data = JSON.parse(text);
                  student = data.studentTableVms?.[0] || null;
                } catch (_) {}
              }
              for (const id of semesterIds) {
                try {
                  const text = await getText(
                    '/student/for-std/grade/sheet/info/' +
                    encodeURIComponent(studentId) + '?' + suffix +
                    '&semester=' + encodeURIComponent(id)
                  );
                  scores[id] = JSON.parse(text);
                } catch (_) {
                  scores[id] = {};
                }
              }
              window.__suesProfileScores = btoa(unescape(encodeURIComponent(
                JSON.stringify({ student, scores })
              )));
            })().catch(error => {
              window.__suesProfileScores = 'ERROR:' + error.message;
            });
            'STARTED';
        """.trimIndent()

        private val COURSE_SCRIPT = """
            window.__suesCourseData = '';
            (async () => {
              for (let attempt = 0; attempt < 30; attempt++) {
                const resource = performance.getEntriesByType('resource')
                  .map(entry => entry.name)
                  .filter(name => name.includes('/student/for-std/course-table/get-data'))
                  .pop();
                if (resource) {
                  const response = await fetch(resource, { credentials: 'include' });
                  if (!response.ok) {
                    window.__suesCourseData = 'ERROR';
                    return;
                  }
                  const data = await response.json();
                  if (!Array.isArray(data.lessons)) {
                    window.__suesCourseData = 'ERROR';
                    return;
                  }
                  let semesterId = data.lessons[0]?.semester?.id || '';
                  if (!semesterId) {
                    const select = document.getElementById('add-drop-take-semesters');
                    semesterId = select?.querySelector('option[value]:not([value="all"])')?.value || '';
                  }
                  let courseData = null;
                  if (semesterId) {
                    try {
                      const detailResponse = await fetch(
                        '/student/for-std/course-table/semester/' +
                        encodeURIComponent(semesterId) + '/print-data?' +
                        'vpn-12-o2-jxfw.sues.edu.cn' +
                        '&semesterId=' + encodeURIComponent(semesterId) +
                        '&hasExperiment=true',
                        { credentials: 'include' }
                      );
                      if (detailResponse.ok) courseData = await detailResponse.json();
                    } catch (_) {}
                  }
                  const compact = {
                    currentWeek: data.currentWeek,
                    semester: data.lessons[0]?.semester?.nameZh || '',
                    startDate: data.lessons[0]?.semester?.startDate || '',
                    courseData,
                    lessons: data.lessons.map(lesson => ({
                      course: { nameZh: lesson.course?.nameZh || '' },
                      teacherAssignmentString: lesson.teacherAssignmentString || '',
                      scheduleText: {
                        dateTimePlacePersonText: {
                          text: lesson.scheduleText?.dateTimePlacePersonText?.text || ''
                        }
                      }
                    }))
                  };
                  window.__suesCourseData =
                    btoa(unescape(encodeURIComponent(JSON.stringify(compact))));
                  return;
                }
                await new Promise(resolve => setTimeout(resolve, 500));
              }
              window.__suesCourseData = 'ERROR';
            })().catch(() => { window.__suesCourseData = 'ERROR'; });
            'STARTED';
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

        private const val EXTRA_MODE = "academic-sync-mode"
    }
}
