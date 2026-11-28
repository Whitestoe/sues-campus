package com.sues.campusassistant

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.sues.campusassistant.data.AcademicSchedule
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class NextClassWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = AcademicStoreProvider.read(context)
        val now = LocalDateTime.now()
        val nextCourse = AcademicSchedule.nextCourse(snapshot, now)
        val nextExam = AcademicSchedule.nextExam(snapshot, now)
        val timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_next_class).apply {
                setTextViewText(
                    R.id.widget_course_name,
                    nextCourse?.entry?.course ?: "暂无后续课程",
                )
                setTextViewText(
                    R.id.widget_course_time,
                    nextCourse?.let {
                        listOfNotNull(
                            timeFormat.format(it.startsAt),
                            it.entry.room.takeIf(String::isNotBlank),
                        ).joinToString(" · ")
                    } ?: "更新教务信息后显示",
                )
                setTextViewText(
                    R.id.widget_exam,
                    nextExam?.let {
                        "待考 · ${it.entry.course} ${it.entry.time}"
                    } ?: "暂无待考考试",
                )
                setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(
                        context,
                        widgetId,
                        Intent(context, MainActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        ),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NextClassWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                Intent(context, NextClassWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }.also(context::sendBroadcast)
            }
        }
    }
}
