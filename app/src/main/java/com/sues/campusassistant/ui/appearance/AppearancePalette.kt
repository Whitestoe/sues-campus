package com.sues.campusassistant.ui.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

private fun mix(first: Color, second: Color, amount: Float): Color = Color(
    red = first.red + (second.red - first.red) * amount,
    green = first.green + (second.green - first.green) * amount,
    blue = first.blue + (second.blue - first.blue) * amount,
    alpha = first.alpha + (second.alpha - first.alpha) * amount,
)

@Immutable
data class SemanticPalette(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val accentSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val outline: Color,
    val divider: Color,
    val widgetSurface: Color,
    val widgetOverlay: Color,
) {
    val onAccent: Color get() = AppearancePalettes.readableForeground(accent)
    val surfaceVariant: Color get() = mix(surfaceRaised, accent, 0.10f)
    val cardAlt: Color get() = mix(surface, backgroundBottom, 0.45f)
    val primaryDim: Color get() = mix(accent, surface, 0.25f)
    val primaryContainer: Color get() = mix(surface, accent, 0.22f)
    val secondaryContainer: Color get() = mix(surface, accentSecondary, 0.20f)
    val mutedText: Color get() = mix(primaryText, secondaryText, 0.35f)
    val navItem: Color get() = mix(surface, backgroundBottom, 0.30f)
    val navActive: Color get() = primaryContainer
    val navInactive: Color get() = secondaryText
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(
            0f to backgroundTop,
            0.45f to mix(backgroundTop, backgroundBottom, 0.40f),
            1f to backgroundBottom,
        )
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(surfaceRaised, surface))
}

data class AppearancePreset(val id: String, val label: String, val palette: SemanticPalette)

object AppearancePalettes {
    const val DEEP_BLUE = "deep_blue"
    const val AMOLED_BLACK = "amoled_black"
    const val WARM_SAND = "warm_sand"
    const val OCEAN_BLUE = "ocean_blue"
    const val IRIS = "iris"
    const val CLAY = "clay"

    val DeepBlue = SemanticPalette(
        backgroundTop = Color(0xFF11131F), backgroundBottom = Color(0xFF0D0F18),
        surface = Color(0xFF141726), surfaceRaised = Color(0xFF1D2440),
        primaryText = Color(0xFFEDEFF4), secondaryText = Color(0xFFB8BFD0),
        tertiaryText = Color(0xFF8E97AA), accent = Color(0xFF9EB1FF),
        accentSecondary = Color(0xFFD6E1FF), success = Color(0xFF6FD3A6),
        warning = Color(0xFFFFC978), error = Color(0xFFFF9592),
        outline = Color(0xFF333C58), divider = Color(0xFF242A3A),
        widgetSurface = Color(0xFF141726), widgetOverlay = Color(0x339EB1FF),
    )
    val AmoledBlack = SemanticPalette(
        backgroundTop = Color(0xFF111113), backgroundBottom = Color(0xFF0C0C0E),
        surface = Color(0xFF18191B), surfaceRaised = Color(0xFF272A2D),
        primaryText = Color(0xFFEDEEF0), secondaryText = Color(0xFFB0B4BA),
        tertiaryText = Color(0xFF858A92), accent = Color(0xFF8AB4F8),
        accentSecondary = Color(0xFFC7D6F5), success = Color(0xFF72D6A3),
        warning = Color(0xFFF1C56A), error = Color(0xFFFF8F8C),
        outline = Color(0xFF3F444B), divider = Color(0xFF2B2E33),
        widgetSurface = Color(0xFF18191B), widgetOverlay = Color(0x308AB4F8),
    )
    val WarmSand = SemanticPalette(
        backgroundTop = Color(0xFF191918), backgroundBottom = Color(0xFF121211),
        surface = Color(0xFF222221), surfaceRaised = Color(0xFF31312E),
        primaryText = Color(0xFFEEEEEC), secondaryText = Color(0xFFBAB8B2),
        tertiaryText = Color(0xFF8F8B83), accent = Color(0xFFF4C56B),
        accentSecondary = Color(0xFFE5D6B6), success = Color(0xFF85D0A1),
        warning = Color(0xFFF5CE73), error = Color(0xFFFF9A8F),
        outline = Color(0xFF494844), divider = Color(0xFF34332F),
        widgetSurface = Color(0xFF222221), widgetOverlay = Color(0x30F4C56B),
    )
    val OceanBlue = SemanticPalette(
        backgroundTop = Color(0xFF111C24), backgroundBottom = Color(0xFF0B1319),
        surface = Color(0xFF111C24), surfaceRaised = Color(0xFF1A2B37),
        primaryText = Color(0xFFEDF5F8), secondaryText = Color(0xFFB7CBD5),
        tertiaryText = Color(0xFF88A0AD), accent = Color(0xFF7DD3FC),
        accentSecondary = Color(0xFFC5EEFF), success = Color(0xFF6ED6AB),
        warning = Color(0xFFF4CA72), error = Color(0xFFFF9592),
        outline = Color(0xFF304958), divider = Color(0xFF223843),
        widgetSurface = Color(0xFF111C24), widgetOverlay = Color(0x327DD3FC),
    )
    val Iris = SemanticPalette(
        backgroundTop = Color(0xFF1A1723), backgroundBottom = Color(0xFF121019),
        surface = Color(0xFF1A1723), surfaceRaised = Color(0xFF272238),
        primaryText = Color(0xFFF3F0FA), secondaryText = Color(0xFFC7BEDB),
        tertiaryText = Color(0xFF9A8FB2), accent = Color(0xFFC9B8FF),
        accentSecondary = Color(0xFFE5DCFF), success = Color(0xFF78D5A8),
        warning = Color(0xFFF3C96F), error = Color(0xFFFF9592),
        outline = Color(0xFF423956), divider = Color(0xFF302941),
        widgetSurface = Color(0xFF1A1723), widgetOverlay = Color(0x32C9B8FF),
    )
    val Clay = SemanticPalette(
        backgroundTop = Color(0xFF241B1A), backgroundBottom = Color(0xFF17110F),
        surface = Color(0xFF241B1A), surfaceRaised = Color(0xFF332624),
        primaryText = Color(0xFFFAF1EE), secondaryText = Color(0xFFD8BDB7),
        tertiaryText = Color(0xFFAC918A), accent = Color(0xFFF2B8A8),
        accentSecondary = Color(0xFFF5D6CD), success = Color(0xFF82D2A0),
        warning = Color(0xFFF1C66B), error = Color(0xFFFF7F7F),
        outline = Color(0xFF58433F), divider = Color(0xFF41312E),
        widgetSurface = Color(0xFF241B1A), widgetOverlay = Color(0x32F2B8A8),
    )

    val presets = listOf(
        AppearancePreset(AMOLED_BLACK, "石墨", AmoledBlack),
        AppearancePreset(WARM_SAND, "暖沙", WarmSand),
        AppearancePreset(DEEP_BLUE, "靛蓝", DeepBlue),
        AppearancePreset(OCEAN_BLUE, "雾蓝", OceanBlue),
        AppearancePreset(IRIS, "鸢尾", Iris),
        AppearancePreset(CLAY, "陶土", Clay),
    )

    fun find(id: String): AppearancePreset = presets.firstOrNull { it.id == id } ?: presets.first()

    fun resolve(settings: AppearanceSettings): SemanticPalette {
        return find(settings.themePreset).palette
    }

    fun solidColor(settings: AppearanceSettings): Color {
        val palette = resolve(settings)
        val requested = settings.solidColor?.let(::Color) ?: return palette.backgroundBottom
        return solidColor(requested, palette)
    }

    fun solidColor(requested: Color, palette: SemanticPalette): Color {
        var adjusted = requested
        repeat(24) {
            if (
                contrastRatio(palette.primaryText, adjusted) >= 4.5 &&
                contrastRatio(palette.secondaryText, adjusted) >= 3.0
            ) {
                return adjusted
            }
            adjusted = mix(adjusted, Color.Black, 0.06f)
        }
        return palette.backgroundBottom
    }

    fun ensureContrast(foreground: Color, background: Color, minimum: Double): Color {
        if (contrastRatio(foreground, background) >= minimum) return foreground
        var adjusted = foreground
        repeat(24) {
            adjusted = mix(adjusted, Color.White, 0.06f)
            if (contrastRatio(adjusted, background) >= minimum) return adjusted
        }
        return if (contrastRatio(Color.White, background) >= minimum) Color.White else Color.Black
    }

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
        backgroundTop = animate(target.backgroundTop, "backgroundTop"),
        backgroundBottom = animate(target.backgroundBottom, "backgroundBottom"),
        surface = animate(target.surface, "surface"),
        surfaceRaised = animate(target.surfaceRaised, "surfaceRaised"),
        primaryText = animate(target.primaryText, "primaryText"),
        secondaryText = animate(target.secondaryText, "secondaryText"),
        tertiaryText = animate(target.tertiaryText, "tertiaryText"),
        accent = animate(target.accent, "accent"),
        accentSecondary = animate(target.accentSecondary, "accentSecondary"),
        success = animate(target.success, "success"),
        warning = animate(target.warning, "warning"),
        error = animate(target.error, "error"),
        outline = animate(target.outline, "outline"),
        divider = animate(target.divider, "divider"),
        widgetSurface = animate(target.widgetSurface, "widgetSurface"),
        widgetOverlay = animate(target.widgetOverlay, "widgetOverlay"),
    )
}

@Composable
@ReadOnlyComposable
fun currentAppearancePalette(): SemanticPalette = LocalAppearancePalette.current
