package com.sues.campusassistant.ui.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sues.campusassistant.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ThemeMode {
    DARK,
    LIGHT,
}

private fun mix(first: Color, second: Color, amount: Float): Color = Color(
    red = first.red + (second.red - first.red) * amount,
    green = first.green + (second.green - first.green) * amount,
    blue = first.blue + (second.blue - first.blue) * amount,
    alpha = first.alpha + (second.alpha - first.alpha) * amount,
)

private fun color(value: Long): Color = Color(value)

@Immutable
data class SemanticPalette(
    val mode: ThemeMode,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val accentSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val notice: Color,
    val outline: Color,
    val divider: Color,
    val widgetSurface: Color,
    val widgetOverlay: Color,
    val hairline: Color,
    val cardBorder: Color,
    val widgetBorder: Color,
    val scrim: Color,
) {
    val onAccent: Color get() = AppearancePalettes.onAccent(accent)
    val surfaceVariant: Color get() = surfaceContainerHigh
    val cardAlt: Color get() = surfaceContainerLow
    // 历史悬停底色，当前 UI 未直接使用；必须是贴近 surface 的低强调容器，
    // 否则「强调色做底再叠浅色文字」会在深色主题里落到无法达到 4.5:1 的明度区间。
    val primaryDim: Color get() = mix(surface, accent, 0.08f)
    val primaryContainer: Color
        get() = if (mode == ThemeMode.LIGHT) {
            // 浅色主题的容器必须是「浅底 + 主题色倾向」，直接用 accentSecondary
            // 会在石墨这类弱色主题下变成深灰块，侧栏选中项和图标瓦片就看不清了。
            mix(surface, accent, 0.14f)
        } else {
            mix(surface, accent, 0.22f)
        }
    val secondaryContainer: Color
        get() = if (mode == ThemeMode.LIGHT) {
            surfaceContainerHigh
        } else {
            mix(surface, accentSecondary, 0.20f)
        }
    /**
     * 实际承载正文/说明/状态色的全部背景角色（含由强调色派生的容器）。
     * 真正的弹窗底色是 [surfaceContainerHigh]，不是 [surface]；半透明卡片最终叠在
     * 页面背景或图片遮罩之上，因此调色板的对比校正必须覆盖这里的每一个角色。
     */
    val contentBackgrounds: List<Color>
        get() = listOf(
            backgroundTop,
            backgroundBottom,
            surface,
            surfaceRaised,
            surfaceContainerLowest,
            surfaceContainerLow,
            surfaceContainer,
            surfaceContainerHigh,
            surfaceContainerHighest,
            widgetSurface,
            primaryDim,
            primaryContainer,
            secondaryContainer,
        )
    val mutedText: Color get() = tertiaryText
    val navItem: Color get() = surfaceContainerLow
    val navActive: Color get() = primaryContainer
    val navInactive: Color get() = secondaryText
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(
            0f to backgroundTop,
            0.45f to mix(backgroundTop, backgroundBottom, 0.40f),
            1f to backgroundBottom,
        )
    val cardBrush: Brush
        get() = Brush.verticalGradient(
            if (mode == ThemeMode.LIGHT) {
                // v1.3：浅色页面卡用 surface -> surfaceContainerLow，
                // 组件卡仍用 surfaceRaised -> surface，两者语义层级不同。
                listOf(surface, surfaceContainerLow)
            } else {
                listOf(surfaceRaised, surface)
            }
        )
}

data class AppearancePreset(
    val id: String,
    val labelRes: Int,
    val darkPalette: SemanticPalette,
    val lightPalette: SemanticPalette,
) {
    fun palette(mode: ThemeMode): SemanticPalette =
        if (mode == ThemeMode.DARK) darkPalette else lightPalette

    /** 兼容旧调用；新代码应显式传入系统主题模式。 */
    val palette: SemanticPalette get() = darkPalette
}

object AppearancePalettes {
    const val DEEP_BLUE = "deep_blue"
    const val AMOLED_BLACK = "amoled_black"
    const val WARM_SAND = "warm_sand"
    const val OCEAN_BLUE = "ocean_blue"
    const val IRIS = "iris"
    const val CLAY = "clay"

    private fun palette(
        mode: ThemeMode,
        backgroundTop: Long,
        backgroundBottom: Long,
        surface: Long,
        surfaceRaised: Long,
        surfaceContainerLowest: Long,
        surfaceContainerLow: Long,
        surfaceContainer: Long,
        surfaceContainerHigh: Long,
        surfaceContainerHighest: Long,
        primaryText: Long,
        secondaryText: Long,
        tertiaryText: Long,
        accent: Long,
        accentSecondary: Long,
        success: Long,
        warning: Long,
        error: Long,
        notice: Long,
        outline: Long,
        divider: Long,
        widgetSurface: Long,
        widgetOverlay: Long,
        hairline: Long,
        cardBorder: Long,
        widgetBorder: Long,
        scrim: Long,
    ): SemanticPalette {
        // 文字色按各自主题再设计一次：保留预设的明度层级，把色相往主题强调色偏一点，
        // 再分别对正文/说明/辅助字做对比度兜底。兜底背景不是预设里的 surface，而是
        // 「实际承载文字的所有角色」中最接近文字明度的那个：浅色主题取最暗背景
        // （surfaceContainerHigh 通常最暗），深色主题取最亮背景（派生容器往往最亮）。
        // 派生容器又随 accent 明度变化，所以对整条链路做不动点迭代：
        // 先按候选背景生成整套文字色，再取新调色板里真正最难的背景，直到稳定。
        val light = mode == ThemeMode.LIGHT
        fun build(backdrop: Color): SemanticPalette {
            val themedAccent = adaptTone(color(accent), backdrop, light)
            return SemanticPalette(
                mode = mode,
                backgroundTop = color(backgroundTop),
                backgroundBottom = color(backgroundBottom),
                surface = color(surface),
                surfaceRaised = color(surfaceRaised),
                surfaceContainerLowest = color(surfaceContainerLowest),
                surfaceContainerLow = color(surfaceContainerLow),
                surfaceContainer = color(surfaceContainer),
                surfaceContainerHigh = color(surfaceContainerHigh),
                surfaceContainerHighest = color(surfaceContainerHighest),
                primaryText = themedText(color(primaryText), backdrop, color(accent), 4.5, 0.10f, light),
                // 每个主题的正文/说明灰都在预设里写死；这里统一按「叠在页面底色上的对比度」
                // 再校正一次，避免某些主题下小字提醒发灰看不清。
                secondaryText = themedText(color(secondaryText), backdrop, color(accent), 4.5, 0.16f, light),
                // tertiaryText 也要达到 4.5:1：它同时承载字段说明、次要状态等小字。
                tertiaryText = themedText(color(tertiaryText), backdrop, color(accent), 4.5, 0.12f, light),
                // 语义状态色不再在六个主题里共用同一支绿/蓝/橙：色相只向主题 accent 微调，
                // 饱和度跟随主题彩度、明度按深浅色定档，再按最难背景做 4.5:1 兜底。
                accent = themedAccent,
                accentSecondary = adaptTone(color(accentSecondary), backdrop, light),
                success = themedStatus(color(success), backdrop, themedAccent, 4.5, 0.14f, light),
                // 警告/错误保留色相身份：琥珀和红被主题拉成黄或橙红时，会和错误/提醒语义打架。
                warning = themedStatus(color(warning), backdrop, themedAccent, 4.5, 0.06f, light),
                error = themedStatus(color(error), backdrop, themedAccent, 4.5, 0.06f, light),
                notice = themedStatus(color(notice), backdrop, themedAccent, 4.5, 0.10f, light),
                outline = color(outline),
                divider = color(divider),
                widgetSurface = color(widgetSurface),
                widgetOverlay = color(widgetOverlay),
                hairline = color(hairline),
                cardBorder = color(cardBorder),
                widgetBorder = color(widgetBorder),
                scrim = color(scrim),
            )
        }

        val fixedBackdrops = listOf(
            color(backgroundTop), color(backgroundBottom), color(surface), color(surfaceRaised),
            color(surfaceContainerLowest), color(surfaceContainerLow), color(surfaceContainer),
            color(surfaceContainerHigh), color(surfaceContainerHighest), color(widgetSurface),
        )
        var backdrop = hardestBackground(fixedBackdrops, light)
        repeat(12) {
            val candidate = build(backdrop)
            val next = hardestBackground(candidate.contentBackgrounds, light)
            if (next == backdrop) return candidate
            backdrop = next
        }
        return build(backdrop)
    }

    /** 浅色主题的暗字怕暗底（取最暗），深色主题的亮字怕亮底（取最亮）。 */
    private fun hardestBackground(colors: List<Color>, light: Boolean): Color =
        if (light) colors.minByOrNull { luminance(it) }!! else colors.maxByOrNull { luminance(it) }!!

    val DeepBlue = palette(
        ThemeMode.DARK,
        0xFF101218, 0xFF0C0D12, 0xFF161822, 0xFF212331,
        0xFF12141C, 0xFF1B1D28, 0xFF1F212E, 0xFF272A3A,
        0xFF2F3346, 0xFFF1F2F3, 0xFFC6C8D2, 0xFF9FA3B7,
        0xFF7E9BFC, 0xFFD0D8F0, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF454B68, 0xFF2D3143,
        0xFF161822, 0xFF7E9BFC, 0xFFBCBFD2, 0xFF454B68,
        0xFF454B68, 0xFF000000,
    )
    val DeepBlueLight = palette(
        ThemeMode.LIGHT,
        0xFFF0F1F5, 0xFFE0E2EB, 0xFFF6F6F9, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFF0F1F5, 0xFFEAEBF1, 0xFFDADCE7,
        0xFFCED1DE, 0xFF2D2F39, 0xFF4E515F, 0xFF5E6378,
        0xFF274ECE, 0xFFEAEDF5, 0xFF2D8F62, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F88BD, 0xFFA9AEC6, 0xFFD4D7E2,
        0xFFF6F6F9, 0xFF274ECE, 0xFFFFFFFF, 0xFFB6BACE,
        0xFFA3A8C2, 0xFF000000,
    )
    val AmoledBlack = palette(
        ThemeMode.DARK,
        0xFF131415, 0xFF0F0F10, 0xFF1B1C1D, 0xFF27282B,
        0xFF161718, 0xFF1F2123, 0xFF242628, 0xFF2E3033,
        0xFF383A3E, 0xFFF1F2F3, 0xFFC6CAD2, 0xFF9FA7B7,
        0xFFB9BDC3, 0xFFE3E5E8, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF52555B, 0xFF35373B,
        0xFF1B1C1D, 0xFFB9BDC3, 0xFFC4C6CA, 0xFF52555B,
        0xFF52555B, 0xFF000000,
    )
    val AmoledBlackLight = palette(
        ThemeMode.LIGHT,
        0xFFF2F2F3, 0xFFE4E5E7, 0xFFF7F7F8, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFF2F2F3, 0xFFECEDEE, 0xFFDFE0E2,
        0xFFD4D6D8, 0xFF2D3139, 0xFF4E545F, 0xFF5E6778,
        0xFF4F5359, 0xFFE8E9EB, 0xFF2F9364, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F8BC1, 0xFFB4B6BB, 0xFFDADBDD,
        0xFFF7F7F8, 0xFF4F5359, 0xFFFFFFFF, 0xFFBFC1C5,
        0xFFAFB1B6, 0xFF000000,
    )
    val WarmSand = palette(
        ThemeMode.DARK,
        0xFF161513, 0xFF10100E, 0xFF1E1D1A, 0xFF2C2A26,
        0xFF191715, 0xFF23221F, 0xFF292724, 0xFF34322D,
        0xFF3F3C37, 0xFFF3F3F1, 0xFFD2CEC6, 0xFFB7AF9F,
        0xFFF4D185, 0xFFEFE6D2, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF5D5951, 0xFF3C3934,
        0xFF1E1D1A, 0xFFF4D185, 0xFFCBC8C3, 0xFF5D5951,
        0xFF5D5951, 0xFF000000,
    )
    val WarmSandLight = palette(
        ThemeMode.LIGHT,
        0xFFF3F3F1, 0xFFE7E6E4, 0xFFF8F8F7, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFF3F3F1, 0xFFEEEEEC, 0xFFE3E1DE,
        0xFFD9D7D3, 0xFF39352D, 0xFF5F5A4E, 0xFF6D6555,
        0xFF7F611F, 0xFFF4F1EB, 0xFF2F9364, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F8BC1, 0xFFBDB9B3, 0xFFDEDCD9,
        0xFFF8F8F7, 0xFF7F611F, 0xFFFFFFFF, 0xFFC6C3BE,
        0xFFB8B4AD, 0xFF000000,
    )
    val OceanBlue = palette(
        ThemeMode.DARK,
        0xFF101619, 0xFF0C1013, 0xFF161E22, 0xFF202C32,
        0xFF12191C, 0xFF1A2428, 0xFF1E292F, 0xFF26343B,
        0xFF2E3F48, 0xFFF1F3F3, 0xFFC6CED2, 0xFF9FAFB7,
        0xFF82D2F7, 0xFFD2E6EF, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF445D6A, 0xFF2C3C44,
        0xFF161E22, 0xFF82D2F7, 0xFFBBCBD3, 0xFF445D6A,
        0xFF445D6A, 0xFF000000,
    )
    val OceanBlueLight = palette(
        ThemeMode.LIGHT,
        0xFFEFF3F5, 0xFFE0E7EB, 0xFFF6F8F9, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFEFF3F5, 0xFFE9EEF1, 0xFFDAE3E7,
        0xFFCDD9DF, 0xFF2D3539, 0xFF4E5A5F, 0xFF58676F,
        0xFF216E92, 0xFFEBF1F5, 0xFF2F9364, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F8BC1, 0xFFA8BDC7, 0xFFD3DEE3,
        0xFFF6F8F9, 0xFF216E92, 0xFFFFFFFF, 0xFFB4C6CF,
        0xFFA2B8C3, 0xFF000000,
    )
    val Iris = palette(
        ThemeMode.DARK,
        0xFF141118, 0xFF0F0D12, 0xFF1C1721, 0xFF292130,
        0xFF17131B, 0xFF211B27, 0xFF261F2D, 0xFF302839,
        0xFF3B3045, 0xFFF2F1F3, 0xFFCCC6D2, 0xFFAB9FB7,
        0xFFAC7EFC, 0xFFDCD0F0, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF574766, 0xFF382E42,
        0xFF1C1721, 0xFFAC7EFC, 0xFFC7BDD1, 0xFF574766,
        0xFF574766, 0xFF000000,
    )
    val IrisLight = palette(
        ThemeMode.LIGHT,
        0xFFF2F0F5, 0xFFE6E1EA, 0xFFF7F6F9, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFF2F0F5, 0xFFEDEAF0, 0xFFE0DBE6,
        0xFFD6CFDE, 0xFF332D39, 0xFF574E5F, 0xFF6E607B,
        0xFF6427CE, 0xFFEEEAF5, 0xFF2D8F62, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F88BD, 0xFFB8ABC4, 0xFFDBD5E2,
        0xFFF7F6F9, 0xFF6427CE, 0xFFFFFFFF, 0xFFC2B7CD,
        0xFFB2A5C0, 0xFF000000,
    )
    val Clay = palette(
        ThemeMode.DARK,
        0xFF181311, 0xFF120E0D, 0xFF211A18, 0xFF2F2622,
        0xFF1B1513, 0xFF261E1C, 0xFF2C2320, 0xFF382D29,
        0xFF443631, 0xFFF3F2F1, 0xFFD2C9C6, 0xFFB7A59F,
        0xFFF3A086, 0xFFEED9D3, 0xFF83D8B0, 0xFFF6C879,
        0xFFF68B84, 0xFF8DCDEC, 0xFF655049, 0xFF41342F,
        0xFF211A18, 0xFFF3A086, 0xFFD0C2BE, 0xFF655049,
        0xFF655049, 0xFF000000,
    )
    val ClayLight = palette(
        ThemeMode.LIGHT,
        0xFFF4F1F0, 0xFFEAE3E1, 0xFFF9F7F6, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFF4F1F0, 0xFFF0ECEA, 0xFFE5DEDC,
        0xFFDDD3D0, 0xFF39302D, 0xFF5F524E, 0xFF75625C,
        0xFFA6482B, 0xFFF4EDEB, 0xFF2F9364, 0xFFB1740B,
        0xFFDA1E10, 0xFF1F8BC1, 0xFFC3B2AC, 0xFFE1D8D6,
        0xFFF9F7F6, 0xFFA6482B, 0xFFFFFFFF, 0xFFCCBDB8,
        0xFFBFACA6, 0xFF000000,
    )

    val presets = listOf(
        AppearancePreset(AMOLED_BLACK, R.string.str_0769, AmoledBlack, AmoledBlackLight),
        AppearancePreset(WARM_SAND, R.string.str_0770, WarmSand, WarmSandLight),
        AppearancePreset(DEEP_BLUE, R.string.str_0771, DeepBlue, DeepBlueLight),
        AppearancePreset(OCEAN_BLUE, R.string.str_0772, OceanBlue, OceanBlueLight),
        AppearancePreset(IRIS, R.string.str_0773, Iris, IrisLight),
        AppearancePreset(CLAY, R.string.str_0774, Clay, ClayLight),
    )

    fun find(id: String): AppearancePreset = presets.firstOrNull { it.id == id } ?: presets.first()

    fun resolve(settings: AppearanceSettings, mode: ThemeMode = ThemeMode.DARK): SemanticPalette =
        find(settings.themePreset).palette(mode)

    fun solidColor(settings: AppearanceSettings, mode: ThemeMode = ThemeMode.DARK): Color {
        val palette = resolve(settings, mode)
        val requested = settings.solidColor?.let(::Color) ?: return palette.backgroundBottom
        return solidColor(requested, palette)
    }

    fun solidColor(requested: Color, palette: SemanticPalette): Color {
        var adjusted = requested
        repeat(24) {
            if (contrastRatio(palette.primaryText, adjusted) >= 4.5 && contrastRatio(
                    palette.secondaryText,
                    adjusted,
                ) >= 3.0
            ) {
                return adjusted
            }
            adjusted = mix(adjusted, palette.backgroundBottom, 0.06f)
        }
        return palette.backgroundBottom
    }

    /**
     * 语义色明度归一：深色主题提亮、浅色主题压深，保留原色相与饱和度，
     * 让绿/蓝/橙在任意主题下都有接近的视觉强度；明度归一后仍不达 3:1 时再兜底校正。
     */
    fun adaptTone(
        foreground: Color,
        background: Color,
        light: Boolean = luminance(background) >= 0.18,
    ): Color {
        // 纯 Kotlin 实现，不经过 android.graphics.ColorUtils：主题调色板在 JVM 单测里也会被加载，
        // 而 android.graphics.Color 在本地单测中未实现（not mocked）。
        val (hue, saturation, _) = rgbToHsl(foreground)
        // 明暗方向由主题模式决定，而不是由“最难背景”的明度猜：深色主题的派生容器
        // 可能亮到 0.18 以上，但文字仍必须向白色提亮。
        val lightness = if (light) 0.42f else 0.74f
        val normalized = Color.hsl(hue, saturation, lightness)
        // 正文类语义色按 4.5:1 兜底：主题测试要求强调色可当小字使用，
        // 3:1 只适合图标/图形，不满足这里的验收标准。
        return if (contrastRatio(normalized, background) >= 4.5) {
            normalized
        } else {
            ensureContrast(normalized, background, 4.5, lighten = !light)
        }
    }

    /**
     * 按主题生成文字色：色相向 [accent] 偏移 [tint]（走最短弧），
     * 保留原明度层级，再对 [surface] 做 [minimum] 对比度兜底。
     * 各主题的 surface/accent 不同，得到的正文色也就各不相同。
     */
    fun themedText(
        base: Color,
        surface: Color,
        accent: Color,
        minimum: Double,
        tint: Float,
        light: Boolean = luminance(surface) >= 0.18,
    ): Color {
        val (baseHue, baseSaturation, baseLightness) = rgbToHsl(base)
        val (accentHue, accentSaturation, _) = rgbToHsl(accent)
        val hue = mixHue(baseHue, accentHue, tint)
        val saturation = (baseSaturation + accentSaturation * tint * 0.5f).coerceIn(0f, 1f)
        val tinted = Color.hsl(hue, saturation, baseLightness).copy(alpha = base.alpha)
        return ensureContrast(tinted, surface, minimum, lighten = !light)
    }

    /**
     * 语义状态色（成功/提醒/警告/错误）按主题再设计。
     *
     * 参考 Radix Colors / Material 3 的语义色阶做法：色相是语义的身份（绿=成功、琥珀=提醒、
     * 红=错误、蓝=通知），所以只允许 [tint] 的小比例偏移来跟主题和谐，不做大幅混色——
     * 之前 40% 的混色会把“成功绿”拉成“主题蓝绿”甚至“紫绿”，语义就丢了。
     * 明度与彩度按深浅色分别定档：深色主题取高明度、较高彩度（鲜艳但不刺眼），
     * 浅色主题取深一档的实色（在浅底上看起来沉稳），最后按 [surface] 做 [minimum] 对比度兜底。
     * 主题自身的彩度仍会影响结果，石墨这类弱彩主题会得到更灰一档的状态色，避免全站同一支绿。
     */
    fun themedStatus(
        base: Color,
        surface: Color,
        accent: Color,
        minimum: Double,
        tint: Float,
        light: Boolean = luminance(surface) >= 0.18,
    ): Color {
        val (baseHue, _, _) = rgbToHsl(base)
        val (accentHue, accentSaturation, _) = rgbToHsl(accent)
        val hue = mixHue(baseHue, accentHue, tint)
        val themeChroma = accentSaturation.coerceIn(0f, 1f)
        val dark = !light
        val saturation = if (dark) {
            0.60f + 0.25f * themeChroma
        } else {
            0.52f + 0.22f * themeChroma
        }.coerceIn(0.45f, 0.88f)
        val lightness = if (dark) 0.70f else 0.385f
        val candidate = Color.hsl(hue, saturation, lightness).copy(alpha = base.alpha)
        return if (contrastRatio(candidate, surface) >= minimum) {
            candidate
        } else {
            ensureContrast(candidate, surface, minimum, lighten = dark)
        }
    }

    /** 色相环上从 [from] 向 [to] 走最短弧，走 [fraction] 比例。 */
    fun mixHue(from: Float, to: Float, fraction: Float): Float {
        val delta = ((to - from + 540f) % 360f) - 180f
        return (from + delta * fraction + 360f) % 360f
    }

    /** 强调色上的文字：先按对比度选黑/白，再向强调色偏一点，避免所有主题都用纯黑/纯白。 */
    fun onAccent(background: Color): Color {
        val base = readableForeground(background)
        val tinted = mix(base, background, 0.12f)
        // 强调色明暗并不跟主题模式同名（深色主题 accent 偏亮要用黑字），
        // 所以推进方向取“最终字色是白还是黑”，而不是背景亮度阈值。
        return ensureContrast(tinted, background, 4.5, lighten = base == Color.White)
    }

    private fun rgbToHsl(color: Color): Triple<Float, Float, Float> {
        val red = color.red
        val green = color.green
        val blue = color.blue
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        val lightness = (max + min) / 2f
        val delta = max - min
        if (delta == 0f) return Triple(0f, 0f, lightness)
        val saturation = (delta / (1f - abs(2f * lightness - 1f))).coerceIn(0f, 1f)
        val hue = when (max) {
            red -> 60f * (((green - blue) / delta) % 6f)
            green -> 60f * (((blue - red) / delta) + 2f)
            else -> 60f * (((red - green) / delta) + 4f)
        }
        return Triple((hue + 360f) % 360f, saturation, lightness)
    }

    fun ensureContrast(
        foreground: Color,
        background: Color,
        minimum: Double,
        lighten: Boolean = luminance(background) < 0.18,
    ): Color {
        // 保持色相与饱和度：整体提亮或压暗，而不是往黑/白里混色（混色会让绿色发灰）。
        var factor = 1f
        repeat(60) {
            factor *= if (lighten) 1.05f else 0.95f
            val candidate = scaleRgb(foreground, factor)
            if (contrastRatio(candidate, background) >= minimum) return candidate
        }
        return if (contrastRatio(Color.White, background) >= minimum) Color.White else Color.Black
    }

    private fun scaleRgb(color: Color, factor: Float): Color = Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha,
    )

    private fun paletteTextColor(background: Color): Color =
        if (luminance(background) < 0.18) Color.White else Color.Black

    fun readableForeground(background: Color): Color =
        if (contrastRatio(Color.Black, background) >= contrastRatio(Color.White, background)) {
            Color.Black
        } else {
            Color.White
        }

    fun contrastRatio(first: Color, second: Color): Double {
        val bright = max(luminance(first), luminance(second))
        val dark = min(luminance(first), luminance(second))
        return (bright + 0.05) / (dark + 0.05)
    }


    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double = value.toDouble().let {
            if (it <= 0.04045) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}

val LocalAppearancePalette = compositionLocalOf { AppearancePalettes.AmoledBlack }
val LocalAppearanceSettings = compositionLocalOf { AppearanceSettings() }

@Composable
fun animatedAppearancePalette(target: SemanticPalette): SemanticPalette {
    @Composable
    fun animate(value: Color, label: String): Color {
        val animated by animateColorAsState(
            targetValue = value,
            animationSpec = tween(durationMillis = 220),
            label = label,
        )
        return animated
    }
    return SemanticPalette(
        mode = target.mode,
        backgroundTop = animate(target.backgroundTop, "backgroundTop"),
        backgroundBottom = animate(target.backgroundBottom, "backgroundBottom"),
        surface = animate(target.surface, "surface"),
        surfaceRaised = animate(target.surfaceRaised, "surfaceRaised"),
        surfaceContainerLowest = animate(target.surfaceContainerLowest, "surfaceContainerLowest"),
        surfaceContainerLow = animate(target.surfaceContainerLow, "surfaceContainerLow"),
        surfaceContainer = animate(target.surfaceContainer, "surfaceContainer"),
        surfaceContainerHigh = animate(target.surfaceContainerHigh, "surfaceContainerHigh"),
        surfaceContainerHighest = animate(target.surfaceContainerHighest, "surfaceContainerHighest"),
        primaryText = animate(target.primaryText, "primaryText"),
        secondaryText = animate(target.secondaryText, "secondaryText"),
        tertiaryText = animate(target.tertiaryText, "tertiaryText"),
        accent = animate(target.accent, "accent"),
        accentSecondary = animate(target.accentSecondary, "accentSecondary"),
        success = animate(target.success, "success"),
        warning = animate(target.warning, "warning"),
        error = animate(target.error, "error"),
        notice = animate(target.notice, "notice"),
        outline = animate(target.outline, "outline"),
        divider = animate(target.divider, "divider"),
        widgetSurface = animate(target.widgetSurface, "widgetSurface"),
        widgetOverlay = animate(target.widgetOverlay, "widgetOverlay"),
        hairline = animate(target.hairline, "hairline"),
        cardBorder = animate(target.cardBorder, "cardBorder"),
        widgetBorder = animate(target.widgetBorder, "widgetBorder"),
        scrim = animate(target.scrim, "scrim"),
    )
}

@Composable
@ReadOnlyComposable
fun currentAppearancePalette(): SemanticPalette = LocalAppearancePalette.current
