package com.sues.campusassistant

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sues.campusassistant.data.AcademicSchedule
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.ExamStatus
import java.time.LocalDateTime

object AcademicReminderScheduler {
    private const val PREFS = "academic-reminders"
    private const val COURSE_ENABLED = "course_enabled"
    private const val EXAM_ENABLED = "exam_enabled"
    private const val COURSE_BASE = 1000
    private const val COURSE_MAX = 1080
    private const val EXAM_BASE = 5000
    private const val EXAM_MAX = 5040
    private const val ACTION_REMINDER = "com.sues.campusassistant.ACADEMIC_REMINDER"

    fun isCourseEnabled(context: Context): Boolean =
        preferences(context).getBoolean(COURSE_ENABLED, false)

    fun isExamEnabled(context: Context): Boolean =
        preferences(context).getBoolean(EXAM_ENABLED, false)

    fun setCourseEnabled(
        context: Context,
        snapshot: AcademicSnapshot?,
        enabled: Boolean,
    ): Boolean = setEnabled(
        preferences = preferences(context),
        key = COURSE_ENABLED,
        enabled = enabled,
    ) { requested ->
        if (requested) scheduleCourses(context, snapshot)
        else cancelRange(context, COURSE_BASE, COURSE_MAX)
    }

    fun setExamEnabled(
        context: Context,
        snapshot: AcademicSnapshot?,
        enabled: Boolean,
    ): Boolean = setEnabled(
        preferences = preferences(context),
        key = EXAM_ENABLED,
        enabled = enabled,
    ) { requested ->
        if (requested) scheduleExams(context, snapshot)
        else cancelRange(context, EXAM_BASE, EXAM_MAX)
    }

    private inline fun setEnabled(
        preferences: android.content.SharedPreferences,
        key: String,
        enabled: Boolean,
        apply: (Boolean) -> Unit,
    ): Boolean {
        val previous = preferences.getBoolean(key, false)
        if (!preferences.edit().putBoolean(key, enabled).commit()) return false
        return try {
            apply(enabled)
            true
        } catch (_: Exception) {
            runCatching { preferences.edit().putBoolean(key, previous).commit() }
            runCatching { apply(previous) }
            false
        }
    }

    fun refresh(context: Context, snapshot: AcademicSnapshot?) {
        if (isCourseEnabled(context)) scheduleCourses(context, snapshot)
        else cancelRange(context, COURSE_BASE, COURSE_MAX)
        if (isExamEnabled(context)) scheduleExams(context, snapshot)
        else cancelRange(context, EXAM_BASE, EXAM_MAX)
    }

    fun clear(context: Context) {
        cancelRange(context, COURSE_BASE, COURSE_MAX)
        cancelRange(context, EXAM_BASE, EXAM_MAX)
        preferences(context).edit().clear().apply()
    }

    private fun scheduleCourses(context: Context, snapshot: AcademicSnapshot?) {
        cancelRange(context, COURSE_BASE, COURSE_MAX)
        snapshot ?: return
        val now = LocalDateTime.now()
        val occurrences = AcademicSchedule.occurrences(
            snapshot,
            now.toLocalDate(),
            now.toLocalDate().plusDays(14),
        )
        occurrences.take(80).forEachIndexed { index, occurrence ->
            val trigger = occurrence.startsAt.minusMinutes(15)
            if (!trigger.isAfter(now)) return@forEachIndexed
            val end = occurrence.endTime?.toString().orEmpty()
            val body = buildString {
                append(occurrence.entry.course)
                if (occurrence.entry.room.isNotBlank()) append(" · ${occurrence.entry.room}")
                append("\n${occurrence.startTime}")
                if (end.isNotBlank()) append("–$end")
            }
            val requestCode = COURSE_BASE + index
            schedule(
                context = context,
                requestCode = requestCode,
                triggerAt = trigger,
                title = L10n.str(R.string.str_0531),
                body = body,
            )
        }
    }

    private fun scheduleExams(context: Context, snapshot: AcademicSnapshot?) {
        cancelRange(context, EXAM_BASE, EXAM_MAX)
        snapshot ?: return
        val now = LocalDateTime.now()
        snapshot.exams.asSequence()
            .filter { !ExamStatus.isFinished(it.status) }
            .mapNotNull(AcademicSchedule::examOccurrence)
            .filter { it.startsAt >= now }
            .sortedBy { it.startsAt }
            .take(40)
            .forEachIndexed { index, occurrence ->
                val trigger = examReminderTrigger(occurrence.startsAt)
                if (!trigger.isAfter(now)) return@forEachIndexed
                val requestCode = EXAM_BASE + index
                schedule(
                    context = context,
                    requestCode = requestCode,
                    triggerAt = trigger,
                    title = L10n.str(R.string.str_0532),
                    body = buildString {
                        append(occurrence.entry.course.ifBlank { L10n.str(R.string.str_0533) })
                        append("\n${occurrence.entry.time}")
                        if (occurrence.entry.location.isNotBlank()) {
                            append(" · ${occurrence.entry.location}")
                        }
                    },
                )
            }
    }

    internal fun schedule(
        context: Context,
        requestCode: Int,
        triggerAt: LocalDateTime,
        title: String,
        body: String,
    ) {
        ensureChannel(context)
        val intent = Intent(context, AcademicReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .putExtra("id", requestCode)
            .putExtra("title", title)
            .putExtra("body", body)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarm = context.getSystemService(AlarmManager::class.java)
        val millis = triggerAt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }

    internal fun cancelRange(context: Context, first: Int, last: Int) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        for (id in first until last) {
            val intent = Intent(context, AcademicReminderReceiver::class.java)
                .setAction(ACTION_REMINDER)
            PendingIntent.getBroadcast(
                context,
                id,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )?.let(alarm::cancel)
        }
    }

    internal fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                L10n.str(R.string.str_0534),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = L10n.str(R.string.str_0535)
            }
        )
    }

    internal fun examReminderTrigger(startsAt: LocalDateTime): LocalDateTime =
        startsAt.minusHours(2)

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    const val CHANNEL_ID = "academic_reminders"
}
