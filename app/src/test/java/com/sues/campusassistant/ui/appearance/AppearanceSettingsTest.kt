package com.sues.campusassistant.ui.appearance

import com.sues.campusassistant.ui.theme.effectiveSurfaceOpacity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceSettingsTest {
    @Test
    fun `设置序列化保留主题和图片路径并清理旧个性化字段`() {
        val settings = AppearanceSettings(
            themePreset = AppearancePalettes.WARM_SAND,
            customAccent = 0xFF123456,
            backgroundMode = BackgroundMode.IMAGE,
            imagePath = AppearanceFiles.BACKGROUND,
            imageScale = 1.4f,
            dimAmount = 0.52f,
            blurRadius = 12f,
            widgetOpacity = 0.78f,
            widgetCategoryThemes = mapOf("STUDY" to "violet"),
        ).normalized()
        val expected = AppearanceSettings(
            themePreset = AppearancePalettes.WARM_SAND,
            backgroundMode = BackgroundMode.IMAGE,
            imagePath = AppearanceFiles.BACKGROUND,
            imageScale = 1f,
            blurRadius = 12f,
            widgetOpacity = 0.78f,
        )
        assertEquals(expected, settings)
        assertEquals(expected, AppearanceSettings.fromJson(settings.toJson()))
    }

    @Test
    fun `异常图片路径和越界参数安全回退`() {
        val settings = AppearanceSettings(
            backgroundMode = BackgroundMode.IMAGE,
            imagePath = "../../private",
            imageScale = 20f,
            dimAmount = -1f,
            blurRadius = 99f,
            widgetOpacity = 0f,
        ).normalized()
        assertEquals(BackgroundMode.THEME, settings.backgroundMode)
        assertEquals(null, settings.imagePath)
        assertEquals(1f, settings.imageScale, 0f)
        assertEquals(0.48f, settings.dimAmount, 0f)
        assertEquals(24f, settings.blurRadius, 0f)
        assertEquals(0.5f, settings.widgetOpacity, 0f)
    }

    @Test
    fun `未知版本恢复默认而不崩溃`() {
        val raw = AppearanceSettings().toJson().replace("\"schemaVersion\":2", "\"schemaVersion\":99")
        assertEquals(AppearanceSettings(), AppearanceSettings.fromJson(raw))
    }

    @Test
    fun `旧版默认遮罩迁移到更通透的默认值并保留新版自定义值`() {
        val legacyDefault = AppearanceSettings(backgroundScrim = 0.85f).toJson()
            .replace("\"schemaVersion\":2", "\"schemaVersion\":1")
        assertEquals(DEFAULT_BACKGROUND_SCRIM, AppearanceSettings.fromJson(legacyDefault).backgroundScrim, 0f)

        val legacyCustom = AppearanceSettings(backgroundScrim = 1f).toJson()
            .replace("\"schemaVersion\":2", "\"schemaVersion\":1")
        assertEquals(1f, AppearanceSettings.fromJson(legacyCustom).backgroundScrim, 0f)

        val current = AppearanceSettings(backgroundScrim = READABLE_BACKGROUND_SCRIM).toJson()
        assertEquals(
            READABLE_BACKGROUND_SCRIM,
            AppearanceSettings.fromJson(current).backgroundScrim,
            0f,
        )
    }

    @Test
    fun `旧纯色背景和非有限数值回退为统一主题`() {
        val settings = AppearanceSettings(
            backgroundMode = BackgroundMode.SOLID,
            solidColor = 0xFFFFFFFF,
            imageScale = Float.NaN,
            imageOffsetX = Float.POSITIVE_INFINITY,
            widgetOpacity = Float.NaN,
        ).normalized()

        assertEquals(BackgroundMode.THEME, settings.backgroundMode)
        assertEquals(null, settings.solidColor)
        assertEquals(1f, settings.imageScale, 0f)
        assertEquals(0f, settings.imageOffsetX, 0f)
        assertEquals(0.92f, settings.widgetOpacity, 0f)
        val solid = AppearancePalettes.solidColor(settings)
        assertTrue(AppearancePalettes.contrastRatio(solid, AppearancePalettes.DeepBlue.primaryText) >= 4.5)
    }

    @Test
    fun `旧自定义强调色不再覆盖统一主题`() {
        val resolved = AppearancePalettes.resolve(
            AppearanceSettings(customAccent = 0xFF010203)
        )
        assertEquals(AppearancePalettes.AmoledBlack.accent, resolved.accent)
        assertTrue(AppearancePalettes.contrastRatio(resolved.onAccent, resolved.accent) >= 4.5)
    }

    @Test
    fun `主题顺序以石墨开头且新建配置默认使用石墨`() {
        assertEquals(AppearancePalettes.AMOLED_BLACK, AppearancePalettes.presets.first().id)
        assertEquals(AppearancePalettes.AMOLED_BLACK, AppearanceSettings().themePreset)
    }

    @Test
    fun `全部主题的主要文字和强调色满足可读对比度`() {
        AppearancePalettes.presets.forEach { preset ->
            ThemeMode.entries.forEach { mode ->
                val palette = preset.palette(mode)
                assertTrue(
                    "${preset.id}-$mode primary",
                    AppearancePalettes.contrastRatio(palette.primaryText, palette.surface) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode secondary",
                    AppearancePalettes.contrastRatio(palette.secondaryText, palette.surface) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode accent",
                    AppearancePalettes.contrastRatio(palette.accent, palette.surface) >= 4.5,
                )
                assertTrue(
                    "${preset.id}-$mode on accent",
                    AppearancePalettes.contrastRatio(palette.onAccent, palette.accent) >= 4.5,
                )
            }
        }
    }

    @Test
    fun `图片背景模式在明暗下统一使用更低透明度安全下限`() {
        val settings = AppearanceSettings(
            backgroundMode = BackgroundMode.IMAGE,
            imagePath = AppearanceFiles.BACKGROUND,
            widgetOpacity = 0.5f,
        ).normalized()
        assertEquals(
            0.5f,
            effectiveSurfaceOpacity(settings, ThemeMode.DARK),
            0f,
        )
        assertEquals(
            0.5f,
            effectiveSurfaceOpacity(settings, ThemeMode.LIGHT),
            0f,
        )
    }

    @Test
    fun `应用内明暗模式可持久化并正确解析系统模式`() {
        val settings = AppearanceSettings(appearanceMode = AppearanceMode.DARK).normalized()
        assertEquals(settings, AppearanceSettings.fromJson(settings.toJson()))
        assertEquals(ThemeMode.DARK, settings.appearanceMode.resolveThemeMode(false))

        assertEquals(
            ThemeMode.LIGHT,
            AppearanceMode.SYSTEM.resolveThemeMode(false),
        )
        assertEquals(
            ThemeMode.DARK,
            AppearanceMode.SYSTEM.resolveThemeMode(true),
        )
        assertEquals(
            ThemeMode.LIGHT,
            AppearanceMode.LIGHT.resolveThemeMode(true),
        )
    }

}
