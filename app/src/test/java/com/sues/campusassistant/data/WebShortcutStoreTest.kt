package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WebShortcutStoreTest {
    @Test
    fun `网站快捷配置可往返序列化`() {
        val items = listOf(
            WebShortcut("1", "教务系统", "https://example.edu", true, "/tmp/icon.png"),
            WebShortcut("2", "邮箱", "https://mail.example.com", false),
        )

        assertEquals(items, WebShortcutCodec.decode(WebShortcutCodec.encode(items)))
    }

    @Test
    fun `损坏配置不会导致应用崩溃`() {
        assertEquals(emptyList<WebShortcut>(), WebShortcutCodec.decode("{broken"))
    }
}
