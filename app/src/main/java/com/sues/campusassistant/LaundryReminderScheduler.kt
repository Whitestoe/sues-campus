package com.sues.campusassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sues.campusassistant.model.LaundryOrder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeParseException

object LaundryReminderScheduler {
    private const val REQUEST_CODE = 9500
    internal const val ACTION = "com.sues.campusassistant.LAUNDRY_REMINDER"
    internal const val EXTRA_REMINDER_KEY = "reminder_key"
    private const val PREFS = "laundry-reminders"
    private const val KEY_ENABLED = "completion_enabled"
    private const val KEY_REMINDED_PREFIX = "reminded:"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean, order: LaundryOrder?): Boolean {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = preferences.getBoolean(KEY_ENABLED, false)
        if (!preferences.edit().putBoolean(KEY_ENABLED, enabled).commit()) return false
        return try {
            if (enabled && order?.running == true) schedule(context, order) else cancel(context)
            true
        } catch (_: Exception) {
            runCatching { preferences.edit().putBoolean(KEY_ENABLED, previous).commit() }
            runCatching {
                if (previous && order?.running == true) schedule(context, order) else cancel(context)
            }
            false
        }
    }

    fun schedule(context: Context, order: LaundryOrder) {
        cancel(context)
        if (!isEnabled(context)) return
        if (!order.running) return
        val reminderKey = reminderKey(order)
        if (reminderKey.isNotBlank() && hasReminded(context, reminderKey)) return
        val finishAt = finishAtMillis(order) ?: return
        if (finishAt <= System.currentTimeMillis()) return
        AcademicReminderScheduler.ensureChannel(context)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, AcademicReminderReceiver::class.java)
                .setAction(ACTION)
                .putExtra("id", REQUEST_CODE)
                .putExtra(EXTRA_REMINDER_KEY, reminderKey)
                .putExtra("title", order.completionTitle)
                .putExtra(
                    "body",
                    listOfNotNull(order.storeName, order.deviceNo)
                        .filter(String::isNotBlank)
                        .joinToString(" · ")
                        .ifBlank { L10n.str(R.string.str_0796) }
                        .let { "$it\n${L10n.str(R.string.str_0797)}" },
                ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarm = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finishAt, pending)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finishAt, pending)
        }
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, AcademicReminderReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pending?.let(alarm::cancel)
    }

    fun clear(context: Context) {
        cancel(context)
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = preferences.edit().remove(KEY_ENABLED)
        preferences.all.keys
            .filter { it.startsWith(KEY_REMINDED_PREFIX) }
            .forEach(editor::remove)
        editor.apply()
    }

    /** 订单刷新会改变 remainSeconds/fetchedAt，但订单号和开洗时间在同一个周期内保持不变。 */
    internal fun reminderKey(order: LaundryOrder): String {
        val orderId = order.orderId.trim()
        if (orderId.isEmpty()) return ""
        return "$orderId|${order.washStartTime.orEmpty()}"
    }

    internal fun hasReminded(context: Context, reminderKey: String): Boolean =
        reminderKey.isNotBlank() &&
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_REMINDED_PREFIX + reminderKey, false)

    internal fun markReminded(context: Context, reminderKey: String) {
        if (reminderKey.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REMINDED_PREFIX + reminderKey, true)
            .commit()
    }

    internal fun finishAtMillis(order: LaundryOrder): Long? {
        if (order.remainSeconds > 0) {
            return order.fetchedAt + order.remainSeconds * 1_000L
        }
        val startMillis = parseMillis(order.washStartTime) ?: return null
        if (order.workMinutes <= 0) return null
        return startMillis + order.workMinutes * 60_000L
    }

    private fun parseMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return try {
            Instant.parse(raw).toEpochMilli()
        } catch (_: DateTimeParseException) {
            runCatching {
                java.time.LocalDateTime.parse(raw)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
    }
}

/**
 * 到点后的自动刷新只允许每个订单周期触发一次。订单结束、换单或同一订单重新开洗时 key 会变化，
 * 用户手动刷新不受这里限制。
 */
internal class LaundryFinishRefreshGate {
    private var consumedOrderKey = ""

    fun consume(order: LaundryOrder?): Boolean {
        if (order == null || !order.running) return false
        val key = LaundryReminderScheduler.reminderKey(order)
            .ifBlank { order.washStartTime.orEmpty().trim() }
        if (key.isBlank() || key == consumedOrderKey) return false
        consumedOrderKey = key
        return true
    }
}
