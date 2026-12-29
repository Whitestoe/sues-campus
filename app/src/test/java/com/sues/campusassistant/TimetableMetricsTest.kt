package com.sues.campusassistant

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableMetricsTest {
    private val scales = listOf(1f, 1.3f, 2f, 3f)

    @Test
    fun `行高在常见系统字号下都覆盖最坏情况的课程文字`() {
        scales.forEach { scale ->
            val row = TimetableMetrics.rowHeight(scale)
            val required = TimetableMetrics.minRowContentHeight(scale)
            assertTrue("fontScale=$scale row=$row required=$required", row >= required)
        }
    }

    @Test
    fun `单节卡片可用文字高度至少是最坏情况行数之和`() {
        scales.forEach { scale ->
            // 复算最坏情况：2 行课名 + 2 行起止时间 + 1 行地点 + 1 行“等 N 条”。
            val worstCaseLines = TimetableMetrics.TitleLineHeightSp * TimetableMetrics.TitleMaxLines +
                TimetableMetrics.DetailLineHeightSp * (
                    TimetableMetrics.TimeMaxLines +
                        TimetableMetrics.RoomMaxLines +
                        TimetableMetrics.CountMaxLines
                    )
            val expectedTextHeight = (worstCaseLines * scale).dp
            // 单节块高 = rowHeight - 上下留白（1.5dp × 2），再减去卡片内边距（2dp × 2）。
            val availableInsideBlock = TimetableMetrics.rowHeight(scale) -
                TimetableMetrics.BlockOuterInset * 2 -
                TimetableMetrics.BlockPadding * 2
            assertTrue(
                "fontScale=$scale text=$expectedTextHeight available=$availableInsideBlock",
                availableInsideBlock >= expectedTextHeight,
            )
        }
    }

    @Test
    fun `行高随字号单调增大`() {
        val rows = scales.map { scale -> TimetableMetrics.rowHeight(scale) }
        rows.zipWithNext().forEach { (smaller, larger) ->
            assertTrue("row should grow: $smaller -> $larger", larger > smaller)
        }
        assertEquals(105.dp, TimetableMetrics.rowHeight(1f))
        assertEquals(197.dp, TimetableMetrics.rowHeight(2f))
    }

    @Test
    fun `表头高度随字号增长且放得下一行表头文字`() {
        scales.forEach { scale ->
            val header = TimetableMetrics.headerHeight(scale)
            val needed = (TimetableMetrics.HeaderLineHeightSp * scale).dp +
                TimetableMetrics.HeaderVerticalPadding
            assertTrue("fontScale=$scale header=$header needed=$needed", header >= needed)
        }
        assertEquals(34.dp, TimetableMetrics.headerHeight(1f))
        assertEquals(36.8f, TimetableMetrics.headerHeight(1.3f).value, 0.01f)
        assertEquals(48.dp, TimetableMetrics.headerHeight(2f))
        assertEquals(64.dp, TimetableMetrics.headerHeight(3f))
    }

    @Test
    fun `卡片文字提升到可读字号`() {
        assertTrue(TimetableMetrics.TitleFontSp >= 12f)
        assertTrue(TimetableMetrics.DetailFontSp >= 12f)
        assertTrue(TimetableMetrics.HeaderFontSp >= 12f)
    }

    @Test
    fun `列宽随字号放大但封顶到两倍`() {
        assertEquals(1f, TimetableMetrics.widthScale(0.85f), 0f)
        assertEquals(1f, TimetableMetrics.widthScale(1f), 0f)
        assertEquals(1.3f, TimetableMetrics.widthScale(1.3f), 1e-4f)
        assertEquals(2f, TimetableMetrics.widthScale(2f), 0f)
        assertEquals(2f, TimetableMetrics.widthScale(3f), 0f)
    }

    @Test
    fun `小于 1 的字号不会把行高压到默认值以下`() {
        assertEquals(TimetableMetrics.rowHeight(1f), TimetableMetrics.rowHeight(0.85f))
        assertEquals(TimetableMetrics.headerHeight(1f), TimetableMetrics.headerHeight(0.85f))
    }
}
