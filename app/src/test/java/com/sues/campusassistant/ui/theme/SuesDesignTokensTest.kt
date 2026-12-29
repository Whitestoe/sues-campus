package com.sues.campusassistant.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuesDesignTokensTest {
    @Test
    fun `Android 触控目标不小于 48dp`() {
        assertEquals(48.dp, SuesDesignTokens.Touch.MinTarget)
    }

    @Test
    fun `文本字号满足可读下限`() {
        assertTrue("正文/区块标题应不小于 14sp", SuesDesignTokens.Type.SectionTitle.value >= 14f)
        assertTrue("辅助字号应不小于 12sp", SuesDesignTokens.Type.PageSubtitle.value >= 12f)
        assertTrue("元信息字号应不小于 12sp", SuesDesignTokens.Type.MinSp.value >= 12f)
        assertTrue("元信息字号应不小于 12sp", SuesDesignTokens.Type.EntryStatus.value >= 12f)
        assertTrue("组件辅助字号应不小于 12sp", SuesDesignTokens.Type.WidgetTertiary.value >= 12f)
    }
}
