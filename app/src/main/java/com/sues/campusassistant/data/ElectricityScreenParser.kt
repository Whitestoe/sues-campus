package com.sues.campusassistant.data

import com.sues.campusassistant.model.ElectricityReading

object ElectricityScreenParser {
    private val room = Regex("""^\d{3,5}$""")
    private val remaining = Regex("""\d+(?:\.\d+)?\s*度""")

    fun parse(lines: List<String>, fetchedAt: Long): ElectricityReading? {
        val cleaned = lines.map(String::trim).filter(String::isNotBlank)
        val remainingText = cleaned.firstOrNull(remaining::matches) ?: return null
        val roomIndex = cleaned.indexOf("房间")
        val roomName = if (roomIndex >= 0) {
            cleaned.drop(roomIndex + 1).firstOrNull(room::matches)
        } else null
        return ElectricityReading(roomName, remainingText, fetchedAt)
    }
}
