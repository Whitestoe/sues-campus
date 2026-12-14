import XCTest
@testable import SUESCampus

/// Fixed Android parity vectors: each raw `palette(...)` input in
/// `AppearancePalettes` L193-312 is passed through the themed logic at
/// L153-181 of `AppearancePalette.kt`. The known Android results are covered
/// (dark success -> 72F3CD/83E2C3/75F096/74F1C4/72F3D7/75F08F, DeepBlueLight
/// accent -> 2244B4, WarmSandLight accent -> 8C6B22); the remaining expected
/// hexes were computed with the same formulas from the Android raw inputs.
/// Swift uses Double channels, so assertions allow one 8-bit channel step.
final class ThemeParityTests: XCTestCase {
    private static let channelTolerance = 1.0 / 255.0 + 1e-9

    private struct PaletteVector {
        let preset: ThemePreset
        let mode: ThemeMode
        let rawAccent: String
        let accent: String
        let accentSecondary: String
        let textPrimary: String
        let textSecondary: String
        let textTertiary: String
        let success: String
        let warning: String
        let danger: String
        let notice: String
        let onAccent: String
    }

    /// Six themes x dark/light, matching `AppearancePalettes.palette(mode)`.
    private static let vectors: [PaletteVector] = [
        PaletteVector(preset: .deepBlue, mode: .dark, rawAccent: "7E9BFC", accent: "7D9BFC", accentSecondary: "9AACDF", textPrimary: "FCFEFF", textSecondary: "CCCFE1", textTertiary: "A2A8C5", success: "72F3CD", warning: "F3AD72", danger: "F3727C", notice: "72C3F3", onAccent: "0E121D"),
        PaletteVector(preset: .graphite, mode: .dark, rawAccent: "B9BDC3", accent: "B8BCC2", accentSecondary: "B6BBC3", textPrimary: "FDFEFF", textSecondary: "D0D4DD", textTertiary: "A7AFC1", success: "83E2C3", warning: "E2D083", danger: "E2838B", notice: "83C0E2", onAccent: "151516"),
        PaletteVector(preset: .warmSand, mode: .dark, rawAccent: "F4D185", accent: "F4D185", accentSecondary: "DCC99D", textPrimary: "FFFFFC", textSecondary: "E0DACC", textTertiary: "C5B9A3", success: "75F096", warning: "F0C375", danger: "F08175", notice: "75E9F0", onAccent: "1C180F"),
        PaletteVector(preset: .oceanBlue, mode: .dark, rawAccent: "82D2F7", accent: "82D2F7", accentSecondary: "9DC9DC", textPrimary: "FCFFFF", textSecondary: "CCDAE0", textTertiary: "A2B9C5", success: "74F1C4", warning: "F1D774", danger: "F17481", notice: "74C8F1", onAccent: "0F181C"),
        PaletteVector(preset: .iris, mode: .dark, rawAccent: "AC7EFC", accent: "AC7DFC", accentSecondary: "B49ADF", textPrimary: "FEFCFF", textSecondary: "D6CCE1", textTertiary: "B3A2C5", success: "72F3D7", warning: "F3B272", danger: "F37278", notice: "72BBF3", onAccent: "140E1D"),
        PaletteVector(preset: .clay, mode: .dark, rawAccent: "F3A086", accent: "F3A086", accentSecondary: "DAAC9F", textPrimary: "FFFEFC", textSecondary: "E0D1CC", textTertiary: "C4ABA3", success: "75F08F", warning: "F0C075", danger: "F07E75", notice: "75A4F0", onAccent: "1C120F"),
        PaletteVector(preset: .deepBlue, mode: .light, rawAccent: "274ECE", accent: "2244B4", accentSecondary: "455A91", textPrimary: "292C38", textSecondary: "464A5F", textTertiary: "555C76", success: "197F62", warning: "A45D20", danger: "A42029", notice: "2072A4", onAccent: "F0F4FF"),
        PaletteVector(preset: .graphite, mode: .light, rawAccent: "4F5359", accent: "656A71", accentSecondary: "646973", textPrimary: "2B2F36", textSecondary: "4A505B", textTertiary: "596272", success: "257B5F", warning: "817027", danger: "972E36", notice: "2E7197", onAccent: "F8F9FA"),
        PaletteVector(preset: .warmSand, mode: .light, rawAccent: "7F611F", accent: "8C6B22", accentSecondary: "837048", textPrimary: "383329", textSecondary: "5E5746", textTertiary: "6B614D", success: "1A7E35", warning: "93681F", danger: "A23022", notice: "1C7D84", onAccent: "FDF9F0"),
        PaletteVector(preset: .oceanBlue, mode: .light, rawAccent: "216E92", accent: "24779E", accentSecondary: "47728F", textPrimary: "293338", textSecondary: "46575E", textTertiary: "50636D", success: "1A7E5A", warning: "856F1B", danger: "A3212E", notice: "2178A3", onAccent: "F0FBFF"),
        PaletteVector(preset: .iris, mode: .light, rawAccent: "6427CE", accent: "5722B4", accentSecondary: "614591", textPrimary: "302938", textSecondary: "52465F", textTertiary: "685779", success: "197F6A", warning: "9C5D1F", danger: "A42025", notice: "206AA4", onAccent: "F7F0FF"),
        PaletteVector(preset: .clay, mode: .light, rawAccent: "A6482B", accent: "AA4A2C", accentSecondary: "8A5A4C", textPrimary: "382D29", textSecondary: "5E4C46", textTertiary: "735B54", success: "1B7D2F", warning: "92651F", danger: "A22D22", notice: "2252A2", onAccent: "FFF5F1"),
    ]

    private func rgb(_ hex: String) -> RGBColor {
        guard let color = RGBColor(hex: hex) else {
            XCTFail("Invalid test hex \(hex)")
            return RGBColor(red: 0, green: 0, blue: 0)
        }
        return color
    }

    private func label(_ vector: PaletteVector) -> String {
        "\(vector.preset.rawValue)/\(vector.mode == .dark ? "dark" : "light")"
    }

    private func assertColor(
        _ actual: RGBColor,
        _ expectedHex: String,
        _ label: String,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        let expected = rgb(expectedHex)
        let tolerance = Self.channelTolerance
        XCTAssertEqual(actual.red, expected.red, accuracy: tolerance, "\(label).red", file: file, line: line)
        XCTAssertEqual(actual.green, expected.green, accuracy: tolerance, "\(label).green", file: file, line: line)
        XCTAssertEqual(actual.blue, expected.blue, accuracy: tolerance, "\(label).blue", file: file, line: line)
        XCTAssertEqual(actual.alpha, 1, accuracy: 1e-9, "\(label).alpha", file: file, line: line)
    }

    private func rawPalette(for vector: PaletteVector) -> AppPalette {
        if vector.mode == .light {
            switch vector.preset {
            case .graphite: return .graphiteLight
            case .warmSand: return .warmSandLight
            case .deepBlue: return .deepBlueLight
            case .oceanBlue: return .oceanBlueLight
            case .iris: return .irisLight
            case .clay: return .clayLight
            }
        }
        switch vector.preset {
        case .graphite: return .graphite
        case .warmSand: return .warmSand
        case .deepBlue: return .deepBlue
        case .oceanBlue: return .oceanBlue
        case .iris: return .iris
        case .clay: return .clay
        }
    }

    // MARK: - Android final palette parity

    func testFinalPalettesMatchAndroidVectors() {
        for vector in Self.vectors {
            let settings = AppearanceSettings(themePreset: vector.preset)
            let palette = AppPalette.resolve(settings, mode: vector.mode)
            let name = label(vector)
            assertColor(palette.accent, vector.accent, "\(name).accent")
            assertColor(palette.accentSecondary, vector.accentSecondary, "\(name).accentSecondary")
            assertColor(palette.textPrimary, vector.textPrimary, "\(name).textPrimary")
            assertColor(palette.textSecondary, vector.textSecondary, "\(name).textSecondary")
            assertColor(palette.textTertiary, vector.textTertiary, "\(name).textTertiary")
            assertColor(palette.success, vector.success, "\(name).success")
            assertColor(palette.warning, vector.warning, "\(name).warning")
            assertColor(palette.danger, vector.danger, "\(name).danger")
            assertColor(palette.notice, vector.notice, "\(name).notice")
            let onAccent = ColorDerivation.onAccent(background: palette.accent)
            assertColor(onAccent, vector.onAccent, "\(name).onAccent")
        }
    }

    // MARK: - Contrast guarantees

    func testFinalPalettesMeetContrastThresholds() {
        let epsilon = 1e-9
        for vector in Self.vectors {
            let settings = AppearanceSettings(themePreset: vector.preset)
            let palette = AppPalette.resolve(settings, mode: vector.mode)
            let surface = palette.surface
            let name = label(vector)

            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.textPrimary, surface), 4.5 - epsilon,
                "\(name) textPrimary/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.textSecondary, surface), 4.5 - epsilon,
                "\(name) textSecondary/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.textTertiary, surface), 4.0 - epsilon,
                "\(name) textTertiary/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.accent, surface), 4.5 - epsilon,
                "\(name) accent/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.accentSecondary, surface), 4.5 - epsilon,
                "\(name) accentSecondary/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.success, surface), 4.5 - epsilon,
                "\(name) success/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.warning, surface), 4.5 - epsilon,
                "\(name) warning/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.danger, surface), 4.5 - epsilon,
                "\(name) danger/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(palette.notice, surface), 4.5 - epsilon,
                "\(name) notice/surface"
            )
            XCTAssertGreaterThanOrEqual(
                ColorDerivation.contrastRatio(
                    ColorDerivation.onAccent(background: palette.accent), palette.accent
                ), 4.5 - epsilon,
                "\(name) onAccent/accent"
            )
        }
    }

    // MARK: - Raw preset identity and derivations

    func testRawPresetInputsStayIntact() {
        for vector in Self.vectors {
            let raw = rawPalette(for: vector)
            let name = label(vector)
            assertColor(raw.accent, vector.rawAccent, "\(name).rawAccent")
            let rawSuccess: String
            if vector.mode == .dark {
                rawSuccess = "83D8B0"
            } else if vector.preset == .deepBlue || vector.preset == .iris {
                // These two light presets use a darker raw green in Android's
                // AppearancePalettes; the remaining light presets share 2F9364.
                rawSuccess = "2D8F62"
            } else {
                rawSuccess = "2F9364"
            }
            assertColor(raw.success, rawSuccess, "\(name).rawSuccess", file: #filePath, line: #line)
        }
        assertColor(AppPalette.deepBlueLight.success, "2D8F62", "deepBlueLight.rawSuccess")
        assertColor(AppPalette.irisLight.success, "2D8F62", "irisLight.rawSuccess")
        assertColor(AppPalette.graphite.surface, "1B1C1D", "graphite.surface")
        assertColor(AppPalette.deepBlue.background, "0C0D12", "deepBlue.background")
        assertColor(AppPalette.irisLight.notice, "1F88BD", "irisLight.notice")
        assertColor(AppPalette.clayLight.notice, "1F8BC1", "clayLight.notice")
        assertColor(AppPalette.deepBlueLight.notice, "1F88BD", "deepBlueLight.notice")

        // The final palette is a new value; the raw preset stays untouched and
        // no tint is applied twice.
        let raw = AppPalette.deepBlue
        let derived = AppPalette.resolve(AppearanceSettings(themePreset: .deepBlue), mode: .dark)
        assertColor(raw.accent, "7E9BFC", "raw deepBlue accent after resolving")
        assertColor(derived.accent, "7D9BFC", "derived deepBlue accent")
        let twice = derived.derived()
        assertColor(twice.accent, "7D9BFC", "deepBlue.derived() is idempotent")
        assertColor(twice.textPrimary, "FCFEFF", "deepBlue.derived().textPrimary is idempotent")
        assertColor(twice.success, "72F3CD", "deepBlue.derived().success is idempotent")
    }

    func testColorDerivationHelpers() {
        let black = rgb("000000")
        let white = rgb("FFFFFF")
        let quarter = ColorDerivation.mix(black, white, amount: 0.25)
        XCTAssertEqual(quarter.red, 0.25, accuracy: 1e-12)
        XCTAssertEqual(quarter.green, 0.25, accuracy: 1e-12)
        XCTAssertEqual(quarter.blue, 0.25, accuracy: 1e-12)
        XCTAssertEqual(quarter.alpha, 1, accuracy: 1e-12)

        // mixHue wraps around 360 degrees along the shortest arc.
        XCTAssertEqual(ColorDerivation.mixHue(from: 350, to: 10, fraction: 0.5), 0, accuracy: 1e-9)
        XCTAssertEqual(ColorDerivation.mixHue(from: 10, to: 350, fraction: 0.5), 0, accuracy: 1e-9)
        XCTAssertEqual(ColorDerivation.mixHue(from: 0, to: 90, fraction: 0.5), 45, accuracy: 1e-9)

        for hex in ["7E9BFC", "83D8B0", "DA1E10", "F6F6F9", "211A18"] {
            let color = rgb(hex)
            let hsl = ColorDerivation.rgbToHsl(color)
            let roundTrip = ColorDerivation.hslToRgb(
                hue: hsl.hue, saturation: hsl.saturation, lightness: hsl.lightness
            )
            assertColor(roundTrip, hex, "HSL round trip \(hex)")
        }
    }

    func testEnsureContrastAndReadableForeground() {
        let surface = rgb("161822")
        let foreground = rgb("333333")
        XCTAssertLessThan(ColorDerivation.contrastRatio(foreground, surface), 4.5)
        let adjusted = ColorDerivation.ensureContrast(
            foreground: foreground, background: surface, minimum: 4.5
        )
        XCTAssertGreaterThanOrEqual(ColorDerivation.contrastRatio(adjusted, surface), 4.5)
        // Scaling channels keeps a neutral gray neutral and lightens it on a dark surface.
        XCTAssertEqual(adjusted.red, adjusted.green, accuracy: 1e-9)
        XCTAssertEqual(adjusted.green, adjusted.blue, accuracy: 1e-9)
        XCTAssertGreaterThan(adjusted.red, foreground.red)

        XCTAssertEqual(ColorDerivation.readableForeground(rgb("FFFFFF")), rgb("000000"))
        XCTAssertEqual(ColorDerivation.readableForeground(rgb("000000")), rgb("FFFFFF"))
        assertColor(ColorDerivation.onAccent(background: rgb("2244B4")), "F0F4FF", "deepBlueLight onAccent")
        assertColor(ColorDerivation.onAccent(background: rgb("656A71")), "F8F9FA", "graphiteLight onAccent")
        assertColor(ColorDerivation.onAccent(background: rgb("B8BCC2")), "151516", "graphite onAccent")
    }
}
