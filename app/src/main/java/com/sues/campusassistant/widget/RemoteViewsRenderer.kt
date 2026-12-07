package com.sues.campusassistant.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.sues.campusassistant.AcademicStoreProvider
import com.sues.campusassistant.MainActivity
import com.sues.campusassistant.R
import com.sues.campusassistant.data.CampusCardStore
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.AppearanceStore
import com.sues.campusassistant.ui.appearance.BackgroundMode
import com.sues.campusassistant.ui.appearance.ThemeMode
import java.time.LocalDateTime

internal class RemoteViewsRenderer(
    private val context: Context,
    private val defaultKind: WidgetKind,
) {
    private val configStore = WidgetConfigStore(context)
    private val appearanceStore = AppearanceStore(context)
    private val appSettings by lazy { appearanceStore.read() }
    private val academic by lazy { AcademicStoreProvider.read(context) }
    private val learning by lazy { LearningStore(context).read() }
    private val card by lazy { CampusCardStore(context).read() }

    fun render(manager: AppWidgetManager, appWidgetId: Int, options: Bundle) {
        val config = configStore.read(appWidgetId, defaultKind)
        val size = WidgetSize.forWidth(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH))
        val large = size == WidgetSize.LARGE
        val content = WidgetContentFactory.select(
            kind = config.kind,
            academic = academic,
            learning = learning,
            card = card,
            now = LocalDateTime.now(),
            nowMillis = System.currentTimeMillis(),
            large = large,
        )
        val systemDark = (
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
            )
        val themeMode = appSettings.appearanceMode.resolveThemeMode(systemDark)
        val palette = config.themePreset?.let {
            AppearancePalettes.find(it).palette(themeMode)
        } ?: AppearancePalettes.resolve(appSettings, themeMode)
        val layout = if (large) R.layout.widget_campus_large else R.layout.widget_campus_small
        val views = RemoteViews(context.packageName, layout).apply {
            setImageViewBitmap(
                R.id.widget_background,
                WidgetBackgroundRenderer.render(
                    width = if (large) 480 else 240,
                    height = 240,
                    palette = palette,
                    mode = BackgroundMode.THEME,
                    solidColor = config.solidColor ?: appSettings.solidColor,
                    opacity = 1f,
                    dimAmount = 0f,
                    imageFile = null,
                ),
            )
            setTextViewText(R.id.widget_title, content.title)
            setTextViewText(R.id.widget_badge, content.badge)
            setTextViewText(R.id.widget_primary, content.primary)
            setTextViewText(R.id.widget_secondary, content.secondary)
            setTextViewText(R.id.widget_tertiary, content.tertiary)
            setTextViewText(R.id.widget_detail, content.detail)
            setInt(R.id.widget_accent, "setBackgroundColor", palette.accent.toArgb())
            setTextColor(R.id.widget_title, palette.secondaryText.toArgb())
            setTextColor(R.id.widget_badge, palette.accent.toArgb())
            setTextColor(R.id.widget_primary, palette.primaryText.toArgb())
            setTextColor(R.id.widget_secondary, palette.secondaryText.toArgb())
            setTextColor(R.id.widget_tertiary, palette.accent.toArgb())
            setTextColor(R.id.widget_detail, palette.tertiaryText.toArgb())
            setOptionalVisibility(R.id.widget_badge, content.badge)
            setOptionalVisibility(R.id.widget_secondary, content.secondary)
            setOptionalVisibility(R.id.widget_tertiary, content.tertiary)
            setOptionalVisibility(R.id.widget_detail, content.detail)
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    Intent(context, MainActivity::class.java)
                        .setAction("com.sues.campusassistant.action.OPEN_PAGE")
                        .putExtra("page", config.kind.page)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun RemoteViews.setOptionalVisibility(viewId: Int, text: String) {
        setViewVisibility(viewId, if (text.isBlank()) View.GONE else View.VISIBLE)
    }
}
