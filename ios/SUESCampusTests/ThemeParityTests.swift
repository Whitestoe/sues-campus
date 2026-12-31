import XCTest
@testable import SUESCampus

/// Fixed Android parity vectors: each raw `palette(...)` input in
/// `AppearancePalettes` is passed through the same fixed-point backdrop
/// iteration and semantic colour logic as `AppearancePalette.kt`.
/// Swift uses Double channels while Android uses Float channels. That can move
/// a channel by one 8-bit step, and a threshold colour can take one extra
/// contrast-adjustment step (observed maximum: five steps). The tolerance
/// guards against those platform-math differences, not against palette drift.
/// `graphite` is the iOS name for Android's `AmoledBlack` raw palette.
final class ThemeParityTests: XCTestCase {
    private static let channelTolerance = 6.0 / 255.0 + 1e-9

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
        PaletteVector(preset: .deepBlue, mode: .dark, rawAccent: "7E9BFC", accent: "7D9BFC", accentSecondary: "9AACDF", textPrimary: "FCFEFF", textSecondary: "CCD0E1", textTertiary: "A2A8C5", success: "72F3CC", warning: "F3AD72", danger: "FF7882", notice: "72C3F3", onAccent: "0E121D"),
        PaletteVector(preset: .graphite, mode: .dark, rawAccent: "B9BDC3", accent: "B8BCC2", accentSecondary: "B6BBC3", textPrimary: "FDFEFF", textSecondary: "D0D4DD", textTertiary: "A7AFC0", success: "83E2C3", warning: "E2D083", danger: "F99099", notice: "83C0E2", onAccent: "151616"),
        PaletteVector(preset: .warmSand, mode: .dark, rawAccent: "F4D185", accent: "F4D185", accentSecondary: "DCC99D", textPrimary: "FFFFFC", textSecondary: "E0D9CD", textTertiary: "C4B9A3", success: "75F096", warning: "F0C375", danger: "FF9D8E", notice: "75E9F0", onAccent: "1C180F"),
        PaletteVector(preset: .oceanBlue, mode: .dark, rawAccent: "82D2F7", accent: "82D2F7", accentSecondary: "9DC9DC", textPrimary: "FCFFFF", textSecondary: "CCD9E1", textTertiary: "A3BAC4", success: "74F1C4", warning: "F1D774", danger: "FF8D9D", notice: "74C8F1", onAccent: "0F181D"),
        PaletteVector(preset: .iris, mode: .dark, rawAccent: "AC7EFC", accent: "BE8AFF", accentSecondary: "B49ADF", textPrimary: "FEFCFF", textSecondary: "D6CCE1", textTertiary: "B3A2C5", success: "71F4D9", warning: "F4B371", danger: "FF777C", notice: "71BBF4", onAccent: "16101D"),
        PaletteVector(preset: .clay, mode: .dark, rawAccent: "F3A086", accent: "F3A086", accentSecondary: "DAAC9F", textPrimary: "FFFEFC", textSecondary: "E0D1CD", textTertiary: "C4ABA3", success: "75F08F", warning: "F0C075", danger: "FC847B", notice: "7BACFC", onAccent: "1C120F"),
        PaletteVector(preset: .deepBlue, mode: .light, rawAccent: "274ECE", accent: "2244B4", accentSecondary: "42568A", textPrimary: "292C38", textSecondary: "454A5F", textTertiary: "515770", success: "13624B", warning: "864C1A", danger: "A42029", notice: "1A5D86", onAccent: "EFF5FF"),
        PaletteVector(preset: .graphite, mode: .light, rawAccent: "4F5359", accent: "575B61", accentSecondary: "565A63", textPrimary: "2B2F36", textSecondary: "4A505A", textTertiary: "555D6C", success: "1F644E", warning: "695B20", danger: "962E36", notice: "276181", onAccent: "F7F7F8"),
        PaletteVector(preset: .warmSand, mode: .light, rawAccent: "7F611F", accent: "72581C", accentSecondary: "6B5B3B", textPrimary: "383329", textSecondary: "5E5746", textTertiary: "665C49", success: "176B2E", warning: "775519", danger: "A23022", notice: "17666B", onAccent: "FAF7EF"),
        PaletteVector(preset: .oceanBlue, mode: .light, rawAccent: "216E92", accent: "1D6181", accentSecondary: "3D627B", textPrimary: "293338", textSecondary: "46575E", textTertiary: "4C5E68", success: "156749", warning: "6C5A16", danger: "A3212E", notice: "1B6285", onAccent: "EFF8FC"),
        PaletteVector(preset: .iris, mode: .light, rawAccent: "6427CE", accent: "5722B4", accentSecondary: "614591", textPrimary: "302938", textSecondary: "53455F", textTertiary: "635373", success: "136252", warning: "7F4C19", danger: "A42025", notice: "1B5B8D", onAccent: "F7EFFF"),
        PaletteVector(preset: .clay, mode: .light, rawAccent: "A6482B", accent: "923F26", accentSecondary: "7D5145", textPrimary: "382D29", textSecondary: "5E4C46", textTertiary: "6D574F", success: "176B28", warning: "775219", danger: "A22D22", notice: "2252A2", onAccent: "FEF4F0"),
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
            let backgrounds = palette.contentBackgrounds(mode: vector.mode)
            let name = label(vector)

            let semanticColors: [(String, RGBColor)] = [
                ("textPrimary", palette.textPrimary),
                ("textSecondary", palette.textSecondary),
                ("textTertiary", palette.textTertiary),
                ("accent", palette.accent),
                ("accentSecondary", palette.accentSecondary),
                ("success", palette.success),
                ("warning", palette.warning),
                ("danger", palette.danger),
                ("notice", palette.notice),
            ]
            for (role, foreground) in semanticColors {
                for (index, background) in backgrounds.enumerated() {
                    XCTAssertGreaterThanOrEqual(
                        ColorDerivation.contrastRatio(foreground, background),
                        4.5 - epsilon,
                        "\(name) \(role)/background[\(index)]"
                    )
                }
            }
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
