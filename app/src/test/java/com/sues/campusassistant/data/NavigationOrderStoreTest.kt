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

    @Test
    fun `缺失或损坏的存储回退默认导航`() {
        assertEquals(NavigationOrderStore.DEFAULT_ORDER, NavigationOrderStore.decode(null))
        assertEquals(NavigationOrderStore.DEFAULT_ORDER, NavigationOrderStore.decode("{"))
        assertEquals(NavigationOrderStore.DEFAULT_ORDER, NavigationOrderStore.decode("not-json"))
    }

    @Test
    fun `合法 JSON 保留自定义顺序并补齐页面`() {
        val raw = """["ACADEMIC","HOME","CAMPUS_CARD","ACCOUNT","UNKNOWN"]"""
        val order = NavigationOrderStore.decode(raw)

        assertEquals(listOf("HOME", "ACADEMIC", "CAMPUS_CARD"), order.take(3))
        assertEquals(listOf("ACADEMIC", "CAMPUS_CARD"), order.subList(1, 3))
        assertEquals(NavigationOrderStore.DEFAULT_ORDER.toSet(), order.toSet())
        assertEquals(
            NavigationOrderStore.DEFAULT_ORDER.size,
            order.size,
        )
    }

    @Test
    fun `合法空数组仍恢复默认导航`() {
        assertEquals(NavigationOrderStore.DEFAULT_ORDER, NavigationOrderStore.decode("[]"))
    }

    @Test
    fun `默认导航顺序保持既有定义`() {
        assertEquals(
            listOf(
                "HOME", "CAMPUS_CARD", "ACADEMIC", "GRADES", "EXAMS",
                "DELIVERY", "LEARNING", "WEBSITES", "LAUNDRY", "TOOLBOX", "ACCOUNT",
            ),
            NavigationOrderStore.DEFAULT_ORDER,
        )
    }
}
