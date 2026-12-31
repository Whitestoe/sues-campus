package com.sues.campusassistant.ui.appearance

import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.ui.theme.effectiveSurfaceOpacity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * 主题容器的纯 JVM 对比度回归测试（不启动 Compose、不依赖 Android 运行时）：
 * - 所有 12 套调色板（6 预设 × LIGHT/DARK）的正文/说明/辅助字/强调/状态色，
 *   必须对 [SemanticPalette.contentBackgrounds] 的每个实际容器达到 WCAG AA 小字 4.5:1；
 * - 重点覆盖 M3 AlertDialog 的 surfaceContainerHigh / surfaceVariant、surfaceContainerHighest；
 * - IMAGE 背景：遮罩有可读下限（旧设置 0% 也会自动抬升），widgetOpacity=0.5
 *   的最坏设置 + 纯黑/纯白/中间灰/纯色照片 + 半透明卡片合成后仍达到 4.5:1。
 * 相对亮度在这里独立实现（标准 sRGB 公式），不复用调色板内部实现，也不使用
 * android.graphics.ColorUtils（本地 JVM 调用它只会得到 not mocked 异常）。
 */
class ThemeContainerContrastTest {
    private data class Ink(val name: String, val color: Color)

    private fun inks(palette: SemanticPalette): List<Ink> = listOf(
        Ink("primaryText", palette.primaryText),
        Ink("secondaryText", palette.secondaryText),
        Ink("tertiaryText", palette.tertiaryText),
        Ink("accent", palette.accent),
        Ink("accentSecondary", palette.accentSecondary),
        Ink("success", palette.success),
        Ink("warning", palette.warning),
        Ink("error", palette.error),
        Ink("notice", palette.notice),
    )

    /** 名称形如 `deep_blue/DARK`；顺序为先 DARK 后 LIGHT，每套预设各两套。 */
    private fun palettes(): List<Pair<String, SemanticPalette>> =
        listOf(ThemeMode.DARK, ThemeMode.LIGHT).flatMap { mode ->
            AppearancePalettes.presets.map { preset -> "${preset.id}/${mode.name}" to preset.palette(mode) }
        }

    private fun channel(value: Float): Double {
        val c = value.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    /** WCAG 2.x 相对亮度：0.2126 R + 0.7152 G + 0.0722 B（sRGB 线性化后）。 */
    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun contrast(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    private fun hex(color: Color): String {
        val red = (color.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        val green = (color.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        val blue = (color.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return String.format(Locale.ROOT, "#%02X%02X%02X", red, green, blue)
    }

    private fun ratioText(value: Double): String = String.format(Locale.ROOT, "%.3f", value)

    /**
     * 「over 以 alpha 叠在不透明的 under 上」的最终颜色。
     * Compose 的 Color 是预乘前的 sRGB 分量，因此按通道做 source-over 合成即可。
     */
    private fun composite(under: Color, over: Color, alpha: Float = over.alpha): Color {
        val a = alpha.coerceIn(0f, 1f)
        return Color(
            red = over.red * a + under.red * (1f - a),
            green = over.green * a + under.green * (1f - a),
            blue = over.blue * a + under.blue * (1f - a),
            alpha = 1f,
        )
    }

    @Test
    fun twelvePalettesSpanSixPresetsAndBothModes() {
        val entries = palettes()
        assertEquals(6, AppearancePalettes.presets.size)
        assertEquals(12, entries.size)
        assertEquals(12, entries.map { it.first }.distinct().size)
        assertEquals(6, entries.count { it.first.endsWith("/DARK") })
        assertEquals(6, entries.count { it.first.endsWith("/LIGHT") })
    }

    @Test
    fun allTwelvePalettesMeetAaOnEveryContentContainer() {
        val failures = ArrayList<String>()
        var worst = Double.MAX_VALUE
        for ((name, palette) in palettes()) {
            for (ink in inks(palette)) {
                for (background in palette.contentBackgrounds) {
                    val ratio = contrast(ink.color, background)
                    if (ratio < worst) worst = ratio
                    if (ratio < 4.5) {
                        failures += "$name ${ink.name} ${hex(ink.color)} on ${hex(background)} = ${ratioText(ratio)}"
                    }
                }
            }
        }
        assertTrue(
            "${failures.size} 个前景/容器组合低于 4.5:1：\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
        assertTrue("最差调色板组合应不低于 4.5:1，实际 $worst", worst >= 4.5)
    }

    @Test
    fun dialogAndSurfaceVariantContainersCarryStatusAndAuxiliaryText() {
        for ((name, palette) in palettes()) {
            assertEquals("surfaceVariant 应与弹窗底色同源", palette.surfaceContainerHigh, palette.surfaceVariant)
            val containers = listOf(
                "surfaceContainerHigh/AlertDialog" to palette.surfaceContainerHigh,
                "surfaceVariant" to palette.surfaceVariant,
                "surfaceContainerHighest" to palette.surfaceContainerHighest,
                "surface" to palette.surface,
            )
            for ((containerName, background) in containers) {
                for (ink in inks(palette)) {
                    val ratio = contrast(ink.color, background)
                    assertTrue(
                        "$name ${ink.name}=${hex(ink.color)} on $containerName=${hex(background)} = ${ratioText(ratio)} < 4.5",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun onAccentMeetsAaOnAccentAndAccentSecondary() {
        for ((name, palette) in palettes()) {
            // MainActivity 的 M3 映射：primary→accent，secondary/tertiary→accentSecondary，
            // onPrimary/onSecondary/onTertiary→onAccent。
            for ((backgroundName, background) in listOf(
                "accent" to palette.accent,
                "accentSecondary" to palette.accentSecondary,
            )) {
                val ratio = contrast(palette.onAccent, background)
                assertTrue(
                    "$name onAccent=${hex(palette.onAccent)} on $backgroundName=${hex(background)} = ${ratioText(ratio)} < 4.5",
                    ratio >= 4.5,
                )
            }
        }
    }

    @Test
    fun imageScrimUsesVisibleDefaultAndClampsSliderValues() {
        for ((name, palette) in palettes()) {
            val presetId = name.substringBefore('/')
            val settings = AppearanceSettings(
                themePreset = presetId,
                backgroundMode = BackgroundMode.IMAGE,
                imagePath = AppearanceFiles.BACKGROUND,
                widgetOpacity = 0.5f,
            ).normalized()
            assertEquals(name, BackgroundMode.IMAGE, settings.backgroundMode)
            assertEquals("$name 用户可把卡片调到 0.5", 0.5f, settings.widgetOpacity, 0f)
            assertEquals(
                "$name IMAGE 模式下卡片/Widget 最低不透明度仍是 0.5",
                0.5f,
                effectiveSurfaceOpacity(settings, palette.mode),
                0f,
            )
            val scrim = imageBackdropScrim(palette, effectiveImageScrim(settings.backgroundScrim))
            // Compose Color 的通道有量化精度，不能用 Float 精确比较 0.82f 与 0.81960785。
            val channelTolerance = 1f / 255f
            assertEquals(
                "$name 默认遮罩应保持图片可见",
                DEFAULT_BACKGROUND_SCRIM,
                settings.backgroundScrim,
                0f,
            )
            assertEquals(
                "$name 默认遮罩 alpha 应与设置一致",
                DEFAULT_BACKGROUND_SCRIM,
                scrim.alpha,
                channelTolerance,
            )
            val scrimBase = if (palette.mode == ThemeMode.LIGHT) palette.surfaceRaised else palette.scrim
            assertEquals("$name 遮罩色相应取 surfaceRaised/scrim 的 R", scrimBase.red, scrim.red, 0f)
            assertEquals("$name 遮罩色相应取 surfaceRaised/scrim 的 G", scrimBase.green, scrim.green, 0f)
            assertEquals("$name 遮罩色相应取 surfaceRaised/scrim 的 B", scrimBase.blue, scrim.blue, 0f)

            // 低于下限的旧值/非数值抬到允许的最低值，1 及以上完全不透明。
            assertEquals(MIN_BACKGROUND_SCRIM, effectiveImageScrim(0f), 0f)
            assertEquals(MIN_BACKGROUND_SCRIM, effectiveImageScrim(Float.NaN), 0f)
            assertEquals(MIN_BACKGROUND_SCRIM, effectiveImageScrim(0.1f), 0.0001f)
            assertEquals(0.35f, effectiveImageScrim(0.35f), 0.0001f)
            assertEquals(0.92f, effectiveImageScrim(0.92f), 0.0001f)
            assertEquals(1f, effectiveImageScrim(2f), 0f)
            assertEquals(
                MIN_BACKGROUND_SCRIM,
                imageBackdropScrim(palette, 0f).alpha,
                channelTolerance,
            )
            assertEquals(
                MIN_BACKGROUND_SCRIM,
                imageBackdropScrim(palette, Float.NaN).alpha,
                channelTolerance,
            )
            assertEquals(0.95f, imageBackdropScrim(palette, 0.95f).alpha, channelTolerance)
            assertEquals(1f, imageBackdropScrim(palette, 2f).alpha, 0f)
            assertEquals(
                MIN_BACKGROUND_SCRIM,
                AppearanceSettings(
                    backgroundMode = BackgroundMode.IMAGE,
                    imagePath = AppearanceFiles.BACKGROUND,
                    backgroundScrim = 0f,
                ).normalized().backgroundScrim,
                0f,
            )
            assertEquals(
                MIN_BACKGROUND_SCRIM,
                AppearanceSettings.fromJson(
                    AppearanceSettings(backgroundScrim = 0f).toJson()
                ).backgroundScrim,
                0f,
            )

            // 非 IMAGE 模式仍严格沿用用户设置，不套用图片安全下限。
            val themeSettings = AppearanceSettings(
                themePreset = presetId,
                backgroundMode = BackgroundMode.THEME,
                widgetOpacity = 0.7f,
            ).normalized()
            assertEquals(0.7f, effectiveSurfaceOpacity(themeSettings, palette.mode), 0f)
        }
    }

    @Test
    fun readableBackdropScrimKeepsHalfOpacityCardsReadableForWorstCasePhotos() {
        val photos = listOf(
            "black" to Color(0f, 0f, 0f, 1f),
            "white" to Color(1f, 1f, 1f, 1f),
            "midGray" to Color(0.5f, 0.5f, 0.5f, 1f),
            "red" to Color(1f, 0f, 0f, 1f),
            "green" to Color(0f, 1f, 0f, 1f),
            "blue" to Color(0f, 0f, 1f, 1f),
        )
        val failures = ArrayList<String>()
        var worst = Double.MAX_VALUE
        for ((name, palette) in palettes()) {
            val settings = AppearanceSettings(
                themePreset = name.substringBefore('/'),
                backgroundMode = BackgroundMode.IMAGE,
                imagePath = AppearanceFiles.BACKGROUND,
                widgetOpacity = 0.5f,
                backgroundScrim = READABLE_BACKGROUND_SCRIM,
            ).normalized()
            val contentOpacity = effectiveSurfaceOpacity(settings, palette.mode)
            assertEquals("$name 图片模式卡片最低不透明度", 0.5f, contentOpacity, 0f)
            assertEquals("$name 高遮罩设置应保留", READABLE_BACKGROUND_SCRIM, settings.backgroundScrim, 0f)
            val scrim = imageBackdropScrim(palette, effectiveImageScrim(settings.backgroundScrim))

            for ((photoName, photo) in photos) {
                val backdrop = composite(under = photo, over = scrim)
                val layers = ArrayList<Pair<String, Color>>()
                layers += "backdrop" to backdrop
                // MainActivity 自适应顶栏：backgroundTop 以 86% 叠在背景上。
                layers += "topBar(backgroundTop@0.86)" to composite(backdrop, palette.backgroundTop, 0.86f)
                // surfaceSpec(CARD/WIDGET/ENTRY_TILE) 与 WidgetTheme 的真实卡片底色：opacity ∈ [0.5, 1]。
                val cardColors = listOf(
                    "surfaceRaised" to palette.surfaceRaised,
                    "surface" to palette.surface,
                    "widgetSurface" to palette.widgetSurface,
                )
                for ((cardName, cardColor) in cardColors) {
                    for (alpha in listOf(0.5f, 0.6f, 0.75f, 0.86f, 0.92f, 1f)) {
                        layers += "$cardName@$alpha" to composite(backdrop, cardColor, alpha)
                    }
                }
                // 卡片之上再画半透明容器（状态底、嵌套容器、禁用态等）。
                val containers = listOf(
                    "backgroundTop" to palette.backgroundTop,
                    "backgroundBottom" to palette.backgroundBottom,
                    "surfaceContainerLowest" to palette.surfaceContainerLowest,
                    "surfaceContainerLow" to palette.surfaceContainerLow,
                    "surfaceContainer" to palette.surfaceContainer,
                    "surfaceContainerHigh" to palette.surfaceContainerHigh,
                    "surfaceContainerHighest" to palette.surfaceContainerHighest,
                    "primaryDim" to palette.primaryDim,
                    "primaryContainer" to palette.primaryContainer,
                    "secondaryContainer" to palette.secondaryContainer,
                )
                for ((containerName, container) in containers) {
                    for (alpha in listOf(0.5f, 0.75f, 1f)) {
                        layers += "$containerName@$alpha" to composite(backdrop, container, alpha)
                        layers += "surfaceRaised@0.5/$containerName@0.5" to
                            composite(composite(backdrop, palette.surfaceRaised, 0.5f), container, 0.5f)
                    }
                }
                for ((layerName, background) in layers) {
                    for (ink in inks(palette)) {
                        val ratio = contrast(ink.color, background)
                        if (ratio < worst) worst = ratio
                        if (ratio < 4.5) {
                            failures += "$name photo=$photoName ${ink.name}=${hex(ink.color)} on $layerName=${hex(background)} = ${ratioText(ratio)}"
                        }
                    }
                }
            }
        }
        assertTrue(
            "${failures.size} 个图片/半透明合成组合低于 4.5:1：\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
        assertTrue("最差图片合成对比度应不低于 4.5:1，实际 $worst", worst >= 4.5)
    }
}
