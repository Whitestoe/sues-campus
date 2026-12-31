import Foundation

/// iOS port of the colour maths in Android `AppearancePalette.kt`.
///
/// The functions mirror `mix`, `mixHue`, `rgbToHsl`, `ensureContrast`,
/// `adaptTone`, `themedText`, `themedStatus` and `onAccent` in
/// `app/src/main/java/com/sues/campusassistant/ui/appearance/AppearancePalette.kt`.
/// Android works on Float colour channels and Double luminance/contrast; doing the
/// same steps in Double here keeps every 8-bit result within the 1/255 tolerance.
/// This file deliberately imports only Foundation so parity tests need no UIKit.
struct RGBColor: Equatable {
    var red: Double
    var green: Double
    var blue: Double
    var alpha: Double

    init(red: Double, green: Double, blue: Double, alpha: Double = 1) {
        self.red = red
        self.green = green
        self.blue = blue
        self.alpha = alpha
    }

    init?(hex: String) {
        var text = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.hasPrefix("#") { text.removeFirst() }
        guard text.count == 6 || text.count == 8,
              let value = UInt64(text, radix: 16) else { return nil }
        alpha = 1
        if text.count == 6 {
            red = Double((value >> 16) & 0xFF) / 255
            green = Double((value >> 8) & 0xFF) / 255
            blue = Double(value & 0xFF) / 255
        } else {
            alpha = Double((value >> 24) & 0xFF) / 255
            red = Double((value >> 16) & 0xFF) / 255
            green = Double((value >> 8) & 0xFF) / 255
            blue = Double(value & 0xFF) / 255
        }
    }

    func mixed(with other: RGBColor, amount: Double) -> RGBColor {
        ColorDerivation.mix(self, other, amount: amount)
    }

    func contrast(with other: RGBColor) -> Double {
        ColorDerivation.contrastRatio(self, other)
    }
}

enum ColorDerivation {
    private static let black = RGBColor(red: 0, green: 0, blue: 0)
    private static let white = RGBColor(red: 1, green: 1, blue: 1)

    /// Android `mix(first, second, amount)`: per-channel linear interpolation.
    static func mix(_ first: RGBColor, _ second: RGBColor, amount: Double) -> RGBColor {
        RGBColor(
            red: first.red + (second.red - first.red) * amount,
            green: first.green + (second.green - first.green) * amount,
            blue: first.blue + (second.blue - first.blue) * amount,
            alpha: first.alpha + (second.alpha - first.alpha) * amount
        )
    }

    /// Android `mixHue`: interpolate along the shortest arc of the hue wheel.
    static func mixHue(from: Double, to: Double, fraction: Double) -> Double {
        let delta = ((to - from + 540).truncatingRemainder(dividingBy: 360)) - 180
        return (from + delta * fraction + 360).truncatingRemainder(dividingBy: 360)
    }

    /// Android `rgbToHsl` (AppearancePalette.kt L437-453).
    static func rgbToHsl(_ color: RGBColor) -> (hue: Double, saturation: Double, lightness: Double) {
        let maximum = max(color.red, color.green, color.blue)
        let minimum = min(color.red, color.green, color.blue)
        let lightness = (maximum + minimum) / 2
        let delta = maximum - minimum
        guard delta != 0 else { return (0, 0, lightness) }
        let saturation = min(max(delta / (1 - abs(2 * lightness - 1)), 0), 1)
        let hue: Double
        if maximum == color.red {
            hue = 60 * (((color.green - color.blue) / delta).truncatingRemainder(dividingBy: 6))
        } else if maximum == color.green {
            hue = 60 * (((color.blue - color.red) / delta) + 2)
        } else {
            hue = 60 * (((color.red - color.green) / delta) + 4)
        }
        return ((hue + 360).truncatingRemainder(dividingBy: 360), saturation, lightness)
    }

    /// Android `Color.hsl(...)` / `hslToRgb`: HSL to sRGB with channels kept in 0...1.
    static func hslToRgb(
        hue: Double,
        saturation: Double,
        lightness: Double,
        alpha: Double = 1
    ) -> RGBColor {
        let normalizedHue = ((hue.truncatingRemainder(dividingBy: 360)) + 360)
            .truncatingRemainder(dividingBy: 360)
        let chroma = (1 - abs(2 * lightness - 1)) * saturation
        let x = chroma * (1 - abs((normalizedHue / 60).truncatingRemainder(dividingBy: 2) - 1))
        let match = lightness - chroma / 2
        let red: Double
        let green: Double
        let blue: Double
        if normalizedHue < 60 {
            red = chroma
            green = x
            blue = 0
        } else if normalizedHue < 120 {
            red = x
            green = chroma
            blue = 0
        } else if normalizedHue < 180 {
            red = 0
            green = chroma
            blue = x
        } else if normalizedHue < 240 {
            red = 0
            green = x
            blue = chroma
        } else if normalizedHue < 300 {
            red = x
            green = 0
            blue = chroma
        } else {
            red = chroma
            green = 0
            blue = x
        }
        return RGBColor(
            red: clamp01(red + match),
            green: clamp01(green + match),
            blue: clamp01(blue + match),
            alpha: alpha
        )
    }

    /// Android `luminance` (L491-497): WCAG relative luminance.
    static func luminance(_ color: RGBColor) -> Double {
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    /// Android `contrastRatio` (L484-488).
    static func contrastRatio(_ first: RGBColor, _ second: RGBColor) -> Double {
        let firstLuminance = luminance(first)
        let secondLuminance = luminance(second)
        let bright = max(firstLuminance, secondLuminance)
        let dark = min(firstLuminance, secondLuminance)
        return (bright + 0.05) / (dark + 0.05)
    }

    /// Android `readableForeground` (L477-482): black or white, whichever contrasts more.
    static func readableForeground(_ background: RGBColor) -> RGBColor {
        contrastRatio(black, background) >= contrastRatio(white, background) ? black : white
    }

    /// Android `scaleRgb` (L467-472): multiply channels and clamp, keeping alpha.
    static func scaleRgb(_ color: RGBColor, factor: Double) -> RGBColor {
        RGBColor(
            red: clamp01(color.red * factor),
            green: clamp01(color.green * factor),
            blue: clamp01(color.blue * factor),
            alpha: color.alpha
        )
    }

    /// Android `ensureContrast` (L455-465). Each step scales all channels by 1.05
    /// (lighten) or 0.95 (darken) until `minimum` is met, then falls back to
    /// pure white/black when reachable.
    static func ensureContrast(
        foreground: RGBColor,
        background: RGBColor,
        minimum: Double,
        lighten explicitLighten: Bool? = nil
    ) -> RGBColor {
        let lighten = explicitLighten ?? (luminance(background) < 0.18)
        var factor = 1.0
        for _ in 0..<60 {
            factor *= lighten ? 1.05 : 0.95
            let candidate = scaleRgb(foreground, factor: factor)
            if contrastRatio(candidate, background) >= minimum {
                return candidate
            }
        }
        return contrastRatio(white, background) >= minimum ? white : black
    }

    /// Android `adaptTone` (L353-366): normalise an accent to L=0.74 on dark
    /// surfaces or L=0.42 on light surfaces, then guarantee 4.5:1.
    static func adaptTone(
        foreground: RGBColor,
        background: RGBColor,
        light explicitLight: Bool? = nil
    ) -> RGBColor {
        let hsl = rgbToHsl(foreground)
        let light = explicitLight ?? (luminance(background) >= 0.18)
        let lightness = light ? 0.42 : 0.74
        let normalized = hslToRgb(hue: hsl.hue, saturation: hsl.saturation, lightness: lightness)
        if contrastRatio(normalized, background) >= 4.5 {
            return normalized
        }
        return ensureContrast(
            foreground: normalized,
            background: background,
            minimum: 4.5,
            lighten: !light
        )
    }

    /// Android `themedText` (L373-386): pull body text toward the accent hue,
    /// inherit accent saturation at half the tint amount, keep base lightness,
    /// then ensure the role's minimum contrast against the surface.
    static func themedText(
        base: RGBColor,
        surface: RGBColor,
        accent: RGBColor,
        minimum: Double,
        tint: Double,
        light explicitLight: Bool? = nil
    ) -> RGBColor {
        let light = explicitLight ?? (luminance(surface) >= 0.18)
        let baseHsl = rgbToHsl(base)
        let accentHsl = rgbToHsl(accent)
        let hue = mixHue(from: baseHsl.hue, to: accentHsl.hue, fraction: tint)
        let saturation = min(max(baseHsl.saturation + accentHsl.saturation * tint * 0.5, 0), 1)
        let tinted = hslToRgb(
            hue: hue,
            saturation: saturation,
            lightness: baseHsl.lightness,
            alpha: base.alpha
        )
        return ensureContrast(
            foreground: tinted,
            background: surface,
            minimum: minimum,
            lighten: !light
        )
    }

    /// Android `themedStatus` (L398-422): re-tint a status hue toward the accent
    /// and recompute its saturation/lightness from the surface polarity.
    static func themedStatus(
        base: RGBColor,
        surface: RGBColor,
        accent: RGBColor,
        minimum: Double,
        tint: Double,
        light explicitLight: Bool? = nil
    ) -> RGBColor {
        let light = explicitLight ?? (luminance(surface) >= 0.18)
        let baseHsl = rgbToHsl(base)
        let accentHsl = rgbToHsl(accent)
        let hue = mixHue(from: baseHsl.hue, to: accentHsl.hue, fraction: tint)
        let themeChroma = min(max(accentHsl.saturation, 0), 1)
        let dark = !light
        let saturation = dark
            ? 0.60 + 0.25 * themeChroma
            : 0.52 + 0.22 * themeChroma
        let clampedSaturation = min(max(saturation, 0.45), 0.88)
        let lightness = dark ? 0.70 : 0.385
        let candidate = hslToRgb(
            hue: hue,
            saturation: clampedSaturation,
            lightness: lightness,
            alpha: base.alpha
        )
        if contrastRatio(candidate, surface) >= minimum {
            return candidate
        }
        return ensureContrast(
            foreground: candidate,
            background: surface,
            minimum: minimum,
            lighten: dark
        )
    }

    /// Android `onAccent` (L431-435): start from readable black/white, pull it
    /// 12% toward the accent background, then guarantee 4.5:1 against that accent.
    static func onAccent(background: RGBColor) -> RGBColor {
        let base = readableForeground(background)
        let tinted = mix(base, background, amount: 0.12)
        return ensureContrast(
            foreground: tinted,
            background: background,
            minimum: 4.5,
            lighten: base == white
        )
    }

    private static func clamp01(_ value: Double) -> Double {
        min(max(value, 0), 1)
    }

    private static func linear(_ value: Double) -> Double {
        value <= 0.04045 ? value / 12.92 : pow((value + 0.055) / 1.055, 2.4)
    }
}
