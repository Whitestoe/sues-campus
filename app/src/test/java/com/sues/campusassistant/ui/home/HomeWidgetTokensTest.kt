package com.sues.campusassistant.ui.home

import androidx.compose.ui.unit.dp
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetTokensTest {
    @Test
    fun `窄屏组件提高统一高度`() {
        assertEquals(224.dp, HomeWidgetTokens.heightForContentWidth(140.dp, 1f))
        assertEquals(212.dp, HomeWidgetTokens.heightForContentWidth(170.dp, 1f))
        assertEquals(196.dp, HomeWidgetTokens.heightForContentWidth(210.dp, 1f))
    }

    @Test
    fun `字体倍率继续增加组件高度`() {
        val normal = HomeWidgetTokens.heightForContentWidth(170.dp, 1f)
        val large = HomeWidgetTokens.heightForContentWidth(170.dp, 1.5f)
        assertTrue(large > normal)
        // 手机宽度按 260dp/倍率增长，覆盖 1.5 倍字号下换行 + 徽标下移多出的一行。
        assertEquals(342.dp, large)
    }

    @Test
    fun `两倍字号留出足够高度避免标题被裁切`() {
        // 200% 字号下标题、徽标、主数值和多行次要信息都要放得下：212 + 260。
        assertEquals(472.dp, HomeWidgetTokens.heightForContentWidth(170.dp, 2f))
        // 更窄的卡片每行字数更少：224 + 240 * 0.5。
        assertEquals(344.dp, HomeWidgetTokens.heightForContentWidth(140.dp, 1.5f))
        assertEquals(464.dp, HomeWidgetTokens.heightForContentWidth(140.dp, 2f))
        // 更宽的卡片换行更少：196 + 200。
        assertEquals(296.dp, HomeWidgetTokens.heightForContentWidth(210.dp, 1.5f))
        assertEquals(396.dp, HomeWidgetTokens.heightForContentWidth(210.dp, 2f))
        // 小于 1.0 的字号不应压缩高度。
        assertEquals(212.dp, HomeWidgetTokens.heightForContentWidth(170.dp, 0.85f))
    }

    @Test
    fun `字体高度随倍率单调递增`() {
        val widths = listOf(140.dp, 170.dp, 210.dp)
        val scales = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)
        widths.forEach { width ->
            scales.zipWithNext().forEach { (small, large) ->
                val smallHeight = HomeWidgetTokens.heightForContentWidth(width, small)
                val largeHeight = HomeWidgetTokens.heightForContentWidth(width, large)
                if (large > 1f) {
                    assertTrue(largeHeight > smallHeight)
                } else {
                    // 小于 1.0 的系统字号不压缩卡片高度，0.85→1.0 允许持平。
                    assertTrue(largeHeight >= smallHeight)
                }
            }
        }
    }

    @Test
    fun `编辑态安全区宽度覆盖删除控件与卡片内边距的差值`() {
        // 4dp 外边距 + 48dp 热区 - 12dp 卡片内边距。
        assertEquals(40.dp, HomeWidgetTokens.EditControlSafeInset)
    }
}
