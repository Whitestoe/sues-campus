package com.sues.campusassistant.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 首页布局拖拽的纯 JVM 测试：网格槽位推导、自动滚动平移、插入边界解析与提交顺序。 */
class HomeDragLayoutTest {
    private val columns = 2
    private val width = 212f
    private val itemHeight = 100f
    private val gap = 12f

    private fun slotsOf(vararg spans: HomeWidgetSpan): List<HomeDragSlot> =
        HomeGridGeometry.slots(
            spans = spans.toList(),
            gridWidth = width,
            columns = columns,
            itemHeight = itemHeight,
            gap = gap,
        )

    @Test
    fun `槽位按宽版独占行与紧凑版满列换行推导包含未渲染行`() {
        val slots = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.WIDE,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
        )
        assertEquals(6, slots.size)
        assertEquals(Rect(0f, 0f, 100f, 100f), slots[0].bounds)
        assertEquals(Rect(112f, 0f, 212f, 100f), slots[1].bounds)
        assertEquals(Rect(0f, 112f, 212f, 212f), slots[2].bounds)
        assertEquals(Rect(0f, 224f, 100f, 324f), slots[3].bounds)
        assertEquals(Rect(112f, 224f, 212f, 324f), slots[4].bounds)
        // 最后一个未满行的紧凑卡仍然只占第一列，而不是被拉伸或丢弃。
        assertEquals(Rect(0f, 336f, 100f, 436f), slots[5].bounds)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), slots.map { it.originalIndex })
    }

    @Test
    fun `窄屏单列时宽版与紧凑版都垂直堆叠`() {
        val slots = HomeGridGeometry.slots(
            spans = listOf(
                HomeWidgetSpan.COMPACT,
                HomeWidgetSpan.WIDE,
                HomeWidgetSpan.COMPACT,
            ),
            gridWidth = 160f,
            columns = 1,
            itemHeight = 80f,
            gap = 10f,
        )
        assertEquals(Rect(0f, 0f, 160f, 80f), slots[0].bounds)
        assertEquals(Rect(0f, 90f, 160f, 170f), slots[1].bounds)
        assertEquals(Rect(0f, 180f, 160f, 260f), slots[2].bounds)
    }

    @Test
    fun `滚动后以可见条目为锚点平移全部槽位并能命中最底部条目`() {
        val relative = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.WIDE,
            HomeWidgetSpan.COMPACT,
        )
        // 列表已向下滚动，宽版（相对 top=112）当前位于网格顶部下方 20px。
        val grid = Rect(0f, 300f, width, 800f)
        val referenceOffset = 20f
        val contentTop = grid.top + referenceOffset - relative[2].bounds.top
        val translated = HomeGridGeometry.translate(relative, grid.left, contentTop)
        assertEquals(208f, translated[0].bounds.top, 0.001f)
        assertEquals(320f, translated[2].bounds.top, 0.001f)
        assertEquals(432f, translated[3].bounds.top, 0.001f)

        // 手指落到网格底部之外（如屏幕底部操作条上）时仍夹紧解析到最后一个条目。
        assertEquals(
            3,
            HomeDragTargetResolver.resolve(
                point = Offset(50f, 900f),
                gridBounds = grid,
                slots = translated,
                itemCount = 4,
            ),
        )
        // 宽版行底部 420 与下一行顶部 432 的中点是 426。
        assertEquals(
            2,
            HomeDragTargetResolver.resolve(Offset(50f, 426f), grid, translated, 4),
        )
        assertEquals(
            3,
            HomeDragTargetResolver.resolve(Offset(50f, 426.01f), grid, translated, 4),
        )
    }

    @Test
    fun `自动滚动后槽位整体平移且落点跟随滚动更新`() {
        val relative = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
        )
        val grid = Rect(0f, 100f, 212f, 400f)
        val before = HomeGridGeometry.translate(relative, grid.left, grid.top - 60f)
        // 自动滚动向下 80px：内容上移，槽位 bounds 同步上移 80。
        val after = HomeGridGeometry.translate(before, 0f, -80f)
        assertEquals(before[0].bounds.top - 80f, after[0].bounds.top, 0.001f)
        assertEquals(before[5].bounds.top - 80f, after[5].bounds.top, 0.001f)

        // 滚动前 y=210 在第二行（原始下标 2），滚动后同一屏幕位置是第三行
        // （原始下标 4），说明落点随滚动内容更新。
        val visibleBefore = HomeDragTargetResolver.resolve(
            point = Offset(50f, 210f),
            gridBounds = grid,
            slots = before,
            itemCount = 6,
        )
        val visibleAfter = HomeDragTargetResolver.resolve(
            point = Offset(50f, 210f),
            gridBounds = grid,
            slots = after,
            itemCount = 6,
        )
        assertEquals(2, visibleBefore)
        assertEquals(4, visibleAfter)
    }

    @Test
    fun `跨行边界和列边界按中点插入且边界点归属稳定`() {
        val slots = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.WIDE,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
        )
        val grid = Rect(0f, 0f, 212f, 436f)
        // 第 0 行两列边界 = (100+112)/2 = 106。
        assertEquals(0, HomeDragTargetResolver.resolve(Offset(106f, 50f), grid, slots, 5))
        assertEquals(1, HomeDragTargetResolver.resolve(Offset(106.01f, 50f), grid, slots, 5))
        // 宽版行内无论手指在左/中/右都应命中该宽版条目本身。
        assertEquals(2, HomeDragTargetResolver.resolve(Offset(1f, 160f), grid, slots, 5))
        assertEquals(2, HomeDragTargetResolver.resolve(Offset(210f, 160f), grid, slots, 5))
        // 第 0 行底部 100 与宽版行顶部 112 的中点 = 106。
        assertEquals(0, HomeDragTargetResolver.resolve(Offset(50f, 106f), grid, slots, 5))
        assertEquals(2, HomeDragTargetResolver.resolve(Offset(50f, 106.01f), grid, slots, 5))
        // 宽版行底部 212 与下一行顶部 224 的中点 = 218。
        assertEquals(2, HomeDragTargetResolver.resolve(Offset(50f, 218f), grid, slots, 5))
        assertEquals(3, HomeDragTargetResolver.resolve(Offset(50f, 218.01f), grid, slots, 5))
        // 最后一行只有左侧一张紧凑卡，拖到该行右侧空白也必须命中它而不是回退。
        assertEquals(4, HomeDragTargetResolver.resolve(Offset(205f, 260f), grid, slots, 5))
    }

    @Test
    fun `首尾与网格外落点可达且不会被取消`() {
        val slots = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.WIDE,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
        )
        val grid = Rect(10f, 20f, 222f, 456f)
        val translated = HomeGridGeometry.translate(slots, grid.left, grid.top)
        assertEquals(0, HomeDragTargetResolver.resolve(Offset(10f, 20f), grid, translated, 6))
        assertEquals(0, HomeDragTargetResolver.resolve(Offset(-200f, -200f), grid, translated, 6))
        assertEquals(5, HomeDragTargetResolver.resolve(Offset(500f, 900f), grid, translated, 6))
        // 拖到网格右边之外夹紧到最右列。
        assertEquals(4, HomeDragTargetResolver.resolve(Offset(500f, 280f), grid, translated, 6))
        // 拖到网格左边之外夹紧到最左列。
        assertEquals(3, HomeDragTargetResolver.resolve(Offset(-50f, 280f), grid, translated, 6))
        // 平移后两列边界 = (110+122)/2 = 116；缝隙（110..122）内稳定归属。
        assertEquals(0, HomeDragTargetResolver.resolve(Offset(116f, 50f), grid, translated, 6))
        assertEquals(1, HomeDragTargetResolver.resolve(Offset(117f, 50f), grid, translated, 6))
    }

    @Test
    fun `无条目或无效网格时解析返回空`() {
        val slots = slotsOf(HomeWidgetSpan.COMPACT)
        val grid = Rect(0f, 0f, 212f, 100f)
        assertNull(HomeDragTargetResolver.resolve(Offset(10f, 10f), grid, emptyList(), 1))
        assertNull(HomeDragTargetResolver.resolve(Offset(10f, 10f), grid, slots, 0))
        assertNull(HomeDragTargetResolver.resolve(Offset(10f, 10f), Rect.Zero, slots, 1))
        assertNull(HomeDragTargetResolver.resolve(Offset(10f, 10f), grid, listOf(HomeDragSlot(5, Rect(0f, 0f, 10f, 10f))), 1))
    }

    @Test
    fun `同一落点重复解析结果稳定`() {
        val slots = slotsOf(
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.COMPACT,
            HomeWidgetSpan.WIDE,
            HomeWidgetSpan.COMPACT,
        )
        val grid = Rect(0f, 0f, 212f, 324f)
        val results = List(20) {
            HomeDragTargetResolver.resolve(Offset(106f, 106f), grid, slots, 4)
        }.toSet()
        assertEquals(setOf(0), results)
    }

    @Test
    fun `从第一张拖到每个位置都能提交到对应顺序`() {
        val visible = listOf(
            HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.LEARNING_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
            HomeWidgetPlacement(HomeWidgetId.EXAM_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.CAMPUS_CARD_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.UJING_COMPACT),
        )
        val slots = HomeGridGeometry.slots(
            spans = visible.map { it.span },
            gridWidth = width,
            columns = columns,
            itemHeight = itemHeight,
            gap = gap,
        )
        val grid = Rect(0f, 0f, width, 436f)
        val source = visible.first()
        val sourcePreview = HomeLayoutEditor.withPlaceholder(visible, source.key)

        for (targetIndex in visible.indices) {
            val targetCenter = slots[targetIndex].bounds.center
            val resolved = HomeDragTargetResolver.resolve(
                point = targetCenter,
                gridBounds = grid,
                slots = slots,
                itemCount = visible.size,
            )
            assertEquals(targetIndex, resolved)
            val preview = HomeLayoutEditor.movePlaceholder(sourcePreview, resolved!!)
            val committed = HomeLayoutEditor.commit(visible, emptyList(), preview, true)
            val expected = visible.toMutableList().apply {
                remove(source)
                add(targetIndex, source)
            }
            assertEquals(expected, committed)
        }
    }

    @Test
    fun `自动滚动在上下边缘给出正确方向且不因视口变矮而反向`() {
        // 常规视口：边缘 72px，最大步长 24px / 帧。
        assertTrue(HomeDragAutoScroll.delta(pointerY = 50f, viewportTop = 100f, viewportBottom = 900f, edgeSize = 72f, maxStep = 24f) < 0f)
        assertTrue(HomeDragAutoScroll.delta(pointerY = 500f, viewportTop = 100f, viewportBottom = 900f, edgeSize = 72f, maxStep = 24f) == 0f)
        assertTrue(HomeDragAutoScroll.delta(pointerY = 950f, viewportTop = 100f, viewportBottom = 900f, edgeSize = 72f, maxStep = 24f) > 0f)
        // 越靠近边缘滚动越快，且不超过最大步长。
        val nearEdge = HomeDragAutoScroll.delta(835f, 100f, 900f, 72f, 24f)
        val farEdge = HomeDragAutoScroll.delta(890f, 100f, 900f, 72f, 24f)
        assertTrue(farEdge > nearEdge && farEdge <= 24f)
        // 极矮视口（大字体/横屏）下边缘区被减半，顶部仍向上、底部仍向下。
        val tinyTop = HomeDragAutoScroll.delta(10f, 0f, 100f, 72f, 24f)
        val tinyMiddle = HomeDragAutoScroll.delta(50f, 0f, 100f, 72f, 24f)
        val tinyBottom = HomeDragAutoScroll.delta(90f, 0f, 100f, 72f, 24f)
        assertTrue(tinyTop < 0f)
        assertEquals(0f, tinyMiddle)
        assertTrue(tinyBottom > 0f)
        // 无效参数不滚动。
        assertEquals(0f, HomeDragAutoScroll.delta(10f, 0f, 0f, 72f, 24f))
        assertEquals(0f, HomeDragAutoScroll.delta(10f, 0f, 100f, 0f, 24f))
        assertEquals(0f, HomeDragAutoScroll.delta(10f, 0f, 100f, 72f, 0f))
    }
}
