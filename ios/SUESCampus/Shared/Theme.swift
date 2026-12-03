import SwiftUI
import UIKit

struct RGBColor {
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

    var color: Color {
        Color(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }

    func mixed(with other: RGBColor, amount: Double) -> RGBColor {
        RGBColor(
            red: red + (other.red - red) * amount,
            green: green + (other.green - green) * amount,
            blue: blue + (other.blue - blue) * amount,
            alpha: alpha + (other.alpha - alpha) * amount
        )
    }

    func contrast(with other: RGBColor) -> Double {
        let bright = max(luminance, other.luminance)
        let dark = min(luminance, other.luminance)
        return (bright + 0.05) / (dark + 0.05)
    }

    func ensuringContrast(against background: RGBColor, minimum: Double = 4.5) -> RGBColor {
        if contrast(with: background) >= minimum { return self }
        var adjusted = self
        for _ in 0..<24 {
            adjusted = adjusted.mixed(with: .white, amount: 0.06)
            if adjusted.contrast(with: background) >= minimum { return adjusted }
        }
        return RGBColor.white.contrast(with: background) >= minimum ? .white : .black
    }

    var readableForeground: Color {
        contrast(with: .black) >= contrast(with: .white) ? .black : .white
    }

    private var luminance: Double {
        0.2126 * Self.linear(red) + 0.7152 * Self.linear(green) +
            0.0722 * Self.linear(blue)
    }

    private static func linear(_ value: Double) -> Double {
        value <= 0.04045 ? value / 12.92 : pow((value + 0.055) / 1.055, 2.4)
    }

    private static let white = RGBColor(red: 1, green: 1, blue: 1)
    private static let black = RGBColor(red: 0, green: 0, blue: 0)
}

private func rgb(_ hex: String) -> RGBColor {
    RGBColor(hex: hex)!
}

struct AppPalette {
    var backgroundTop: RGBColor
    var background: RGBColor
    var surface: RGBColor
    var surfaceTop: RGBColor
    var accent: RGBColor
    var accentSecondary: RGBColor
    var success: RGBColor
    var warning: RGBColor
    var danger: RGBColor
    var textPrimary: RGBColor
    var textSecondary: RGBColor
    var textTertiary: RGBColor
    var outline: RGBColor
    var divider: RGBColor
    var widgetSurface: RGBColor
    var widgetOverlay: RGBColor

    var surfaceRaised: RGBColor {
        surfaceTop.mixed(with: accent, amount: 0.10)
    }

    var onAccent: Color { accent.readableForeground }

    var backgroundGradient: LinearGradient {
        LinearGradient(
            colors: [backgroundTop.color, background.color],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }

    var cardGradient: LinearGradient {
        LinearGradient(
            colors: [surfaceTop.color, surface.color],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    func solidBackground(for settings: AppearanceSettings) -> Color {
        guard let requested = settings.solidColor.flatMap({ RGBColor(hex: $0) }) else {
            return background.color
        }
        var adjusted = requested
        for _ in 0..<24 {
            if adjusted.contrast(with: textPrimary) >= 4.5,
               adjusted.contrast(with: textSecondary) >= 3.0 {
                return adjusted.color
            }
            adjusted = adjusted.mixed(with: rgb("000000"), amount: 0.06)
        }
        return background.color
    }

    static let deepBlue = AppPalette(
        backgroundTop: rgb("0B1B2E"), background: rgb("050B13"),
        surface: rgb("0F1E2E"), surfaceTop: rgb("17293E"),
        accent: rgb("5CB8FF"), accentSecondary: rgb("FFC978"),
        success: rgb("63D6B2"), warning: rgb("FFC978"), danger: rgb("FF7F70"),
        textPrimary: rgb("F1F7FD"), textSecondary: rgb("A5BACC"), textTertiary: rgb("8298AC"),
        outline: rgb("2A455E"), divider: rgb("1E3448"),
        widgetSurface: rgb("0F1E2E"), widgetOverlay: rgb("268FB8D9")
    )

    static let amoledBlack = AppPalette(
        backgroundTop: rgb("000000"), background: rgb("000000"),
        surface: rgb("07090C"), surfaceTop: rgb("0D1117"),
        accent: rgb("72BDFF"), accentSecondary: rgb("E6C07A"),
        success: rgb("65D8AE"), warning: rgb("FFC86B"), danger: rgb("FF8278"),
        textPrimary: rgb("F4F7FA"), textSecondary: rgb("ADB9C4"), textTertiary: rgb("8996A2"),
        outline: rgb("202832"), divider: rgb("151B22"),
        widgetSurface: rgb("07090C"), widgetOverlay: rgb("1A9AB5C9")
    )

    static let forestGreen = AppPalette(
        backgroundTop: rgb("10271F"), background: rgb("06110D"),
        surface: rgb("112A21"), surfaceTop: rgb("1B3A2E"),
        accent: rgb("65DDB2"), accentSecondary: rgb("E8CFA0"),
        success: rgb("91DA72"), warning: rgb("FFCB74"), danger: rgb("FF897D"),
        textPrimary: rgb("F1F8F2"), textSecondary: rgb("B1C8B8"), textTertiary: rgb("8AA596"),
        outline: rgb("315344"), divider: rgb("244336"),
        widgetSurface: rgb("112A21"), widgetOverlay: rgb("2677B99C")
    )

    static let warmAmber = AppPalette(
        backgroundTop: rgb("2B1B13"), background: rgb("120A07"),
        surface: rgb("2B1C15"), surfaceTop: rgb("402B1E"),
        accent: rgb("FFBF66"), accentSecondary: rgb("8FC9D8"),
        success: rgb("76D6A4"), warning: rgb("FFD166"), danger: rgb("FF8178"),
        textPrimary: rgb("FFF7EC"), textSecondary: rgb("D2BBA6"), textTertiary: rgb("AA9584"),
        outline: rgb("654731"), divider: rgb("493225"),
        widgetSurface: rgb("2B1C15"), widgetOverlay: rgb("26D9A26A")
    )

    static let coolViolet = AppPalette(
        backgroundTop: rgb("1B1835"), background: rgb("0B0918"),
        surface: rgb("211D3D"), surfaceTop: rgb("30294F"),
        accent: rgb("C3A6FF"), accentSecondary: rgb("79C9E8"),
        success: rgb("68D7AE"), warning: rgb("FFCC78"), danger: rgb("FF8892"),
        textPrimary: rgb("F6F2FF"), textSecondary: rgb("BDB3D5"), textTertiary: rgb("978DAC"),
        outline: rgb("4D426D"), divider: rgb("382F54"),
        widgetSurface: rgb("211D3D"), widgetOverlay: rgb("26AA94D4")
    )

    static func resolve(_ settings: AppearanceSettings) -> AppPalette {
        var palette: AppPalette
        switch settings.themePreset {
        case .deepBlue: palette = .deepBlue
        case .amoledBlack: palette = .amoledBlack
        case .forestGreen: palette = .forestGreen
        case .warmAmber: palette = .warmAmber
        case .coolViolet: palette = .coolViolet
        }
        if let customAccent = settings.customAccent,
           let requested = RGBColor(hex: customAccent) {
            palette.accent = requested
                .ensuringContrast(against: palette.widgetSurface)
                .ensuringContrast(against: palette.surfaceTop)
        }
        return palette
    }
}

@MainActor
enum AppTheme {
    private static var palette: AppPalette { AppearanceStore.shared.palette }

    static var backgroundTop: Color { palette.backgroundTop.color }
    static var background: Color { palette.background.color }
    static var surface: Color { palette.surface.color }
    static var surfaceTop: Color { palette.surfaceTop.color }
    static var surfaceRaised: Color { palette.surfaceRaised.color }
    static var accent: Color { palette.accent.color }
    static var onAccent: Color { palette.onAccent }
    static var gold: Color { palette.accentSecondary.color }
    static var success: Color { palette.success.color }
    static var warning: Color { palette.warning.color }
    static var danger: Color { palette.danger.color }
    static var textPrimary: Color { palette.textPrimary.color }
    static var textSecondary: Color { palette.textSecondary.color }
    static var textTertiary: Color { palette.textTertiary.color }
    static var outline: Color { palette.outline.color }
    static var divider: Color { palette.divider.color }
    static var widgetSurface: Color { palette.widgetSurface.color }
    static var widgetOverlay: Color { palette.widgetOverlay.color }

    static var backgroundGradient: LinearGradient { palette.backgroundGradient }
    static var cardGradient: LinearGradient { palette.cardGradient }

    static func accent(for category: HomeWidgetCategory?) -> Color {
        guard let category,
              let rawValue = AppearanceStore.shared.settings.widgetCategoryThemes[category.rawValue],
              let override = WidgetAccent(rawValue: rawValue) else { return accent }
        switch override {
        case .theme: return accent
        case .blue: return rgb("68BBFF").color
        case .violet: return rgb("C3A6FF").color
        case .teal: return rgb("65DDB2").color
        case .gold: return rgb("FFC978").color
        }
    }
}

extension Color {
    init?(appearanceHex: String) {
        guard let value = RGBColor(hex: appearanceHex) else { return nil }
        self = value.color
    }

    var appearanceHex: String? {
        let color = UIColor(self)
        var red: CGFloat = 0
        var green: CGFloat = 0
        var blue: CGFloat = 0
        var alpha: CGFloat = 0
        guard color.getRed(&red, green: &green, blue: &blue, alpha: &alpha) else { return nil }
        return String(
            format: "#%02X%02X%02X",
            Int(round(red * 255)),
            Int(round(green * 255)),
            Int(round(blue * 255))
        )
    }
}

struct AppearanceBackgroundView: View {
    @EnvironmentObject private var appearance: AppearanceStore

    var body: some View {
        let settings = appearance.settings
        let palette = appearance.palette
        ZStack {
            switch settings.backgroundMode {
            case .THEME, .IMAGE:
                palette.backgroundGradient
            case .SOLID:
                palette.solidBackground(for: settings)
            }

            if settings.backgroundMode == .IMAGE, let image = appearance.backgroundImage {
                GeometryReader { proxy in
                    ZStack {
                        Image(uiImage: image)
                            .resizable()
                            .aspectRatio(contentMode: .fill)
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .blur(radius: CGFloat(settings.blurRadius))
                            .scaleEffect(CGFloat(settings.imageScale))
                            .offset(
                                x: CGFloat(settings.imageOffsetX) * proxy.size.width * 0.25,
                                y: CGFloat(settings.imageOffsetY) * proxy.size.height * 0.25
                            )
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .clipped()
                        Color.black.opacity(settings.dimAmount)
                    }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .ignoresSafeArea()
    }
}

private struct HomeWidgetCategoryKey: EnvironmentKey {
    static var defaultValue: HomeWidgetCategory? { nil }
}

extension EnvironmentValues {
    var homeWidgetCategory: HomeWidgetCategory? {
        get { self[HomeWidgetCategoryKey.self] }
        set { self[HomeWidgetCategoryKey.self] = newValue }
    }
}

extension View {
    func appProminentButton() -> some View {
        buttonStyle(.borderedProminent)
            .foregroundStyle(AppTheme.onAccent)
    }

    func homeWidgetCategory(_ category: HomeWidgetCategory?) -> some View {
        environment(\.homeWidgetCategory, category)
    }

    func appScreen(standalone: Bool = false) -> some View {
        scrollContentBackground(.hidden)
            .background {
                if standalone {
                    AppearanceBackgroundView()
                } else {
                    Color.clear
                }
            }
            .foregroundStyle(AppTheme.textPrimary)
    }
}
