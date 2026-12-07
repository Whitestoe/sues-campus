package com.sues.campusassistant.ui.webshortcuts

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryTileLayoutTest {
    @Test
    fun `窄卡为两行名称和 VPN 状态行保留最小高度`() {
        assertTrue(calculatedEntryTileHeight(101.dp, 1f) >= 136.dp)
        assertTrue(
            calculatedEntryTileHeight(101.dp, 2f) >
                calculatedEntryTileHeight(101.dp, 1f),
        )
    }

    @Test
    fun `窄卡和大字体使用较小图标`() {
        assertEquals(40.dp, calculatedEntryIconSize(101.dp, 1f))
        assertEquals(40.dp, calculatedEntryIconSize(180.dp, 1.5f))
        assertEquals(56.dp, calculatedEntryIconSize(180.dp, 1f))
    }
}
