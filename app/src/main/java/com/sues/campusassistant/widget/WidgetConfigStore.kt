package com.sues.campusassistant.widget

import android.content.Context

class WidgetConfigStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "campus-app-widgets",
        Context.MODE_PRIVATE,
    )

    fun read(appWidgetId: Int, fallbackKind: WidgetKind): WidgetConfig =
        preferences.getString(key(appWidgetId), null)
            ?.let { raw -> runCatching { WidgetConfig.fromJson(raw, fallbackKind) }.getOrNull() }
            ?: WidgetConfig(fallbackKind)

    fun write(appWidgetId: Int, config: WidgetConfig) {
        preferences.edit().putString(key(appWidgetId), config.normalized().toJson()).apply()
    }

    fun delete(appWidgetIds: IntArray) {
        val editor = preferences.edit()
        appWidgetIds.forEach { id -> editor.remove(key(id)) }
        editor.apply()
    }

    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun key(appWidgetId: Int) = "widget-$appWidgetId"
}
