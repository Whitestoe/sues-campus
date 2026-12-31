package com.sues.campusassistant

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.sues.campusassistant.data.ChaoxingSessionPolicy
import androidx.activity.ComponentActivity
import com.sues.campusassistant.data.ChaoxingClient
import com.sues.campusassistant.data.ChaoxingCourse
import com.sues.campusassistant.data.ChaoxingFetchResult
import com.sues.campusassistant.data.ChaoxingSessionExpiredException
import com.sues.campusassistant.data.ChaoxingVerificationRequiredException
import com.sues.campusassistant.data.LearningCommitDecision
import com.sues.campusassistant.data.LearningCommitOutcome
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.data.LearningStoreStamp
import com.sues.campusassistant.data.LearningSessionStore
import com.sues.campusassistant.data.identityKey
import com.sues.campusassistant.model.LearningSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONTokener

class LearningWebActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val uiHandler = Handler(Looper.getMainLooper())
    private lateinit var webView: WebView
    private lateinit var progressView: LinearLayout
    private lateinit var statusText: TextView
    private var syncing = false
    private var awaitingVerification = false
    private lateinit var loginWebViewClient: WebViewClient
    @Volatile
    private var destroyed = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageSettings.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageSettings.applyTo(this)
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(7, 19, 32))
        }
        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSaveFormData(false)
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        progressView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            setBackgroundColor(Color.rgb(7, 19, 32))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            addView(
                ProgressBar(this@LearningWebActivity),
                LinearLayout.LayoutParams(56, 56),
            )
            statusText = TextView(this@LearningWebActivity).apply {
                setTextColor(Color.rgb(234, 246, 255))
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, 20, 0, 0)
                text = L10n.str(R.string.str_0522)
            }
            addView(statusText)
        }
        root.addView(webView)
        root.addView(progressView)
        setContentView(root)

        loginWebViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = blockForeignNavigation(request.url.toString())

            override fun onPageFinished(view: WebView, url: String?) {
                CookieManager.getInstance().flush()
                val verificationPage = url.orEmpty().contains("antispider", ignoreCase = true)
                if (awaitingVerification) {
                    if (verificationPage) return
                    awaitingVerification = false
                    if (!syncing && hasSessionCookie()) validateAndSync()
                    return
                }
                val loginPage = url.orEmpty().contains("passport2.chaoxing.com") ||
                    url.orEmpty().contains("login", ignoreCase = true)
                if (!syncing && !loginPage && hasSessionCookie()) validateAndSync()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame && !syncing) {
                    progressView.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                }
            }
        }
        webView.webViewClient = loginWebViewClient

        if (hasSessionCookie()) {
            validateAndSync()
        } else {
            showLogin(L10n.str(R.string.str_0523))
        }
    }

    private fun hasSessionCookie(): Boolean {
        val cookie = ChaoxingSessionPolicy.origins.joinToString(";") {
            CookieManager.getInstance().getCookie(it).orEmpty()
        }
        return cookie.contains("_uid=") || cookie.contains("UID=")
    }

    private fun blockForeignNavigation(value: String): Boolean {
        val uri = Uri.parse(value)
        val host = uri.host.orEmpty()
        val allowed = uri.scheme == "https" &&
            (host == "chaoxing.com" || host.endsWith(".chaoxing.com"))
        if (!allowed) {
            Toast.makeText(this, L10n.str(R.string.str_0524), Toast.LENGTH_SHORT).show()
        }
        return !allowed
    }

    private fun validateAndSync() {
        if (syncing || isFinishing || isDestroyed) return
        syncing = true
        progressView.visibility = View.VISIBLE
        webView.visibility = View.VISIBLE
        scope.launch {
            try {
                // 记录同步开始时的写入代次：期间退出/清空过，保存时必须放弃旧结果。
                val started = withContext(Dispatchers.IO) {
                    LearningStore(applicationContext).readState().stamp
                }
                val client = ChaoxingClient()
                statusText.text = L10n.str(R.string.str_0525)
                val courses = withContext(Dispatchers.IO) {
                    client.fetchDisplayName()
                    client.fetchCurrentCourses()
                }
                resolveHomeworkUrls(courses) { homeworkUrls ->
                    scope.launch {
                        try {
                            if (isFinishing || isDestroyed) return@launch
                            val fetchResult = withContext(Dispatchers.IO) {
                                client.fetch(courses, homeworkUrls) { message ->
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) statusText.text = message
                                    }
                                }
                            }
                            saveAndFinish(fetchResult, courses, homeworkUrls, started)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            handleSyncError(error)
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                handleSyncError(error)
            }
        }
    }

    private fun resolveHomeworkUrls(
        courses: List<ChaoxingCourse>,
        onComplete: (Map<String, String>) -> Unit,
    ) {
        val results = mutableMapOf<String, String>()
        var index = 0

        fun nextCourse() {
            if (index >= courses.size) {
                webView.webViewClient = loginWebViewClient
                onComplete(results)
                return
            }
            val course = courses[index++]
            statusText.text = L10n.str(R.string.str_0747, index, courses.size, course.name)
            if (course.pageUrl.isBlank()) {
                nextCourse()
                return
            }
            var completed = false

            fun complete(value: String) {
                if (completed || isFinishing || isDestroyed) return
                completed = true
                if (value.isNotBlank()) results[course.identityKey()] = value
                nextCourse()
            }

            // 页面一直不回调 onPageFinished 时兜底，避免整个同步无限挂起。
            uiHandler.postDelayed({ complete("") }, 15_000)

            webView.webViewClient = object : WebViewClient() {
                private var pageHandled = false

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val blocked = blockForeignNavigation(request.url.toString())
                    if (blocked) view.post { complete("") }
                    return blocked
                }

                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? {
                    if (request.url.toString().contains("work/list", ignoreCase = true)) {
                        view.post { complete(request.url.toString()) }
                    }
                    return null
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    if (pageHandled) return
                    pageHandled = true
                    if (url.orEmpty().contains("passport2.chaoxing.com")) {
                        handleSyncError(
                            ChaoxingSessionExpiredException(L10n.str(R.string.str_0526))
                        )
                        return
                    }
                    checkWorkFrame(view, 0, ::complete)
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (request.isForMainFrame) view.post { complete("") }
                }
            }
            webView.loadUrl(course.pageUrl)
        }

        nextCourse()
    }

    private fun checkWorkFrame(
        view: WebView,
        attempt: Int,
        onComplete: (String) -> Unit,
    ) {
        view.evaluateJavascript(
            """
            (function() {
              var frames = Array.prototype.slice.call(document.querySelectorAll('iframe'));
              var resources = performance.getEntriesByType('resource')
                .map(function(entry) { return entry.name || ''; });
              var urls = frames.map(function(frame) { return frame.src || ''; }).concat(resources);
              var existing = urls.filter(function(url) {
                return /work\/list/i.test(url);
              })[0] || '';
              if (existing) return existing;
              if ($attempt > 0) return '';
              var candidates = Array.prototype.slice.call(document.querySelectorAll(
                'span.nav_content, [dataname], a, [role="tab"]'
              ));
              var tab = candidates.filter(function(node) {
                var text = (node.innerText || node.textContent || '').trim();
                var title = (node.getAttribute('title') || '').trim();
                var dataName = (
                  node.getAttribute('dataname') ||
                  node.getAttribute('data-dataname') ||
                  node.getAttribute('data') ||
                  ''
                ).toLowerCase();
                return text === '作业' || title === '作业' || dataName === 'zy';
              })[0];
              if (tab) tab.click();
              return '';
            })();
            """.trimIndent(),
        ) { raw ->
            val url = decodeJavascriptString(raw)
            when {
                !url.isNullOrBlank() -> onComplete(url)
                attempt < 10 -> uiHandler.postDelayed(
                    { if (!isFinishing && !isDestroyed) checkWorkFrame(view, attempt + 1, onComplete) },
                    250,
                )
                else -> onComplete("")
            }
        }
    }

    private fun decodeJavascriptString(value: String?): String? {
        if (value == null || value == "null" || value == "undefined") return null
        return when (val decoded = JSONTokener(value).nextValue()) {
            is String -> decoded
            else -> null
        }
    }

    private suspend fun saveAndFinish(
        result: ChaoxingFetchResult,
        courses: List<ChaoxingCourse>,
        homeworkUrls: Map<String, String>,
        started: LearningStoreStamp,
    ) {
        if (isFinishing || isDestroyed) return
        val store = LearningStore(applicationContext)
        val outcome = withContext(Dispatchers.IO) {
            coroutineContext.ensureActive()
            if (destroyed || isFinishing || isDestroyed) {
                return@withContext LearningCommitOutcome(LearningCommitDecision.BLOCKED)
            }
            val committed = store.commitMerged(
                started = started,
                requireSameRevision = false,
                canCommit = { !destroyed && !isFinishing && !isDestroyed },
            ) { existing -> result.mergedSnapshot(existing) }
            if (committed.decision != LearningCommitDecision.COMMITTED) {
                return@withContext committed
            }
            // 写会话路由前再确认没有退出/清空，避免旧会话复活。
            if (store.readState().stamp.ownerEpoch != started.ownerEpoch) {
                return@withContext LearningCommitOutcome(LearningCommitDecision.OWNER_CHANGED)
            }
            LearningSessionStore(applicationContext).write(
                displayName = committed.snapshot?.displayName
                    ?.takeIf { it.isNotBlank() }
                    ?: result.displayName,
                courses = courses,
                homeworkUrls = homeworkUrls,
            )
            committed
        }
        if (isFinishing || isDestroyed) return
        // 同步期间用户已退出学习通/清空本地数据：旧结果作废，直接关闭页面避免停在进度遮罩。
        if (outcome.decision == LearningCommitDecision.OWNER_CHANGED) {
            finish()
            return
        }
        if (outcome.decision == LearningCommitDecision.BLOCKED) return
        if (outcome.decision != LearningCommitDecision.COMMITTED) {
            Toast.makeText(this@LearningWebActivity, L10n.str(R.string.str_0530), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        CookieManager.getInstance().flush()
        if (result.hasUnknownScopes) {
            Toast.makeText(
                this@LearningWebActivity,
                L10n.str(R.string.str_learning_partial),
                Toast.LENGTH_LONG,
            ).show()
        } else {
            Toast.makeText(this@LearningWebActivity, L10n.str(R.string.str_0527), Toast.LENGTH_SHORT).show()
        }
        setResult(RESULT_OK)
        finish()
    }

    private fun handleSyncError(error: Exception) {
        // Activity 已销毁/正在结束时绝不能再操作 WebView 或弹提示（含返回键触发的完成流程）。
        if (error is CancellationException || isFinishing || isDestroyed) return
        if (error is ChaoxingSessionExpiredException) {
            syncing = false
            webView.webViewClient = loginWebViewClient
            CookieManager.getInstance().flush()
            showLogin(error.message ?: L10n.str(R.string.str_0528))
            return
        }
        if (error is ChaoxingVerificationRequiredException) {
            syncing = false
            awaitingVerification = true
            webView.webViewClient = loginWebViewClient
            progressView.visibility = View.GONE
            webView.visibility = View.VISIBLE
            Toast.makeText(
                this@LearningWebActivity,
                L10n.str(R.string.str_0529),
                Toast.LENGTH_LONG,
            ).show()
            webView.loadUrl(error.verifyUrl)
            return
        }
        syncing = false
        webView.webViewClient = loginWebViewClient
        progressView.visibility = View.GONE
        webView.visibility = View.VISIBLE
        if (webView.url == null) webView.loadUrl(LOGIN_URL)
        Toast.makeText(
            this@LearningWebActivity,
            error.message ?: L10n.str(R.string.str_0530),
            Toast.LENGTH_LONG,
        ).show()
    }

    private fun showLogin(message: String) {
        progressView.visibility = View.GONE
        webView.visibility = View.VISIBLE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (webView.url == null) webView.loadUrl(LOGIN_URL)
        else if (
            webView.url?.contains("passport2.chaoxing.com") != true &&
            webView.url?.contains("login") != true
        ) {
            webView.loadUrl(LOGIN_URL)
        }
    }

    override fun onDestroy() {
        destroyed = true
        uiHandler.removeCallbacksAndMessages(null)
        scope.cancel()
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val LOGIN_URL =
            "https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com"

        fun intent(context: Context): Intent =
            Intent(context, LearningWebActivity::class.java)
    }
}
