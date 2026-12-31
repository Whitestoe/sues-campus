package com.sues.campusassistant.data

import android.content.Context
import org.json.JSONArray

class NavigationOrderStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(): List<String> {
        return decode(preferences.getString(KEY_ORDER, null))
    }

    fun write(order: List<String>) {
        val normalized = normalize(order)
        preferences.edit()
            .putString(KEY_ORDER, JSONArray(normalized).toString())
            .apply()
    }

    fun isVisible(pageName: String): Boolean =
        preferences.getBoolean("$KEY_VISIBLE$pageName", true)

    fun writeVisible(pageName: String, visible: Boolean) {
        preferences.edit().putBoolean("$KEY_VISIBLE$pageName", visible).apply()
    }

    fun readVisibility(): Map<String, Boolean> =
        DEFAULT_ORDER.associateWith(::isVisible)

    fun clear() {
        preferences.edit().clear().apply()
    }

    companion object {
        private const val PREFS = "navigation-order"
        private const val KEY_ORDER = "page-order"
        private const val KEY_VISIBLE = "visible-"

        val DEFAULT_ORDER = listOf(
            "HOME",
            "CAMPUS_CARD",
            "ACADEMIC",
            "GRADES",
            "EXAMS",
            "DELIVERY",
            "LEARNING",
            "WEBSITES",
            "LAUNDRY",
            "TOOLBOX",
            "ACCOUNT",
        )

        fun normalize(names: List<String>): List<String> {
            val known = names
                .filter {
                    it != "HOME" &&
                        it != "TOOLBOX" &&
                        it != "ACCOUNT" &&
                        DEFAULT_ORDER.contains(it)
                }
                .distinct()
            return listOf("HOME") +
                known +
                DEFAULT_ORDER.filter {
                    it != "HOME" &&
                        it != "TOOLBOX" &&
                        it != "ACCOUNT" &&
                        it !in known
                } +
                listOf("TOOLBOX", "ACCOUNT")
        }

        /** null 或损坏时回退默认；合法空数组按既有规则也恢复默认顺序。 */
        fun decode(raw: String?): List<String> {
            if (raw == null) return DEFAULT_ORDER
            val names = runCatching {
                val array = JSONArray(raw)
                List(array.length()) { array.optString(it) }
            }.getOrNull() ?: return DEFAULT_ORDER
            return normalize(names)
        }
    }
}
