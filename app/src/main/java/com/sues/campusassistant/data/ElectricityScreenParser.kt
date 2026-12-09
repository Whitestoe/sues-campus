package com.sues.campusassistant.data

import com.sues.campusassistant.model.ElectricityReading

object ElectricityScreenParser {
    private val room = Regex("""^[A-Za-z]?\d{3,5}$""")
    private val remaining = Regex("""\d+(?:\.\d+)?\s*度""")

    fun parse(lines: List<String>, fetchedAt: Long): ElectricityReading? {
        val cleaned = lines.map(String::trim).filter(String::isNotBlank)
        // 标签和数值可能在同一行（“剩余电量：12.5 度”），不能要求整行匹配。
        val remainingMatch = cleaned
            .firstOrNull { it.contains("剩余") }
            ?.let(remaining::find)
            ?: cleaned.firstNotNullOfOrNull(remaining::find)
            ?: return null
        val roomIndex = cleaned.indexOf("房间")
        val roomName = if (roomIndex >= 0) {
            cleaned.drop(roomIndex + 1).firstOrNull(room::matches)
        } else null
        return ElectricityReading(roomName, remainingMatch.value, fetchedAt)
    }
}
