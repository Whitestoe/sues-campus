package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationOrderStoreTest {
    @Test
    fun `保留自定义顺序并补齐缺失页面`() {
        val order = NavigationOrderStore.normalize(
            listOf("ACADEMIC", "HOME", "CAMPUS_CARD", "ACCOUNT", "UNKNOWN")
        )

        assertEquals(listOf("HOME", "ACADEMIC", "CAMPUS_CARD"), order.take(3))
        assertEquals(listOf("TOOLBOX", "ACCOUNT"), order.takeLast(2))
        assertEquals(NavigationOrderStore.DEFAULT_ORDER.toSet(), order.toSet())
    }

    @Test
    fun `空顺序恢复默认导航`() {
        assertEquals(
            NavigationOrderStore.DEFAULT_ORDER,
            NavigationOrderStore.normalize(emptyList()),
        )
    }
}
