package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ElectricityScreenParserTest {
    @Test
    fun readsRoomAndRemainingElectricity() {
        val reading = ElectricityScreenParser.parse(
            listOf("电费查询结果", "房间", "2018", "剩余电量", "10.4度", "充值"),
            123L,
        )

        assertEquals("2018", reading?.roomName)
        assertEquals("10.4度", reading?.remaining)
        assertEquals(123L, reading?.fetchedAt)
    }
}
