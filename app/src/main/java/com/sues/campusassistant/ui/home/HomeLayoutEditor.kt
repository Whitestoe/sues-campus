package com.sues.campusassistant.ui.home

import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan

internal const val HOME_DROP_PLACEHOLDER_KEY = "__home_drop_placeholder__"

/**
 * 网格中的视觉槽位：单个组件或拖动占位符。
 *
 * 首页每个组件都独立占位，不做任何合并；紧凑版与宽版由用户分别添加、分别排列。
 * 占位符仅改变外观，仍保留被拖组件的 [placement]，松手提交时组件不会丢失。
 */
internal data class HomeGridEntry(
    val key: String,
    val span: HomeWidgetSpan,
    val placement: HomeWidgetPlacement? = null,
) {
    val isPlaceholder: Boolean get() = key == HOME_DROP_PLACEHOLDER_KEY

    /** 该条目涉及的组件 ID（单个 1 个；占位符 0 个）。 */
    val widgetIds: List<com.sues.campusassistant.ui.home.model.HomeWidgetId>
        get() = placement?.let { listOf(it.widgetId) }.orEmpty()
}

/**
 * 拖拽期间的纯数据变换：占位符移动只改预览顺序，松手时才提交持久化顺序。
 */
internal object HomeLayoutEditor {

    /** 持久化顺序与网格条目一一对应，首页不合并任何组件。 */
    fun entriesOf(items: List<HomeWidgetPlacement>): List<HomeGridEntry> =
        items.map { HomeGridEntry(key = it.key, span = it.span, placement = it) }

    /** 源条目替换为同跨度占位符，其余保持顺序。占位符保留原 placement，避免松手后组件丢失。 */
    fun withPlaceholder(
        items: List<HomeWidgetPlacement>,
        sourceKey: String,
    ): List<HomeGridEntry> {
        val entries = entriesOf(items).toMutableList()
        val index = entries.indexOfFirst { it.key == sourceKey }
        if (index < 0) return entries
        entries[index] = entries[index].copy(key = HOME_DROP_PLACEHOLDER_KEY)
        return entries
    }

    fun movePlaceholder(preview: List<HomeGridEntry>, targetIndex: Int): List<HomeGridEntry> {
        val placeholder = preview.firstOrNull { it.isPlaceholder }
            ?: return preview
        val modules = preview.filterNot { it.isPlaceholder }
        return modules.toMutableList().apply {
            add(targetIndex.coerceIn(0, size), placeholder)
        }
    }

    /**
     * 松手提交：把预览条目展开回持久化顺序；
     * 被隐藏（功能未开启）的组件按原顺序附在末尾，且不重复出现。
     * 兜底：可见组件若因任何异常未出现在预览中，也会追加在末尾，保证拖动不会丢组件。
     */
    fun commit(
        visible: List<HomeWidgetPlacement>,
        hidden: List<HomeWidgetPlacement>,
        preview: List<HomeGridEntry>,
        dropActive: Boolean,
    ): List<HomeWidgetPlacement>? {
        if (!dropActive) return null
        if (preview.none { it.isPlaceholder }) return null
        val reordered = ArrayList<HomeWidgetPlacement>(visible.size + hidden.size)
        for (entry in preview) {
            entry.placement?.let { reordered += it }
        }
        val present = reordered.map { it.widgetId }.toSet()
        reordered += visible.filterNot { it.widgetId in present }
        reordered += hidden.filterNot { it.widgetId in present }
        return reordered
    }
}
