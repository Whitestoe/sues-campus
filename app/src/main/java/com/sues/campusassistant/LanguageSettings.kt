package com.sues.campusassistant

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * 应用内界面语言。
 *
 * API 33 及以上交给系统的 per-app language（[LocaleManager]），系统设置里的
 * “应用语言”和这里的选项是同一份状态；API 33 以下用 SharedPreferences 保存，
 * 并在 Application/Activity 创建时替换资源配置。
 */
object LanguageSettings {
    const val SYSTEM = ""
    const val CHINESE = "zh-CN"
    const val ENGLISH = "en"

    private const val PREFS = "ui_language"
    private const val KEY = "tag"

    fun current(context: Context): String {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
            if (locales == null || locales.isEmpty) SYSTEM else locales[0].toLanguageTag()
        } else {
            preferences(context).getString(KEY, SYSTEM).orEmpty()
        }
        return when {
            tag.startsWith("zh", ignoreCase = true) -> CHINESE
            tag.startsWith("en", ignoreCase = true) -> ENGLISH
            else -> SYSTEM
        }
    }

    fun apply(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(tag)
                }
            return
        }
        preferences(context).edit().putString(KEY, tag).apply()
        applyTo(context)
        (context as? Activity)?.recreate()
    }

    /** API 33 以下：把已保存的语言套到当前上下文（Application 与 Activity 都要调用）。 */
    fun applyTo(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
        val configuration = localizedConfiguration(context)
        Locale.setDefault(configuration.locales[0])
        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(configuration, context.resources.displayMetrics)
    }

    /** API 33 以下：在 attachBaseContext 里替换资源上下文。 */
    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
        val configuration = localizedConfiguration(context)
        Locale.setDefault(configuration.locales[0])
        return context.createConfigurationContext(configuration)
    }

    private fun localizedConfiguration(context: Context): Configuration {
        val tag = preferences(context).getString(KEY, SYSTEM).orEmpty()
        val locale = if (tag.isEmpty()) {
            Resources.getSystem().configuration.locales[0]
        } else {
            Locale.forLanguageTag(tag)
        }
        return Configuration(context.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
