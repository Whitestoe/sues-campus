package com.sues.campusassistant.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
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
import com.sues.campusassistant.ui.appearance.SemanticPalette
import com.sues.campusassistant.ui.appearance.ThemeMode
import java.time.LocalDateTime

internal class RemoteViewsRenderer(
    private val context: Context,
    private val defaultKind: WidgetKind,
) {
    private val configStore = WidgetConfigStore(context)
    private val appearanceStore = AppearanceStore(context)
    private val density = context.resources.displayMetrics.density
    private val appSettings by lazy { appearanceStore.read() }
    private val academic by lazy { AcademicStoreProvider.read(context) }
    private val learning by lazy { LearningStore(context).read() }
    private val card by lazy { CampusCardStore(context).read() }

    fun render(manager: AppWidgetManager, appWidgetId: Int, options: Bundle) {
        val config = configStore.read(appWidgetId, defaultKind)
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val size = WidgetSize.forBounds(widthDp, heightDp)
        val withList = size == WidgetSize.T3 || size == WidgetSize.T4
        val content = WidgetContentFactory.select(
            kind = config.kind,
            academic = academic,
            learning = learning,
            card = card,
            now = LocalDateTime.now(),
            nowMillis = System.currentTimeMillis(),
            withList = withList,
        )
        val systemDark = (
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
            )
        val themeMode = appSettings.appearanceMode.resolveThemeMode(systemDark)
        val palette = config.themePreset?.let {
            AppearancePalettes.find(it).palette(themeMode)
        } ?: AppearancePalettes.resolve(appSettings, themeMode)
        val layout = when (size) {
            // 4×4 用双栏：左栏回答「是什么」，右栏放列表，横向撑满卡片。
            WidgetSize.T4 -> R.layout.widget_campus_dual
            WidgetSize.T3 -> R.layout.widget_campus_rich
            else -> R.layout.widget_campus_small
        }
        val views = RemoteViews(context.packageName, layout).apply {
            // 背景位图失败（内存不足/解码异常）不该拖垮整张卡片，退化为不带背景但仍可读。
            runCatching {
                setImageViewBitmap(
                    R.id.widget_background,
                    WidgetBackgroundRenderer.render(
                        width = if (withList) 480 else 240,
                        height = if (size == WidgetSize.T4) 480 else 240,
                        palette = palette,
                        mode = BackgroundMode.THEME,
                        solidColor = config.solidColor ?: appSettings.solidColor,
                        opacity = 1f,
                        dimAmount = 0f,
                        imageFile = null,
                    ),
                )
            }.onFailure { Log.w("RemoteViewsRenderer", "background bitmap failed", it) }
            // 各档位的间距与字号固定成阶梯，不做线性缩放，避免「拉大了字还是那么小」。
            val padH = (WidgetLayoutPolicy.horizontalPaddingDp(size) * density).toInt()
            val padV = (WidgetLayoutPolicy.verticalPaddingDp(size) * density).toInt()
            setViewPadding(R.id.widget_content, padH, padV, padH, padV)
            setTextViewText(R.id.widget_title, content.title)
            setTextViewText(R.id.widget_badge, content.badge)
            setTextViewText(R.id.widget_primary, content.primary)
            setTextViewText(R.id.widget_secondary, content.secondary)
            setTextViewText(R.id.widget_tertiary, content.tertiary)
            setTextViewText(R.id.widget_detail, content.detail)
            // 组件变高时按档位跳一级字号，让留白被内容吃掉，而不是只把卡片拉长。
            setTextViewTextSize(
                R.id.widget_title,
                TypedValue.COMPLEX_UNIT_SP,
                WidgetLayoutPolicy.titleSp(size),
            )
            setTextViewTextSize(
                R.id.widget_primary,
                TypedValue.COMPLEX_UNIT_SP,
                WidgetLayoutPolicy.primarySp(size),
            )
            setTextViewTextSize(
                R.id.widget_secondary,
                TypedValue.COMPLEX_UNIT_SP,
                WidgetLayoutPolicy.secondarySp(size),
            )
            // setBackgroundColor 走的是 @RemotableViewMethod 反射，个别启动器会拒绝；失败只丢强调条。
            runCatching {
                setInt(R.id.widget_accent, "setBackgroundColor", palette.accent.toArgb())
            }.onFailure { Log.w("RemoteViewsRenderer", "accent color failed", it) }
            setTextColor(R.id.widget_title, palette.secondaryText.toArgb())
            setTextColor(R.id.widget_badge, palette.accent.toArgb())
            setTextColor(R.id.widget_primary, palette.primaryText.toArgb())
            setTextColor(R.id.widget_secondary, palette.secondaryText.toArgb())
            setTextColor(R.id.widget_tertiary, palette.accent.toArgb())
            setTextColor(R.id.widget_detail, palette.tertiaryText.toArgb())
            setOptionalVisibility(
                R.id.widget_badge,
                content.badge,
                WidgetLayoutPolicy.showBadge(size),
            )
            setOptionalVisibility(
                R.id.widget_secondary,
                content.secondary,
                WidgetLayoutPolicy.showSecondary(size),
            )
            setOptionalVisibility(
                R.id.widget_tertiary,
                content.tertiary,
                WidgetLayoutPolicy.showTertiary(size),
            )
            setOptionalVisibility(
                R.id.widget_detail,
                content.detail,
                WidgetLayoutPolicy.showDetail(size),
            )
            if (withList) {
                applyRows(content, size, palette)
            }
            setOnClickPendingIntent(R.id.widget_root, openPendingIntent(context, config.kind, appWidgetId))
        }
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun RemoteViews.setOptionalVisibility(
        viewId: Int,
        text: String,
        allowed: Boolean = true,
    ) {
        setViewVisibility(viewId, if (allowed && text.isNotBlank()) View.VISIBLE else View.GONE)
    }

    /**
     * T3/T4 的固定列表槽位：RemoteViews 没有 RecyclerView，
     * 只能按数据条数逐槽设置文字并切换可见性。
     */
    private fun RemoteViews.applyRows(
        content: WidgetContent,
        size: WidgetSize,
        palette: SemanticPalette,
    ) {
        val rowContainerIds = intArrayOf(R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3)
        val textIds =
            intArrayOf(R.id.widget_row_text_1, R.id.widget_row_text_2, R.id.widget_row_text_3)
        val valueIds =
            intArrayOf(R.id.widget_row_value_1, R.id.widget_row_value_2, R.id.widget_row_value_3)
        val rows = content.rows.take(WidgetLayoutPolicy.rowCount(size))
        setViewVisibility(R.id.widget_rows, if (rows.isEmpty()) View.GONE else View.VISIBLE)
        // 列表区空着会留下大片空白，用一句状态文案占位，避免「卡片像是坏了」。
        val emptyVisible = rows.isEmpty() && content.emptyHint.isNotBlank()
        if (emptyVisible) {
            setTextViewText(R.id.widget_empty, content.emptyHint)
            setTextViewTextSize(
                R.id.widget_empty,
                TypedValue.COMPLEX_UNIT_SP,
                WidgetLayoutPolicy.rowSp(size),
            )
            setTextColor(R.id.widget_empty, palette.tertiaryText.toArgb())
        }
        setViewVisibility(R.id.widget_empty, if (emptyVisible) View.VISIBLE else View.GONE)
        val dividerVisible = rows.isNotEmpty() || emptyVisible
        setInt(R.id.widget_divider, "setBackgroundColor", palette.divider.toArgb())
        setViewVisibility(R.id.widget_divider, if (dividerVisible) View.VISIBLE else View.GONE)
        val rowSp = WidgetLayoutPolicy.rowSp(size)
        rows.forEachIndexed { index, row ->
            setViewVisibility(rowContainerIds[index], View.VISIBLE)
            setTextViewText(textIds[index], row.text)
            setTextViewTextSize(textIds[index], TypedValue.COMPLEX_UNIT_SP, rowSp)
            setTextColor(textIds[index], palette.primaryText.toArgb())
            setTextViewText(valueIds[index], row.value)
            setTextViewTextSize(valueIds[index], TypedValue.COMPLEX_UNIT_SP, rowSp)
            setTextColor(valueIds[index], palette.secondaryText.toArgb())
            setViewVisibility(valueIds[index], if (row.value.isBlank()) View.GONE else View.VISIBLE)
        }
        for (index in rows.size until rowContainerIds.size) {
            setViewVisibility(rowContainerIds[index], View.GONE)
        }
        val showFooter = WidgetLayoutPolicy.showFooter(size) && content.footer.isNotBlank()
        setTextViewText(R.id.widget_footer, content.footer)
        setTextViewTextSize(
            R.id.widget_footer,
            TypedValue.COMPLEX_UNIT_SP,
            WidgetLayoutPolicy.footerSp(size),
        )
        setTextColor(R.id.widget_footer, palette.tertiaryText.toArgb())
        setViewVisibility(R.id.widget_footer, if (showFooter) View.VISIBLE else View.GONE)
    }

    companion object {
        /**
         * 渲染抛出异常时的兜底卡片：宁可显示「点按打开」，也不要让桌面长期停在空白占位。
         */
        fun placeholder(context: Context, kind: WidgetKind): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_campus_small).apply {
                setTextViewText(R.id.widget_title, kind.title)
                setTextViewText(R.id.widget_badge, "")
                setTextViewText(R.id.widget_primary, "点按打开")
                setTextViewText(R.id.widget_secondary, "组件数据准备中")
                setTextViewText(R.id.widget_tertiary, "")
                setTextViewText(R.id.widget_detail, "")
                setViewVisibility(R.id.widget_badge, View.GONE)
                setViewVisibility(R.id.widget_tertiary, View.GONE)
                setViewVisibility(R.id.widget_detail, View.GONE)
                setOnClickPendingIntent(R.id.widget_root, openPendingIntent(context, kind, 0))
            }

        private fun openPendingIntent(context: Context, kind: WidgetKind, requestCode: Int): PendingIntent =
            PendingIntent.getActivity(
                context,
                requestCode,
                Intent(context, MainActivity::class.java)
                    .setAction("com.sues.campusassistant.action.OPEN_PAGE")
                    .putExtra("page", kind.page)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
