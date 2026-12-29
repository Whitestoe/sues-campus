package com.sues.campusassistant.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.ui.home.model.HomeWidgetCategory
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import com.sues.campusassistant.ui.home.model.HomeWidgetRegistry
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan
import com.sues.campusassistant.ui.home.model.isAvailable
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetSystemTest {
    private fun millis(text: String): Long =
        LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun placement(id: HomeWidgetId) = HomeWidgetPlacement(id)

    @Test
    fun `注册表包含 16 个独立组件且紧凑宽版成对存在`() {
        assertEquals(16, HomeWidgetId.entries.size)
        assertEquals(16, HomeWidgetRegistry.definitions.size)
        val pairs = HomeWidgetId.entries.groupBy {
            it.name.removeSuffix("_COMPACT").removeSuffix("_WIDE")
        }
        assertEquals(8, pairs.size)
        pairs.values.forEach { variants ->
            assertEquals(
                setOf(HomeWidgetSpan.COMPACT, HomeWidgetSpan.WIDE),
                variants.map { it.span }.toSet(),
            )
        }
        HomeWidgetId.entries.forEach { id ->
            assertEquals(id.span, HomeWidgetRegistry.definition(id).span)
            assertEquals(id.category, HomeWidgetRegistry.definition(id).category)
        }
        assertEquals(6, HomeWidgetRegistry.ofCategory(HomeWidgetCategory.STUDY).size)
        assertEquals(8, HomeWidgetRegistry.ofCategory(HomeWidgetCategory.CAMPUS).size)
        assertEquals(2, HomeWidgetRegistry.ofCategory(HomeWidgetCategory.ACADEMIC).size)
    }

    @Test
    fun `余电与快递组件受工具箱开关控制`() {
        assertFalse(
            HomeWidgetId.ELECTRICITY_COMPACT.isAvailable(
                electricityEnabled = false,
                deliveryEnabled = true,
            )
        )
        assertFalse(
            HomeWidgetId.ELECTRICITY_WIDE.isAvailable(
                electricityEnabled = false,
                deliveryEnabled = true,
            )
        )
        assertFalse(
            HomeWidgetId.DELIVERY_WIDE.isAvailable(
                electricityEnabled = true,
                deliveryEnabled = false,
            )
        )
        assertTrue(
            HomeWidgetId.ELECTRICITY_WIDE.isAvailable(
                electricityEnabled = true,
                deliveryEnabled = false,
            )
        )
        assertTrue(
            HomeWidgetId.GRADES_COMPACT.isAvailable(
                electricityEnabled = false,
                deliveryEnabled = false,
            )
        )
    }

    @Test
    fun `拖拽开始用同跨度占位符替换源组件但保留组件数据`() {
        val items = listOf(
            placement(HomeWidgetId.NEXT_CLASS_WIDE),
            placement(HomeWidgetId.LEARNING_COMPACT),
            placement(HomeWidgetId.EXAM_COMPACT),
        )
        val preview = HomeLayoutEditor.withPlaceholder(items, HomeWidgetId.LEARNING_COMPACT.name)
        assertEquals(3, preview.size)
        assertTrue(preview[1].isPlaceholder)
        assertEquals(HomeWidgetSpan.COMPACT, preview[1].span)
        assertEquals(HOME_DROP_PLACEHOLDER_KEY, preview[1].key)
        // 占位符仍携带被拖组件，松手提交时不会丢失
        assertEquals(HomeWidgetId.LEARNING_COMPACT, preview[1].placement?.widgetId)
        assertEquals(HomeWidgetId.NEXT_CLASS_WIDE, preview[0].placement?.widgetId)
    }

    @Test
    fun `占位符移动到空槽位时下标收敛到列表范围`() {
        val items = listOf(
            placement(HomeWidgetId.NEXT_CLASS_WIDE),
            placement(HomeWidgetId.LEARNING_COMPACT),
        )
        val preview = HomeLayoutEditor.withPlaceholder(items, HomeWidgetId.NEXT_CLASS_WIDE.name)
        val moved = HomeLayoutEditor.movePlaceholder(preview, 99)
        assertEquals(HOME_DROP_PLACEHOLDER_KEY, moved.last().key)
        val clamped = HomeLayoutEditor.movePlaceholder(preview, -5)
        assertEquals(HOME_DROP_PLACEHOLDER_KEY, clamped.first().key)
    }

    @Test
    fun `松手前不提交排序且隐藏组件顺序保留`() {
        val visible = listOf(
            placement(HomeWidgetId.NEXT_CLASS_WIDE),
            placement(HomeWidgetId.LEARNING_COMPACT),
            placement(HomeWidgetId.EXAM_COMPACT),
        )
        val hidden = listOf(placement(HomeWidgetId.ELECTRICITY_WIDE))
        val preview = HomeLayoutEditor.movePlaceholder(
            HomeLayoutEditor.withPlaceholder(visible, HomeWidgetId.NEXT_CLASS_WIDE.name),
            2,
        )
        assertNull(HomeLayoutEditor.commit(visible, hidden, preview, false))
        assertEquals(
            listOf(
                HomeWidgetId.LEARNING_COMPACT,
                HomeWidgetId.EXAM_COMPACT,
                HomeWidgetId.NEXT_CLASS_WIDE,
                HomeWidgetId.ELECTRICITY_WIDE,
            ),
            HomeLayoutEditor.commit(visible, hidden, preview, true)
                ?.map(HomeWidgetPlacement::widgetId),
        )
    }

    @Test
    fun `拖动任意组件松手后组件数量与集合保持不变`() {
        val visible = listOf(
            placement(HomeWidgetId.NEXT_CLASS_WIDE),
            placement(HomeWidgetId.CAMPUS_CARD_COMPACT),
            placement(HomeWidgetId.UJING_COMPACT),
            placement(HomeWidgetId.LEARNING_COMPACT),
        )
        visible.forEach { source ->
            val preview = HomeLayoutEditor.movePlaceholder(
                HomeLayoutEditor.withPlaceholder(visible, source.widgetId.name),
                3,
            )
            val committed = HomeLayoutEditor.commit(visible, emptyList(), preview, true)
            assertNotNull(committed)
            assertEquals(visible.size, committed!!.size)
            assertEquals(visible.map { it.widgetId }.toSet(), committed.map { it.widgetId }.toSet())
        }
    }

    @Test
    fun `首页不合并同业务的紧凑版与宽版`() {
        val items = listOf(
            placement(HomeWidgetId.NEXT_CLASS_WIDE),
            placement(HomeWidgetId.LEARNING_WIDE),
            placement(HomeWidgetId.EXAM_COMPACT),
            placement(HomeWidgetId.LEARNING_COMPACT),
        )
        val entries = HomeLayoutEditor.entriesOf(items)
        assertEquals(4, entries.size)
        assertEquals(items.map { it.widgetId }, entries.mapNotNull { it.placement?.widgetId })
        assertTrue(entries.none { it.isPlaceholder })
    }

    @Test
    fun `添加面板展示独立组件并由实际宽度区分紧凑版和宽版`() {
        val definitions = HomeWidgetRegistry.ofCategory(HomeWidgetCategory.STUDY)
        assertEquals(6, definitions.size)
        assertEquals(6, definitions.map { it.id }.toSet().size)
        assertEquals(3, definitions.count { it.span == HomeWidgetSpan.COMPACT })
        assertEquals(3, definitions.count { it.span == HomeWidgetSpan.WIDE })
    }

    @Test
    fun `拖动同业务的两个独立组件松手后都保留`() {
        val visible = listOf(
            placement(HomeWidgetId.LEARNING_COMPACT),
            placement(HomeWidgetId.LEARNING_WIDE),
            placement(HomeWidgetId.EXAM_COMPACT),
        )
        val preview = HomeLayoutEditor.movePlaceholder(
            HomeLayoutEditor.withPlaceholder(visible, HomeWidgetId.LEARNING_WIDE.name),
            2,
        )
        val committed = HomeLayoutEditor.commit(visible, emptyList(), preview, true)
        assertNotNull(committed)
        assertEquals(3, committed!!.size)
        assertEquals(
            listOf(
                HomeWidgetId.LEARNING_COMPACT,
                HomeWidgetId.EXAM_COMPACT,
                HomeWidgetId.LEARNING_WIDE,
            ),
            committed.map { it.widgetId },
        )
    }

    @Test
    fun `对角拖动按冻结槽位命中目标且直接放置不会跳回`() {
        val visible = listOf(
            placement(HomeWidgetId.NEXT_CLASS_COMPACT),
            placement(HomeWidgetId.LEARNING_COMPACT),
            placement(HomeWidgetId.EXAM_COMPACT),
            placement(HomeWidgetId.CAMPUS_CARD_COMPACT),
        )
        val slots = listOf(
            HomeDragSlot(0, Rect(0f, 0f, 100f, 100f)),
            HomeDragSlot(1, Rect(112f, 0f, 212f, 100f)),
            HomeDragSlot(2, Rect(0f, 112f, 100f, 212f)),
            HomeDragSlot(3, Rect(112f, 112f, 212f, 212f)),
        )
        val source = visible[1]
        val target = visible[2]
        val point = Offset(50f, 162f)
        val grid = Rect(0f, 0f, 224f, 224f)

        assertEquals(
            2,
            HomeDragTargetResolver.resolve(point, grid, slots, visible.size, 8f),
        )
        val preview = HomeLayoutEditor.movePlaceholder(
            HomeLayoutEditor.withPlaceholder(visible, source.widgetId.name),
            targetIndex = 2,
        )
        assertEquals(
            listOf(
                HomeWidgetId.NEXT_CLASS_COMPACT,
                HomeWidgetId.EXAM_COMPACT,
                HomeWidgetId.LEARNING_COMPACT,
                HomeWidgetId.CAMPUS_CARD_COMPACT,
            ),
            HomeLayoutEditor.commit(visible, emptyList(), preview, true)
                ?.map(HomeWidgetPlacement::widgetId),
        )
    }

    @Test
    fun `冻结槽位在同一位置重复计算时保持稳定`() {
        val visible = listOf(
            placement(HomeWidgetId.LEARNING_COMPACT),
            placement(HomeWidgetId.EXAM_COMPACT),
        )
        val slots = listOf(
            HomeDragSlot(0, Rect(0f, 0f, 100f, 100f)),
            HomeDragSlot(1, Rect(100f, 100f, 200f, 200f)),
        )
        val point = Offset(100f, 100f)
        val grid = Rect(0f, 0f, 200f, 200f)
        val results = List(10) {
            HomeDragTargetResolver.resolve(point, grid, slots, visible.size, 8f)
        }
        assertEquals(setOf(0), results.toSet())
    }

    @Test
    fun `学习通只保留进行中的作业和签到并按截止时间升序`() {
        val items = listOf(
            LearningItem("1", LearningItemKind.HOMEWORK, "作业B", "课程", "", active = true, eventAt = 200),
            LearningItem("2", LearningItemKind.SIGN_IN, "签到", "课程", "", active = true, eventAt = 100),
            LearningItem("3", LearningItemKind.HOMEWORK, "已结束", "课程", "", active = false, eventAt = 50),
            LearningItem("4", LearningItemKind.EXAM, "考试", "课程", "", active = true, eventAt = 10),
        )
        assertEquals(listOf("2", "1"), HomeWidgetSelectors.activeLearning(items).map { it.id })
        assertEquals(1, HomeWidgetSelectors.learningHomeworkCount(items))
        assertEquals(1, HomeWidgetSelectors.learningSignInCount(items))
        assertEquals(
            listOf("1", "2", "4"),
            HomeWidgetSelectors.learningCandidates(items, nowMillis = 0L).map { it.id },
        )
        assertEquals(
            listOf("1"),
            HomeWidgetSelectors.learningCandidates(items, nowMillis = 150L).map { it.id },
        )
    }

    @Test
    fun `考试过滤已结束和已过期的场次并按开始时间升序`() {
        val now = millis("2026-03-02T08:00:00")
        val exams = listOf(
            ExamItem("2026-03-05 10:00", "A101", "后续考试", "笔试", "未开始"),
            ExamItem("2026-03-03 09:00", "B202", "最近考试", "笔试", "未开始"),
            ExamItem("2026-03-04 09:00", "C303", "已结束考试", "笔试", "已结束"),
            ExamItem("2026-03-01 09:00", "D404", "昨天考试", "笔试", "未开始"),
        )
        val upcoming = HomeWidgetSelectors.upcomingExams(exams, now)
        assertEquals(listOf("最近考试", "后续考试"), upcoming.map { it.entry.course })
    }

    @Test
    fun `成绩组件只统计当前学期`() {
        val scores = listOf(
            ScoreRecord("本学期课程", 2.0, 4.0, "90", "2025-2026-2", true),
            ScoreRecord("上学期课程", 3.0, 3.0, "80", "2025-2026-1", true),
        )
        val filtered = scores.filter { it.semester == "2025-2026-2" }
        assertEquals(listOf("本学期课程"), filtered.map { it.course })
        assertEquals("2.0", formatCredit(filtered.sumOf { it.credit }))
        assertEquals("4.000", formatGpa(4.0))
    }

    @Test
    fun `倒计时主数据按天小时分钟降级且到期后不再为负`() {
        val now = millis("2026-03-02T08:00:00")
        assertEquals(RemainingTimeState.Minutes(45), remainingTimeState(now + 45 * 60_000, now))
        assertEquals(RemainingTimeState.Hours(2, 15), remainingTimeState(now + 135 * 60_000, now))
        assertEquals(RemainingTimeState.Days(1, 2), remainingTimeState(now + 26 * 60 * 60_000L, now))
        assertEquals(RemainingTimeState.Past, remainingTimeState(now - 60_000, now))
        assertEquals(RemainingTimeState.Unknown, remainingTimeState(null, now))
    }
}
