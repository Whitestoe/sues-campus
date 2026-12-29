package com.sues.campusassistant.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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

/** 拖拽开始时冻结的槽位，避免重排动画反向影响下一次命中。 */
internal data class HomeDragSlot(
    val originalIndex: Int,
    val bounds: Rect,
)

/**
 * 网格几何：把持久化顺序（线性槽位）还原成与 LazyVerticalGrid 一致的像素坐标。
 *
 * 首页只缓存当前可见卡片的坐标，而拖拽需要覆盖整个可滚动列表（包括尚未渲染的行），
 * 因此按跨度/列数/卡片高度直接推导全部槽位；自动滚动时只需整体平移这些槽位。
 */
internal object HomeGridGeometry {
    fun slots(
        spans: List<HomeWidgetSpan>,
        gridWidth: Float,
        columns: Int,
        itemHeight: Float,
        gap: Float,
    ): List<HomeDragSlot> {
        if (spans.isEmpty()) return emptyList()
        val cols = columns.coerceAtLeast(1)
        val width = gridWidth.coerceAtLeast(0f)
        val safeGap = gap.coerceAtLeast(0f)
        val cellWidth = ((width - safeGap * (cols - 1)) / cols).coerceAtLeast(0f)

        // 与 LazyVerticalGrid 的行打包规则一致：宽版独占一行，紧凑版依次填列、满列换行。
        val rows = ArrayList<List<Int>>()
        var currentRow = ArrayList<Int>()
        for ((index, span) in spans.withIndex()) {
            if (span == HomeWidgetSpan.WIDE) {
                if (currentRow.isNotEmpty()) {
                    rows += currentRow
                    currentRow = ArrayList()
                }
                rows += listOf(index)
            } else {
                if (currentRow.size >= cols) {
                    rows += currentRow
                    currentRow = ArrayList()
                }
                currentRow.add(index)
            }
        }
        if (currentRow.isNotEmpty()) rows += currentRow

        val result = arrayOfNulls<HomeDragSlot>(spans.size)
        var top = 0f
        for (row in rows) {
            for ((column, index) in row.withIndex()) {
                val wide = spans[index] == HomeWidgetSpan.WIDE
                val left = if (wide) 0f else column * (cellWidth + safeGap)
                val cellWidthForSpan = if (wide) width else cellWidth
                result[index] = HomeDragSlot(
                    originalIndex = index,
                    bounds = Rect(left, top, left + cellWidthForSpan, top + itemHeight),
                )
            }
            top += itemHeight + safeGap
        }
        return result.map { requireNotNull(it) }
    }

    /** 自动滚动 [dy] 像素后，所有槽位在根坐标中的位置同步平移。 */
    fun translate(slots: List<HomeDragSlot>, dx: Float, dy: Float): List<HomeDragSlot> =
        slots.map { it.copy(bounds = it.bounds.translate(dx, dy)) }
}

/**
 * 将手指位置解析为原始组件顺序中的落点下标。
 *
 * 拖动期间只用长按瞬间冻结再随自动滚动平移的槽位；不读当前可见卡片坐标，
 * 也不受预览重排动画影响。落点按“行/列单元边界”判断，而不是最近槽中心：
 * 手指只需越过两槽中点所在的边界，所有位置（包括末尾的单独半行和列表首尾）都可达。
 */
internal object HomeDragTargetResolver {
    fun resolve(
        point: Offset,
        gridBounds: Rect,
        slots: List<HomeDragSlot>,
        itemCount: Int,
    ): Int? {
        if (itemCount <= 0) return null
        if (gridBounds.width <= 0f || gridBounds.height <= 0f) return null
        val ordered = slots
            .filter {
                it.originalIndex in 0 until itemCount && it.bounds.width > 0f && it.bounds.height > 0f
            }
            .sortedBy(HomeDragSlot::originalIndex)
        if (ordered.isEmpty()) return null

        // 手指可能被拖出网格（例如落到屏幕底部的操作条上）：夹紧到网格范围继续解析，
        // 保证松手前始终有确定目标，不会因为离开网格而取消落点或跳回原位。
        val x = point.x.coerceIn(gridBounds.left, gridBounds.right)
        val y = point.y.coerceIn(gridBounds.top, gridBounds.bottom)

        val rows = buildRows(ordered)
        var targetRow = rows.first()
        for (index in 0 until rows.size - 1) {
            val currentBottom = rows[index].maxOf { it.bounds.bottom }
            val nextTop = rows[index + 1].minOf { it.bounds.top }
            if (y > (currentBottom + nextTop) / 2f) {
                targetRow = rows[index + 1]
            } else {
                break
            }
        }

        val columns = targetRow.sortedWith(
            compareBy<HomeDragSlot>({ it.bounds.left }, { it.bounds.right }, { it.originalIndex })
        )
        var target = columns.first()
        for (index in 0 until columns.size - 1) {
            val boundary = (columns[index].bounds.right + columns[index + 1].bounds.left) / 2f
            if (x > boundary) {
                target = columns[index + 1]
            } else {
                break
            }
        }
        return target.originalIndex.coerceIn(0, itemCount - 1)
    }

    private fun buildRows(ordered: List<HomeDragSlot>): List<List<HomeDragSlot>> {
        val rows = ArrayList<MutableList<HomeDragSlot>>()
        for (slot in ordered) {
            val current = rows.lastOrNull()
            if (current != null && verticallyOverlaps(current, slot)) {
                current.add(slot)
            } else {
                rows.add(mutableListOf(slot))
            }
        }
        return rows
    }

    private fun verticallyOverlaps(row: List<HomeDragSlot>, slot: HomeDragSlot): Boolean {
        val top = row.minOf { it.bounds.top }
        val bottom = row.maxOf { it.bounds.bottom }
        return slot.bounds.top < bottom - 1f && slot.bounds.bottom > top + 1f
    }
}

/** 拖到网格上下边缘时本帧的自动滚动位移（像素）：顶部为负、底部为正、中间为 0。 */
internal object HomeDragAutoScroll {
    fun delta(
        pointerY: Float,
        viewportTop: Float,
        viewportBottom: Float,
        edgeSize: Float,
        maxStep: Float,
    ): Float {
        val height = viewportBottom - viewportTop
        if (height <= 0f || edgeSize <= 0f || maxStep <= 0f) return 0f
        // 视口很矮（大字体/横屏）时收紧边缘区，避免上下触发区重叠导致方向反转。
        val edge = edgeSize.coerceAtMost(height / 2f)
        val topTrigger = viewportTop + edge
        val bottomTrigger = viewportBottom - edge
        return when {
            pointerY < topTrigger -> -maxStep * ((topTrigger - pointerY) / edge).coerceIn(0.15f, 1f)
            pointerY > bottomTrigger -> maxStep * ((pointerY - bottomTrigger) / edge).coerceIn(0.15f, 1f)
            else -> 0f
        }
    }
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
