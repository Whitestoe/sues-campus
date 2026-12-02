package com.sues.campusassistant.data

import android.content.Context

/** 学习通新事项监听测试开关，默认关闭。 */
object LearningMonitorStore {
    private const val PREFS = "learning-monitor"
    private const val ENABLED = "enabled"
    private const val PENDING_ENABLE = "pending_enable"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(ENABLED, enabled)
            .putBoolean(PENDING_ENABLE, false)
            .apply()
    }

    fun hasPendingEnable(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(PENDING_ENABLE, false)

    fun setPendingEnable(context: Context, pending: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PENDING_ENABLE, pending)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}
