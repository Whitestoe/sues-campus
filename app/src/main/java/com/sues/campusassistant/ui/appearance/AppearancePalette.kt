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
    val onAccent: Color get() = AppearancePalettes.readableForeground(accent)
    val surfaceVariant: Color get() = surfaceContainerHigh
    val cardAlt: Color get() = surfaceContainerLow
    val primaryDim: Color get() = mix(accent, surface, 0.25f)
    val primaryContainer: Color
        get() = if (mode == ThemeMode.LIGHT) {
            accentSecondary
        } else {
            mix(surface, accent, 0.22f)
        }
    val secondaryContainer: Color
        get() = if (mode == ThemeMode.LIGHT) {
            surfaceContainerHigh
        } else {
            mix(surface, accentSecondary, 0.20f)
        }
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
    val label: String,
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
    ): SemanticPalette = SemanticPalette(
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
        primaryText = color(primaryText),
        secondaryText = color(secondaryText),
        tertiaryText = color(tertiaryText),
        accent = color(accent),
        accentSecondary = color(accentSecondary),
        success = color(success),
        warning = color(warning),
        error = color(error),
        notice = color(notice),
        outline = color(outline),
        divider = color(divider),
        widgetSurface = color(widgetSurface),
        widgetOverlay = color(widgetOverlay),
        hairline = color(hairline),
        cardBorder = color(cardBorder),
        widgetBorder = color(widgetBorder),
        scrim = color(scrim),
    )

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
        AppearancePreset(AMOLED_BLACK, "石墨", AmoledBlack, AmoledBlackLight),
        AppearancePreset(WARM_SAND, "暖沙", WarmSand, WarmSandLight),
        AppearancePreset(DEEP_BLUE, "靛蓝", DeepBlue, DeepBlueLight),
        AppearancePreset(OCEAN_BLUE, "雾蓝", OceanBlue, OceanBlueLight),
        AppearancePreset(IRIS, "鸢尾", Iris, IrisLight),
        AppearancePreset(CLAY, "陶土", Clay, ClayLight),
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

    fun ensureContrast(foreground: Color, background: Color, minimum: Double): Color {
        if (contrastRatio(foreground, background) >= minimum) return foreground
        var adjusted = foreground
        repeat(24) {
            adjusted = mix(adjusted, paletteTextColor(background), 0.06f)
            if (contrastRatio(adjusted, background) >= minimum) return adjusted
        }
        return if (contrastRatio(Color.White, background) >= minimum) Color.White else Color.Black
    }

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
