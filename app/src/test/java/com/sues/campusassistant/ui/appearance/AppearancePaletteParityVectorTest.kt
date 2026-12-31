package com.sues.campusassistant.ui.appearance

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * 与 iOS `ThemeParityTests.vectors` 共用的 12 套最终色板向量。
 *
 * Android 是主题算法的基线；把这组 8 位结果固定在 Android 侧，确保 iOS 端
 * 对照的“Android 结果”不会随重构悄悄漂移。字段顺序：
 * accent, accentSecondary, primaryText, secondaryText, tertiaryText,
 * success, warning, error, notice, onAccent。
 */
class AppearancePaletteParityVectorTest {
    private data class Vector(
        val id: String,
        val mode: ThemeMode,
        val expected: List<String>,
    )

    private val vectors = listOf(
        Vector("deep_blue", ThemeMode.DARK, listOf("7D9BFC", "9AACDF", "FCFEFF", "CCD0E1", "A2A8C5", "72F3CC", "F3AD72", "FF7882", "72C3F3", "0E121D")),
        Vector("amoled_black", ThemeMode.DARK, listOf("B8BCC2", "B6BBC3", "FDFEFF", "D0D4DD", "A7AFC0", "83E2C3", "E2D083", "F99099", "83C0E2", "151616")),
        Vector("warm_sand", ThemeMode.DARK, listOf("F4D185", "DCC99D", "FFFFFC", "E0D9CD", "C4B9A3", "75F096", "F0C375", "FF9D8E", "75E9F0", "1C180F")),
        Vector("ocean_blue", ThemeMode.DARK, listOf("82D2F7", "9DC9DC", "FCFFFF", "CCD9E1", "A3BAC4", "74F1C4", "F1D774", "FF8D9D", "74C8F1", "0F181D")),
        Vector("iris", ThemeMode.DARK, listOf("BE8AFF", "B49ADF", "FEFCFF", "D6CCE1", "B3A2C5", "71F4D9", "F4B371", "FF777C", "71BBF4", "16101D")),
        Vector("clay", ThemeMode.DARK, listOf("F3A086", "DAAC9F", "FFFEFC", "E0D1CD", "C4ABA3", "75F08F", "F0C075", "FC847B", "7BACFC", "1C120F")),
        Vector("deep_blue", ThemeMode.LIGHT, listOf("2244B4", "42568A", "292C38", "454A5F", "515770", "13624B", "864C1A", "A42029", "1A5D86", "EFF5FF")),
        Vector("amoled_black", ThemeMode.LIGHT, listOf("575B61", "565A63", "2B2F36", "4A505A", "555D6C", "1F644E", "695B20", "962E36", "276181", "F7F7F8")),
        Vector("warm_sand", ThemeMode.LIGHT, listOf("72581C", "6B5B3B", "383329", "5E5746", "665C49", "176B2E", "775519", "A23022", "17666B", "FAF7EF")),
        Vector("ocean_blue", ThemeMode.LIGHT, listOf("1D6181", "3D627B", "293338", "46575E", "4C5E68", "156749", "6C5A16", "A3212E", "1B6285", "EFF8FC")),
        Vector("iris", ThemeMode.LIGHT, listOf("5722B4", "614591", "302938", "53455F", "635373", "136252", "7F4C19", "A42025", "1B5B8D", "F7EFFF")),
        Vector("clay", ThemeMode.LIGHT, listOf("923F26", "7D5145", "382D29", "5E4C46", "6D574F", "176B28", "775219", "A22D22", "2252A2", "FEF4F0")),
    )

    private val roles = listOf(
        "accent", "accentSecondary", "primaryText", "secondaryText", "tertiaryText",
        "success", "warning", "error", "notice", "onAccent",
    )

    private fun hex(value: Float): String {
        val channel = (value.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return String.format(Locale.ROOT, "%02X", channel)
    }

    private fun hex(color: Color): String = hex(color.red) + hex(color.green) + hex(color.blue)

    @Test
    fun finalPalettesMatchSharedParityVectors() {
        val presets = AppearancePalettes.presets.associateBy { it.id }
        assertEquals(12, vectors.map { it.id to it.mode }.distinct().size)
        val mismatches = mutableListOf<String>()
        vectors.forEach { vector ->
            val palette = presets.getValue(vector.id).palette(vector.mode)
            val actual = listOf(
                palette.accent, palette.accentSecondary,
                palette.primaryText, palette.secondaryText, palette.tertiaryText,
                palette.success, palette.warning, palette.error, palette.notice,
                palette.onAccent,
            ).map(::hex)
            roles.zip(actual).zip(vector.expected).forEach { (named, expected) ->
                if (named.second != expected) {
                    mismatches += "${vector.id}/${vector.mode}/${named.first}: expected $expected, got ${named.second}"
                }
            }
        }
        assertTrue(mismatches.joinToString("\n"), mismatches.isEmpty())
    }
}
