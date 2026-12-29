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
    private const val ACTION = "com.sues.campusassistant.LAUNDRY_REMINDER"
    private const val PREFS = "laundry-reminders"
    private const val KEY_ENABLED = "completion_enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean, order: LaundryOrder?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        if (enabled && order?.running == true) schedule(context, order) else cancel(context)
    }

    fun schedule(context: Context, order: LaundryOrder) {
        cancel(context)
        if (!isEnabled(context)) return
        if (!order.running) return
        val finishAt = finishAtMillis(order) ?: return
        if (finishAt <= System.currentTimeMillis()) return
        AcademicReminderScheduler.ensureChannel(context)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, AcademicReminderReceiver::class.java)
                .setAction(ACTION)
                .putExtra("id", REQUEST_CODE)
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
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENABLED)
            .apply()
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
