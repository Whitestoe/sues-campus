package com.sues.campusassistant

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * 非 Compose 代码访问字符串资源的最小入口。
 *
 * 服务、ViewModel、通知等位置没有 CompositionLocal，统一从这里取文案；
 * 早于 Application.onCreate 的调用（极少数系统回调）才会拿不到上下文，此时返回兜底文案。
 */
object L10n {

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var testResolver: ((Int, Array<out Any>) -> String)? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * 仅 JVM 单元测试使用：没有 Application 时注入文案解析，避免 [str] 返回空串。
     * 传 null 可恢复默认行为。
     */
    internal fun useResolverForTests(resolver: ((Int, Array<out Any>) -> String)?) {
        testResolver = resolver
    }

    fun str(@StringRes id: Int, vararg args: Any): String {
        val resolver = testResolver
        if (resolver != null) return resolver(id, args)
        val context = appContext ?: return ""
        return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
    }

    fun pluralStr(@PluralsRes id: Int, quantity: Int, vararg args: Any): String {
        val context = appContext ?: return ""
        return context.resources.getQuantityString(id, quantity, *args)
    }
}

/** 自定义 Application：尽早拿到进程级 Context，供 L10n 使用；并套用应用内语言。 */
class CampusApplication : android.app.Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LanguageSettings.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        LanguageSettings.applyTo(this)
        L10n.init(this)
    }
}
