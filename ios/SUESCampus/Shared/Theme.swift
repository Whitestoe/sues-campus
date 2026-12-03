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
            stops: [
                .init(color: backgroundTop.color, location: 0),
                .init(
                    color: backgroundTop.mixed(with: background, amount: 0.40).color,
                    location: 0.45
                ),
                .init(color: background.color, location: 1),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    var cardGradient: LinearGradient {
        LinearGradient(
            colors: [surfaceTop.color, surface.color],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    static let deepBlue = AppPalette(
        backgroundTop: rgb("11131F"), background: rgb("0D0F18"),
        surface: rgb("141726"), surfaceTop: rgb("1D2440"),
        accent: rgb("9EB1FF"), accentSecondary: rgb("D6E1FF"),
        success: rgb("6FD3A6"), warning: rgb("FFC978"), danger: rgb("FF9592"),
        textPrimary: rgb("EDEFF4"), textSecondary: rgb("B8BFD0"),
        textTertiary: rgb("8E97AA"), outline: rgb("333C58"),
        divider: rgb("242A3A"), widgetSurface: rgb("141726"),
        widgetOverlay: rgb("339EB1FF")
    )

    static let graphite = AppPalette(
        backgroundTop: rgb("111113"), background: rgb("0C0C0E"),
        surface: rgb("18191B"), surfaceTop: rgb("272A2D"),
        accent: rgb("8AB4F8"), accentSecondary: rgb("C7D6F5"),
        success: rgb("72D6A3"), warning: rgb("F1C56A"), danger: rgb("FF8F8C"),
        textPrimary: rgb("EDEEF0"), textSecondary: rgb("B0B4BA"),
        textTertiary: rgb("858A92"), outline: rgb("3F444B"),
        divider: rgb("2B2E33"), widgetSurface: rgb("18191B"),
        widgetOverlay: rgb("308AB4F8")
    )

    static let warmSand = AppPalette(
        backgroundTop: rgb("191918"), background: rgb("121211"),
        surface: rgb("222221"), surfaceTop: rgb("31312E"),
        accent: rgb("F4C56B"), accentSecondary: rgb("E5D6B6"),
        success: rgb("85D0A1"), warning: rgb("F5CE73"), danger: rgb("FF9A8F"),
        textPrimary: rgb("EEEEEC"), textSecondary: rgb("BAB8B2"),
        textTertiary: rgb("8F8B83"), outline: rgb("494844"),
        divider: rgb("34332F"), widgetSurface: rgb("222221"),
        widgetOverlay: rgb("30F4C56B")
    )

    static let oceanBlue = AppPalette(
        backgroundTop: rgb("111C24"), background: rgb("0B1319"),
        surface: rgb("111C24"), surfaceTop: rgb("1A2B37"),
        accent: rgb("7DD3FC"), accentSecondary: rgb("C5EEFF"),
        success: rgb("6ED6AB"), warning: rgb("F4CA72"), danger: rgb("FF9592"),
        textPrimary: rgb("EDF5F8"), textSecondary: rgb("B7CBD5"),
        textTertiary: rgb("88A0AD"), outline: rgb("304958"),
        divider: rgb("223843"), widgetSurface: rgb("111C24"),
        widgetOverlay: rgb("327DD3FC")
    )

    static let iris = AppPalette(
        backgroundTop: rgb("1A1723"), background: rgb("121019"),
        surface: rgb("1A1723"), surfaceTop: rgb("272238"),
        accent: rgb("C9B8FF"), accentSecondary: rgb("E5DCFF"),
        success: rgb("78D5A8"), warning: rgb("F3C96F"), danger: rgb("FF9592"),
        textPrimary: rgb("F3F0FA"), textSecondary: rgb("C7BEDB"),
        textTertiary: rgb("9A8FB2"), outline: rgb("423956"),
        divider: rgb("302941"), widgetSurface: rgb("1A1723"),
        widgetOverlay: rgb("32C9B8FF")
    )

    static let clay = AppPalette(
        backgroundTop: rgb("241B1A"), background: rgb("17110F"),
        surface: rgb("241B1A"), surfaceTop: rgb("332624"),
        accent: rgb("F2B8A8"), accentSecondary: rgb("F5D6CD"),
        success: rgb("82D2A0"), warning: rgb("F1C66B"), danger: rgb("FF7F7F"),
        textPrimary: rgb("FAF1EE"), textSecondary: rgb("D8BDB7"),
        textTertiary: rgb("AC918A"), outline: rgb("58433F"),
        divider: rgb("41312E"), widgetSurface: rgb("241B1A"),
        widgetOverlay: rgb("32F2B8A8")
    )

    static func resolve(_ settings: AppearanceSettings) -> AppPalette {
        switch settings.themePreset {
        case .graphite: .graphite
        case .warmSand: .warmSand
        case .deepBlue: .deepBlue
        case .oceanBlue: .oceanBlue
        case .iris: .iris
        case .clay: .clay
        }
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

    static func accent(for _: HomeWidgetCategory?) -> Color {
        accent
    }
}

struct AppearanceBackgroundView: View {
    @EnvironmentObject private var appearance: AppearanceStore

    var body: some View {
        let settings = appearance.settings
        let palette = appearance.palette
        ZStack {
            palette.backgroundGradient

            if settings.backgroundMode == .IMAGE, let image = appearance.backgroundImage {
                GeometryReader { proxy in
                    ZStack {
                        Image(uiImage: image)
                            .resizable()
                            .scaledToFill()
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .blur(radius: CGFloat(settings.blurRadius))
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .clipped()
                        Color.black.opacity(0.48)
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
