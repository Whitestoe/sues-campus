package com.sues.campusassistant.data

import android.content.Context
import org.json.JSONArray

enum class HomeModule(val label: String) {
    NEXT_CLASS("下一节课"),
    CAMPUS_CARD("校园卡"),
    LEARNING("学习通"),
    EXAM("考试安排"),
    ELECTRICITY("宿舍余电"),
    GRADES("成绩"),
}

class HomeLayoutStore(private val context: Context) {
    fun read(): List<HomeModule> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAYOUT, null)
            ?: return normalize(emptyList())
        val names = runCatching {
            val array = JSONArray(raw)
            List(array.length()) { array.optString(it) }
        }.getOrDefault(emptyList())
        return normalize(names)
    }

    fun write(modules: List<HomeModule>) {
        val normalized = normalize(modules.map(HomeModule::name))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, JSONArray(normalized.map(HomeModule::name)).toString())
            .apply()
    }

    fun clear() {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    companion object {
        private const val PREFS = "home-layout"
        private const val KEY_LAYOUT = "module-order"
        private val DEFAULT = listOf(
            HomeModule.NEXT_CLASS,
            HomeModule.CAMPUS_CARD,
            HomeModule.LEARNING,
            HomeModule.EXAM,
        )

        fun normalize(names: List<String>): List<HomeModule> {
            val result = names.mapNotNull { name ->
                HomeModule.entries.firstOrNull { it.name == name }
            }.distinct()
            return result.ifEmpty { DEFAULT }
        }
    }
}
