package com.sues.campusassistant.data

import java.util.Locale

/**
 * 学习通登录态分布在多个子域：SSO 登录页、课程页、作业/考试接口和移动端接口各自可能落 cookie。
 * 这里集中列出清理范围，避免只清 i/passport2/sso 后，课程页仍带着旧会话自动登录。
 */
internal object ChaoxingSessionPolicy {
    const val COOKIE_DOMAIN = "chaoxing.com"

    val hosts = listOf(
        "chaoxing.com",
        "www.chaoxing.com",
        "i.chaoxing.com",
        "passport2.chaoxing.com",
        "sso.chaoxing.com",
        "mooc1.chaoxing.com",
        "mooc2.chaoxing.com",
        "mooc1-api.chaoxing.com",
        "mooc2-ans.chaoxing.com",
        "mobilelearn.chaoxing.com",
        "studyh5.chaoxing.com",
        "mooc1-1.chaoxing.com",
        "mooc1-2.chaoxing.com",
        "x.chaoxing.com",
    )

    val origins: List<String> = hosts.map { "https://$it" }

    /**
     * 即使某个入口的 cookie 当前读不到（例如 HttpOnly 或路径不同），也主动过期这些已知会话名。
     * 另加从各入口 Cookie 头里动态收集到的全部名字，覆盖服务端以后新增的 cookie。
     */
    val coreCookieNames = listOf(
        "_uid",
        "UID",
        "uid",
        "uf",
        "ufid",
        "fid",
        "lv",
        "vc",
        "vc2",
        "vc3",
        "passport",
    )

    fun ownsHost(host: String?): Boolean {
        val normalized = host?.trim()?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        return normalized == COOKIE_DOMAIN || normalized.endsWith(".$COOKIE_DOMAIN")
    }
}
