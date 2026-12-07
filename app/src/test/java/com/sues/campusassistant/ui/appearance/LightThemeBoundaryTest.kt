package com.sues.campusassistant.ui.appearance

import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * SUES_UI_FIX_AGENT_HANDOFF.md §4.2 验收项：
 * 六套浅色主题逐套验证「背景 / 页面卡 / 组件卡 / 描边」的边界稳定可辨，
 * 防止再次退化为「近白背景 + 纯白卡 + 几乎不可见描边」。
 *
 * 色值由 ../SUES_UI_Redesign_Handoff/tools/generate_tokens.py 单一真源派生，
 * 本测试只校验语义关系，不重复硬编码十六进制。
 */
class LightThemeBoundaryTest {

    @Test
    fun `六套浅色主题背景与页面卡组件卡具有稳定明度差`() {
        AppearancePalettes.presets.forEach { preset ->
            val p = preset.palette(ThemeMode.LIGHT)
            val bg = luminance(p.backgroundBottom)
            val surface = luminance(p.surface)
            val raised = luminance(p.surfaceRaised)
            assertTrue(
                "${preset.id} 背景->页面卡明度差不足（白卡放白底）",
                surface - bg >= 0.06,
            )
            assertTrue(
                "${preset.id} 页面卡->组件卡明度差不足（层级不分）",
                raised - surface >= 0.015,
            )
            assertTrue(
                "${preset.id} 页面卡底色与容器层级未分离",
                luminance(p.surfaceContainerLow) <= surface,
            )
        }
    }

    @Test
    fun `六套浅色主题描边为独立不透明中性色且边界可辨`() {
        val distinct = mutableSetOf<Color>()
        AppearancePalettes.presets.forEach { preset ->
            val p = preset.palette(ThemeMode.LIGHT)
            assertEquals("${preset.id} cardBorder 必须是不透明最终色", 1f, p.cardBorder.alpha, 0f)
            assertEquals("${preset.id} widgetBorder 必须是不透明最终色", 1f, p.widgetBorder.alpha, 0f)
            assertTrue(
                "${preset.id} cardBorder/surface 边界不可辨",
                AppearancePalettes.contrastRatio(p.cardBorder, p.surface) >= 1.35,
            )
            assertTrue(
                "${preset.id} widgetBorder/surfaceRaised 边界不可辨",
                AppearancePalettes.contrastRatio(p.widgetBorder, p.surfaceRaised) >= 1.45,
            )
            assertTrue(
                "${preset.id} 组件卡边框不应比页面卡更浅",
                luminance(p.widgetBorder) <= luminance(p.cardBorder),
            )
            distinct += p.cardBorder
        }
        assertEquals("六套 cardBorder 应保留各自色相，不能全变成同一套灰白", 6, distinct.size)
    }

    @Test
    fun `深色模式描边不随浅色修复漂移`() {
        AppearancePalettes.presets.forEach { preset ->
            val p = preset.palette(ThemeMode.DARK)
            assertEquals(p.outline, p.cardBorder)
            assertEquals(p.outline, p.widgetBorder)
        }
    }

    @Test
    fun `浅色正文与状态色对比度不回归`() {
        AppearancePalettes.presets.forEach { preset ->
            val p = preset.palette(ThemeMode.LIGHT)
            assertTrue(
                "${preset.id} primaryText",
                AppearancePalettes.contrastRatio(p.primaryText, p.surface) >= 4.5,
            )
            assertTrue(
                "${preset.id} secondaryText",
                AppearancePalettes.contrastRatio(p.secondaryText, p.surface) >= 4.5,
            )
            assertTrue(
                "${preset.id} accent",
                AppearancePalettes.contrastRatio(p.accent, p.surface) >= 4.5,
            )
            listOf("success" to p.success, "warning" to p.warning,
                "error" to p.error, "notice" to p.notice).forEach { (name, color) ->
                assertTrue(
                    "${preset.id} $name",
                    AppearancePalettes.contrastRatio(color, p.surface) >= 3.0,
                )
            }
        }
    }

    @Test
    fun `侧栏宽度断点落在手册范围且窄屏仍留足标签余量`() {
        val cases = listOf(
            320 to 128, 359 to 128, 360 to 136, 412 to 136,
            599 to 136, 600 to 144, 839 to 144, 840 to 152, 1200 to 152,
        )
        cases.forEach { (widthDp, expected) ->
            val actual = SuesDesignTokens.Space.sidebarWidth(widthDp).value
            assertEquals("screenWidthDp=$widthDp", expected.toFloat(), actual, 0f)
        }
        // 最长导航标签「便捷入口 / 外观设置」4 字 @14sp ≈ 56dp；
        // 容器两侧 padding、强调条、间距和行内 padding 合计约 60dp，
        // 156dp 仍能为最长标签保留约 40dp，单行不依赖省略号。
        assertTrue(SuesDesignTokens.Space.sidebarWidth(320).value >= 128f)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double = value.toDouble().let {
            if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
