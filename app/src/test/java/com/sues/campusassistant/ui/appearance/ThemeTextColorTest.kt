package com.sues.campusassistant.ui.appearance

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 正文与说明文字的配色规则：
 * 1. 每个主题都必须单独达到可读对比度，而不是所有主题共用一支固定灰/白；
 * 2. 语义色（强调、成功、警告、错误）也不允许跨主题保持同一颜色。
 */
class ThemeTextColorTest {

    @Test
    fun `每个主题的正文与说明文字满足各自底色的对比度`() {
        AppearancePalettes.presets.forEach { preset ->
            ThemeMode.entries.forEach { mode ->
                val palette = preset.palette(mode)
                assertTrue(
                    "${preset.id}-$mode primary on surface",
                    AppearancePalettes.contrastRatio(palette.primaryText, palette.surface) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode primary on raised",
                    AppearancePalettes.contrastRatio(palette.primaryText, palette.surfaceRaised) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode secondary on surface",
                    AppearancePalettes.contrastRatio(palette.secondaryText, palette.surface) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode secondary on raised",
                    AppearancePalettes.contrastRatio(palette.secondaryText, palette.surfaceRaised) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode tertiary on surface",
                    AppearancePalettes.contrastRatio(palette.tertiaryText, palette.surface) >= 3.5,
                )
            }
        }
    }

    @Test
    fun `正文文字颜色随主题变化而不是共用一个颜色`() {
        ThemeMode.entries.forEach { mode ->
            val primary = AppearancePalettes.presets.map { it.palette(mode).primaryText }
            val secondary = AppearancePalettes.presets.map { it.palette(mode).secondaryText }
            assertTrue(
                "$mode primaryText 只有 ${primary.distinct().size} 种主题色",
                primary.distinct().size >= 5,
            )
            assertTrue(
                "$mode secondaryText 只有 ${secondary.distinct().size} 种主题色",
                secondary.distinct().size >= 5,
            )
        }
    }

    @Test
    fun `语义状态色按主题单独校准`() {
        ThemeMode.entries.forEach { mode ->
            val presets = AppearancePalettes.presets
            val success = presets.map { it.palette(mode).success }
            val warning = presets.map { it.palette(mode).warning }
            val notice = presets.map { it.palette(mode).notice }
            assertTrue("$mode success 应随主题变化", success.distinct().size >= 4)
            assertTrue("$mode warning 应随主题变化", warning.distinct().size >= 4)
            assertTrue("$mode notice 应随主题变化", notice.distinct().size >= 4)
            presets.forEach { preset ->
                val palette = preset.palette(mode)
                listOf(
                    "success" to palette.success,
                    "warning" to palette.warning,
                    "error" to palette.error,
                    "notice" to palette.notice,
                ).forEach { (label, color) ->
                    assertTrue(
                        "${preset.id}-$mode $label on surface",
                        AppearancePalettes.contrastRatio(color, palette.surface) >= 4.5,
                    )
                }
            }
        }
    }
}
