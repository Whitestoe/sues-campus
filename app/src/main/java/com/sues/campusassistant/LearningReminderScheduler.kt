package com.sues.campusassistant

import android.content.Context
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

object LearningReminderScheduler {
    private const val PREFS = "learning-reminders"
    private const val HOMEWORK_ENABLED = "homework_enabled"
    private const val HOMEWORK_BASE = 9000
    private const val HOMEWORK_MAX = 9080
    private const val EXAM_BASE = 9100
    private const val EXAM_MAX = 9140
    private const val REMINDER_OFFSET_MS = 2L * 60 * 60 * 1000

    fun isHomeworkEnabled(context: Context): Boolean =
        preferences(context).getBoolean(HOMEWORK_ENABLED, false)

    fun setHomeworkEnabled(
        context: Context,
        snapshot: LearningSnapshot?,
        enabled: Boolean,
    ): Boolean {
        val preferences = preferences(context)
        val previous = preferences.getBoolean(HOMEWORK_ENABLED, false)
        if (!preferences.edit().putBoolean(HOMEWORK_ENABLED, enabled).commit()) return false
        return try {
            refresh(context, snapshot)
            true
        } catch (_: Exception) {
            runCatching {
                preferences.edit().putBoolean(HOMEWORK_ENABLED, previous).commit()
            }
            runCatching { refresh(context, snapshot) }
            false
        }
    }

    fun refresh(context: Context, snapshot: LearningSnapshot?) {
        AcademicReminderScheduler.cancelRange(context, HOMEWORK_BASE, HOMEWORK_MAX)
        AcademicReminderScheduler.cancelRange(context, EXAM_BASE, EXAM_MAX)
        snapshot ?: return
        val now = System.currentTimeMillis()
        if (isHomeworkEnabled(context)) {
            scheduleItems(
                context = context,
                items = snapshot.items.filter { it.kind == LearningItemKind.HOMEWORK },
                now = now,
                requestCodeBase = HOMEWORK_BASE,
                limit = HOMEWORK_MAX - HOMEWORK_BASE,
                title = L10n.str(R.string.str_0536),
                eventLabel = L10n.str(R.string.str_0537),
            )
        }
        if (AcademicReminderScheduler.isExamEnabled(context)) {
            scheduleItems(
                context = context,
                items = snapshot.items.filter { it.kind == LearningItemKind.EXAM },
                now = now,
                requestCodeBase = EXAM_BASE,
                limit = EXAM_MAX - EXAM_BASE,
                title = L10n.str(R.string.str_0538),
                eventLabel = L10n.str(R.string.str_0539),
            )
        }
    }

    fun clear(context: Context) {
        AcademicReminderScheduler.cancelRange(context, HOMEWORK_BASE, HOMEWORK_MAX)
        AcademicReminderScheduler.cancelRange(context, EXAM_BASE, EXAM_MAX)
        preferences(context).edit().clear().apply()
    }

    private fun scheduleItems(
        context: Context,
        items: List<LearningItem>,
        now: Long,
        requestCodeBase: Int,
        limit: Int,
        title: String,
        eventLabel: String,
    ) {
        items.asSequence()
            .filter { it.eventAt != null && it.eventAt > now }
            .sortedBy { it.eventAt }
            .take(limit)
            .forEachIndexed { index, item ->
                val eventAt = item.eventAt ?: return@forEachIndexed
                val triggerAt = reminderTriggerAt(eventAt)
                if (triggerAt <= now) return@forEachIndexed
                val triggerTime = Instant.ofEpochMilli(triggerAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDateTime()
                AcademicReminderScheduler.schedule(
                    context = context,
                    requestCode = requestCodeBase + index,
                    triggerAt = triggerTime,
                    title = title,
                    body = buildString {
                        append(item.course.ifBlank { title })
                        append(" · ")
                        append(item.title)
                        append("\n$eventLabel ")
                        append(SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(eventAt)))
                    },
                )
            }
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    internal fun reminderTriggerAt(eventAt: Long): Long = eventAt - REMINDER_OFFSET_MS
}
