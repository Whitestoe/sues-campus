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
        assertEquals(248.dp, large)
    }
}
