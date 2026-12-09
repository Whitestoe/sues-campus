package com.sues.campusassistant.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.sues.campusassistant.NextClassWidgetProvider

object CampusAppWidgets {
    private val providers = listOf(
        ProviderSpec(NextClassWidgetProvider::class.java, WidgetKind.NEXT_CLASS),
        ProviderSpec(ExamWidgetProvider::class.java, WidgetKind.EXAMS),
        ProviderSpec(LearningWidgetProvider::class.java, WidgetKind.LEARNING),
        ProviderSpec(CampusCardWidgetProvider::class.java, WidgetKind.CAMPUS_CARD),
    )

    fun updateAll(context: Context) {
        providers.forEach { provider ->
            update(context, provider.providerClass, provider.defaultKind)
        }
    }

    fun update(context: Context, appWidgetId: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val info = manager.getAppWidgetInfo(appWidgetId) ?: return
        val spec = providers.firstOrNull { it.providerClass.name == info.provider.className } ?: return
        update(context, spec.providerClass, spec.defaultKind, intArrayOf(appWidgetId))
    }

    internal fun update(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        defaultKind: WidgetKind,
        appWidgetIds: IntArray? = null,
        options: Bundle? = null,
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = appWidgetIds ?: manager.getAppWidgetIds(ComponentName(context, providerClass))
        if (ids.isEmpty()) return
        val renderer = RemoteViewsRenderer(context, defaultKind)
        ids.forEach { id ->
            runCatching {
                renderer.render(manager, id, options ?: manager.getAppWidgetOptions(id))
            }.onFailure { error ->
                Log.e("CampusAppWidgets", "widget #$id ($defaultKind) render failed", error)
                // 失败也推一张兜底卡片，避免桌面停在空白占位且没有任何提示。
                runCatching {
                    manager.updateAppWidget(
                        id,
                        RemoteViewsRenderer.placeholder(context, defaultKind),
                    )
                }.onFailure { fallbackError ->
                    Log.e("CampusAppWidgets", "widget #$id placeholder failed", fallbackError)
                }
            }
        }
    }

    private data class ProviderSpec(
        val providerClass: Class<out AppWidgetProvider>,
        val defaultKind: WidgetKind,
    )
}

abstract class CampusWidgetProvider : AppWidgetProvider() {
    abstract val defaultKind: WidgetKind

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        CampusAppWidgets.update(context, javaClass, defaultKind, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        CampusAppWidgets.update(
            context,
            javaClass,
            defaultKind,
            intArrayOf(appWidgetId),
            newOptions,
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetConfigStore(context).delete(appWidgetIds)
    }
}

class ExamWidgetProvider : CampusWidgetProvider() {
    override val defaultKind = WidgetKind.EXAMS
}

class LearningWidgetProvider : CampusWidgetProvider() {
    override val defaultKind = WidgetKind.LEARNING
}

class CampusCardWidgetProvider : CampusWidgetProvider() {
    override val defaultKind = WidgetKind.CAMPUS_CARD
}
