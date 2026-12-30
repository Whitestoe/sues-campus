package com.sues.campusassistant.data

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WebSessionCleaner {
    private const val EXPIRES = "Thu, 01 Jan 1970 00:00:00 GMT"
    fun clearLearning() {
        val manager = CookieManager.getInstance()
        val urls = ChaoxingSessionPolicy.origins
        val names = urls
            .flatMap { url -> cookieNames(manager.getCookie(url)) }
            .plus(ChaoxingSessionPolicy.coreCookieNames)
            .filter(String::isNotBlank)
            .toSet()
        val domains = urls.mapNotNull { Uri.parse(it).host }.toSet()
        names.forEach { name ->
            urls.forEach { url -> manager.setCookie(url, expiredCookie(name)) }
            domains.forEach { domain ->
                manager.setCookie("https://$domain", expiredCookie(name))
                manager.setCookie("https://$domain", expiredCookie(name, domain))
                manager.setCookie("https://$domain", expiredCookie(name, ".$domain"))
            }
        }
        manager.flush()
        // localStorage/IndexedDB 里可能缓存着 uid、令牌或上次课程列表；只删 cookie 会留下半登录态。
        val storage = WebStorage.getInstance()
        urls.forEach { storage.deleteOrigin(it) }
    }

    suspend fun clearAll(context: Context) {
        // WebView 的 Cookie/Storage API 只能在主线程调用；缓存目录删除则放到 IO，
        // 避免“清除全部本地数据”阻塞主线程或在页面销毁时被取消。
        withContext(Dispatchers.Main.immediate) {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
        }
        withContext(Dispatchers.IO) {
            context.cacheDir.deleteRecursively()
        }
    }

    private fun cookieNames(header: String?): List<String> =
        header.orEmpty().split(';').mapNotNull { item ->
            item.substringBefore('=', "").trim().takeIf(String::isNotBlank)
        }

    private fun expiredCookie(name: String, domain: String? = null): String =
        buildString {
            append("$name=; Max-Age=0; Expires=$EXPIRES; Path=/")
            if (domain != null) append("; Domain=$domain")
        }
}
