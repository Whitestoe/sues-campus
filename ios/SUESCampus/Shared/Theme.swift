import SwiftUI
import UIKit

extension RGBColor {
    var color: Color {
        Color(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }

    var uiColor: UIColor {
        UIColor(red: red, green: green, blue: blue, alpha: alpha)
    }

    var readableForeground: Color {
        ColorDerivation.readableForeground(self).color
    }
}

/// 语义字号角色：每个角色按对应的系统文本样式缩放，而不是全部挤在 `.body` 曲线上。
/// 标题类在辅助功能档位下增长更克制，正文/脚注/说明各自跟随对应曲线。
enum AppTextStyle: String, CaseIterable {
    case pageTitle
    case sectionTitle
    case body
    case footnote
    case caption

    var textStyle: Font.TextStyle {
        switch self {
        case .pageTitle: return .title2
        case .sectionTitle: return .headline
        case .body: return .body
        case .footnote: return .footnote
        case .caption: return .caption
        }
    }

    var uiTextStyle: UIFont.TextStyle {
        switch self {
        case .pageTitle: return .title2
        case .sectionTitle: return .headline
        case .body: return .body
        case .footnote: return .footnote
        case .caption: return .caption1
        }
    }

    /// 未显式指定角色时的兜底：按原有固定字号落入最近的语义档位。
    /// 旧调用点无需一次性改完，也能按标题/正文/说明各自的曲线缩放。
    static func inferred(for size: CGFloat) -> AppTextStyle {
        if size >= 18 { return .pageTitle }
        if size >= 15 { return .sectionTitle }
        if size >= 13 { return .body }
        if size >= 11 { return .footnote }
        return .caption
    }
}

extension DynamicTypeSize {
    /// SwiftUI 字号档位 → UIKit Content Size Category，供 UIFontMetrics 按指定档位求值。
    var appContentSizeCategory: UIContentSizeCategory {
        switch self {
        case .xSmall: return .extraSmall
        case .small: return .small
        case .medium: return .medium
        case .large: return .large
        case .xLarge: return .extraLarge
        case .xxLarge: return .extraExtraLarge
        case .xxxLarge: return .extraExtraExtraLarge
        case .accessibility1: return .accessibilityMedium
        case .accessibility2: return .accessibilityLarge
        case .accessibility3: return .accessibilityExtraLarge
        case .accessibility4: return .accessibilityExtraExtraLarge
        case .accessibility5: return .accessibilityExtraExtraExtraLarge
        @unknown default: return .large
        }
    }
}

extension Font {
    /// Android 的 sp 会跟随系统字体缩放；iOS 固定 pt 不会。
    /// 这里按语义角色选择 UIFontMetrics 的文本样式，让固定字号随 Dynamic Type 缩放。
    /// `style` 省略时按字号推断角色（见 `AppTextStyle.inferred(for:)`），保持旧的
    /// `Font.app(size, weight:)` 调用兼容。
    static func app(
        _ size: CGFloat,
        style: AppTextStyle? = nil,
        weight: Font.Weight = .regular
    ) -> Font {
        .system(
            size: scaledValue(size, style: style ?? .inferred(for: size)),
            weight: weight
        )
    }

    /// `style` 省略时保持旧的 `.body` 曲线；传入 `dynamicTypeSize` 时按该档位求值
    /// （不依赖 UIKit 当前 trait，便于预览和单测）。
    static func scaledValue(
        _ size: CGFloat,
        style: AppTextStyle = .body,
        for dynamicTypeSize: DynamicTypeSize? = nil
    ) -> CGFloat {
        let metrics = UIFontMetrics(forTextStyle: style.uiTextStyle)
        guard let dynamicTypeSize else {
            return metrics.scaledValue(for: size)
        }
        let traits = UITraitCollection(
            preferredContentSizeCategory: dynamicTypeSize.appContentSizeCategory
        )
        return metrics.scaledValue(for: size, compatibleWith: traits)
    }

    /// Android `calculatedEntryTileHeight` 的字体增量：`(fontScale - 1) * 56dp`。
    static var entryTileFontExtra: CGFloat {
        max(0, scaledValue(56) - 56)
    }
}

private func rgb(_ hex: String) -> RGBColor {
    // 调色板常量均为合法 6 位十六进制；万一写错也不要让整个界面崩溃。
    RGBColor(hex: hex) ?? RGBColor(red: 0, green: 0, blue: 0)
}

struct AppPalette {
    var backgroundTop: RGBColor
    var background: RGBColor
    var surface: RGBColor
    var surfaceTop: RGBColor
    var surfaceContainerLow: RGBColor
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
    var cardBorder: RGBColor
    var widgetBorder: RGBColor
    /// Raw Android `notice` semantic hue. Defaults to the dark-preset input so
    /// existing memberwise construction stays source-compatible; every preset
    /// below passes its exact raw value.
    var notice: RGBColor = RGBColor(
        red: 141.0 / 255.0, green: 205.0 / 255.0, blue: 236.0 / 255.0
    )
    /// True only for palettes produced by `derived()`.
    var isDerived = false

    var surfaceRaised: RGBColor {
        surfaceTop
    }

    var onAccent: Color { ColorDerivation.onAccent(background: accent).color }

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

    // v1.3：浅色页面卡与组件卡分层；深色保持原渐变（零漂移）。
    private var isLight: Bool { surface.red > 0.8 }

    var cardGradientTop: RGBColor { isLight ? surface : surfaceTop }
    var cardGradientBottom: RGBColor { isLight ? surfaceContainerLow : surface }

    var cardGradient: LinearGradient {
        LinearGradient(
            colors: [cardGradientTop.color, cardGradientBottom.color],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    // v1.5：完整对齐 Android AppearancePalettes.palette() 的最终语义色。
    // 12 个 static preset 仍是 raw 输入（身份不变），最终值由 derived() 一次算出：
    // accent 归一化到固定亮度并保证 4.5:1，正文按主题重染色，状态色按 accent
    // 饱和度重算 S/L，最终 accent 再生成 tinted onAccent。
    var themedSuccess: RGBColor { derived().success }
    var themedWarning: RGBColor { derived().warning }
    var themedDanger: RGBColor { derived().danger }
    var themedNotice: RGBColor { derived().notice }

    /// Android `AppearancePalettes.palette()` 的最终结果。
    /// 对已派生的 palette 调用直接返回自身，避免二次 tint。
    func derived() -> AppPalette {
        if isDerived { return self }
        var result = self
        let themedAccent = ColorDerivation.adaptTone(foreground: accent, background: surface)
        result.accent = themedAccent
        result.accentSecondary = ColorDerivation.adaptTone(foreground: accentSecondary, background: surface)
        result.textPrimary = ColorDerivation.themedText(
            base: textPrimary, surface: surface, accent: accent, minimum: 4.5, tint: 0.10
        )
        result.textSecondary = ColorDerivation.themedText(
            base: textSecondary, surface: surface, accent: accent, minimum: 4.5, tint: 0.16
        )
        result.textTertiary = ColorDerivation.themedText(
            base: textTertiary, surface: surface, accent: accent, minimum: 4.0, tint: 0.12
        )
        result.success = ColorDerivation.themedStatus(
            base: success, surface: surface, accent: themedAccent, minimum: 4.5, tint: 0.14
        )
        result.warning = ColorDerivation.themedStatus(
            base: warning, surface: surface, accent: themedAccent, minimum: 4.5, tint: 0.06
        )
        result.danger = ColorDerivation.themedStatus(
            base: danger, surface: surface, accent: themedAccent, minimum: 4.5, tint: 0.06
        )
        result.notice = ColorDerivation.themedStatus(
            base: notice, surface: surface, accent: themedAccent, minimum: 4.5, tint: 0.10
        )
        result.isDerived = true
        return result
    }

    static let deepBlue = AppPalette(
        backgroundTop: rgb("101218"), background: rgb("0C0D12"), surface: rgb("161822"), surfaceTop: rgb("212331"),
        surfaceContainerLow: rgb("1B1D28"), accent: rgb("7E9BFC"), accentSecondary: rgb("D0D8F0"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F1F2F3"), textSecondary: rgb("C6C8D2"),
        textTertiary: rgb("9FA3B7"), outline: rgb("454B68"), divider: rgb("2D3143"), widgetSurface: rgb("161822"),
        widgetOverlay: rgb("7E9BFC"), cardBorder: rgb("454B68"), widgetBorder: rgb("454B68"),
        notice: rgb("8DCDEC")
    )

    static let graphite = AppPalette(
        backgroundTop: rgb("131415"), background: rgb("0F0F10"), surface: rgb("1B1C1D"), surfaceTop: rgb("27282B"),
        surfaceContainerLow: rgb("1F2123"), accent: rgb("B9BDC3"), accentSecondary: rgb("E3E5E8"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F1F2F3"), textSecondary: rgb("C6CAD2"),
        textTertiary: rgb("9FA7B7"), outline: rgb("52555B"), divider: rgb("35373B"), widgetSurface: rgb("1B1C1D"),
        widgetOverlay: rgb("B9BDC3"), cardBorder: rgb("52555B"), widgetBorder: rgb("52555B"),
        notice: rgb("8DCDEC")
    )

    static let warmSand = AppPalette(
        backgroundTop: rgb("161513"), background: rgb("10100E"), surface: rgb("1E1D1A"), surfaceTop: rgb("2C2A26"),
        surfaceContainerLow: rgb("23221F"), accent: rgb("F4D185"), accentSecondary: rgb("EFE6D2"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F3F3F1"), textSecondary: rgb("D2CEC6"),
        textTertiary: rgb("B7AF9F"), outline: rgb("5D5951"), divider: rgb("3C3934"), widgetSurface: rgb("1E1D1A"),
        widgetOverlay: rgb("F4D185"), cardBorder: rgb("5D5951"), widgetBorder: rgb("5D5951"),
        notice: rgb("8DCDEC")
    )

    static let oceanBlue = AppPalette(
        backgroundTop: rgb("101619"), background: rgb("0C1013"), surface: rgb("161E22"), surfaceTop: rgb("202C32"),
        surfaceContainerLow: rgb("1A2428"), accent: rgb("82D2F7"), accentSecondary: rgb("D2E6EF"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F1F3F3"), textSecondary: rgb("C6CED2"),
        textTertiary: rgb("9FAFB7"), outline: rgb("445D6A"), divider: rgb("2C3C44"), widgetSurface: rgb("161E22"),
        widgetOverlay: rgb("82D2F7"), cardBorder: rgb("445D6A"), widgetBorder: rgb("445D6A"),
        notice: rgb("8DCDEC")
    )

    static let iris = AppPalette(
        backgroundTop: rgb("141118"), background: rgb("0F0D12"), surface: rgb("1C1721"), surfaceTop: rgb("292130"),
        surfaceContainerLow: rgb("211B27"), accent: rgb("AC7EFC"), accentSecondary: rgb("DCD0F0"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F2F1F3"), textSecondary: rgb("CCC6D2"),
        textTertiary: rgb("AB9FB7"), outline: rgb("574766"), divider: rgb("382E42"), widgetSurface: rgb("1C1721"),
        widgetOverlay: rgb("AC7EFC"), cardBorder: rgb("574766"), widgetBorder: rgb("574766"),
        notice: rgb("8DCDEC")
    )

    static let clay = AppPalette(
        backgroundTop: rgb("181311"), background: rgb("120E0D"), surface: rgb("211A18"), surfaceTop: rgb("2F2622"),
        surfaceContainerLow: rgb("261E1C"), accent: rgb("F3A086"), accentSecondary: rgb("EED9D3"), success: rgb("83D8B0"),
        warning: rgb("F6C879"), danger: rgb("F68B84"), textPrimary: rgb("F3F2F1"), textSecondary: rgb("D2C9C6"),
        textTertiary: rgb("B7A59F"), outline: rgb("655049"), divider: rgb("41342F"), widgetSurface: rgb("211A18"),
        widgetOverlay: rgb("F3A086"), cardBorder: rgb("655049"), widgetBorder: rgb("655049"),
        notice: rgb("8DCDEC")
    )

    static let deepBlueLight = AppPalette(
        backgroundTop: rgb("F0F1F5"), background: rgb("E0E2EB"), surface: rgb("F6F6F9"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("F0F1F5"), accent: rgb("274ECE"), accentSecondary: rgb("EAEDF5"), success: rgb("2D8F62"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("2D2F39"), textSecondary: rgb("4E515F"),
        textTertiary: rgb("5E6378"), outline: rgb("A9AEC6"), divider: rgb("D4D7E2"), widgetSurface: rgb("F6F6F9"),
        widgetOverlay: rgb("274ECE"), cardBorder: rgb("B6BACE"), widgetBorder: rgb("A3A8C2"),
        notice: rgb("1F88BD")
    )

    static let graphiteLight = AppPalette(
        backgroundTop: rgb("F2F2F3"), background: rgb("E4E5E7"), surface: rgb("F7F7F8"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("F2F2F3"), accent: rgb("4F5359"), accentSecondary: rgb("E8E9EB"), success: rgb("2F9364"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("2D3139"), textSecondary: rgb("4E545F"),
        textTertiary: rgb("5E6778"), outline: rgb("B4B6BB"), divider: rgb("DADBDD"), widgetSurface: rgb("F7F7F8"),
        widgetOverlay: rgb("4F5359"), cardBorder: rgb("BFC1C5"), widgetBorder: rgb("AFB1B6"),
        notice: rgb("1F8BC1")
    )

    static let warmSandLight = AppPalette(
        backgroundTop: rgb("F3F3F1"), background: rgb("E7E6E4"), surface: rgb("F8F8F7"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("F3F3F1"), accent: rgb("7F611F"), accentSecondary: rgb("F4F1EB"), success: rgb("2F9364"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("39352D"), textSecondary: rgb("5F5A4E"),
        textTertiary: rgb("6D6555"), outline: rgb("BDB9B3"), divider: rgb("DEDCD9"), widgetSurface: rgb("F8F8F7"),
        widgetOverlay: rgb("7F611F"), cardBorder: rgb("C6C3BE"), widgetBorder: rgb("B8B4AD"),
        notice: rgb("1F8BC1")
    )

    static let oceanBlueLight = AppPalette(
        backgroundTop: rgb("EFF3F5"), background: rgb("E0E7EB"), surface: rgb("F6F8F9"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("EFF3F5"), accent: rgb("216E92"), accentSecondary: rgb("EBF1F5"), success: rgb("2F9364"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("2D3539"), textSecondary: rgb("4E5A5F"),
        textTertiary: rgb("58676F"), outline: rgb("A8BDC7"), divider: rgb("D3DEE3"), widgetSurface: rgb("F6F8F9"),
        widgetOverlay: rgb("216E92"), cardBorder: rgb("B4C6CF"), widgetBorder: rgb("A2B8C3"),
        notice: rgb("1F8BC1")
    )

    static let irisLight = AppPalette(
        backgroundTop: rgb("F2F0F5"), background: rgb("E6E1EA"), surface: rgb("F7F6F9"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("F2F0F5"), accent: rgb("6427CE"), accentSecondary: rgb("EEEAF5"), success: rgb("2D8F62"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("332D39"), textSecondary: rgb("574E5F"),
        textTertiary: rgb("6E607B"), outline: rgb("B8ABC4"), divider: rgb("DBD5E2"), widgetSurface: rgb("F7F6F9"),
        widgetOverlay: rgb("6427CE"), cardBorder: rgb("C2B7CD"), widgetBorder: rgb("B2A5C0"),
        notice: rgb("1F88BD")
    )

    static let clayLight = AppPalette(
        backgroundTop: rgb("F4F1F0"), background: rgb("EAE3E1"), surface: rgb("F9F7F6"), surfaceTop: rgb("FFFFFF"),
        surfaceContainerLow: rgb("F4F1F0"), accent: rgb("A6482B"), accentSecondary: rgb("F4EDEB"), success: rgb("2F9364"),
        warning: rgb("B1740B"), danger: rgb("DA1E10"), textPrimary: rgb("39302D"), textSecondary: rgb("5F524E"),
        textTertiary: rgb("75625C"), outline: rgb("C3B2AC"), divider: rgb("E1D8D6"), widgetSurface: rgb("F9F7F6"),
        widgetOverlay: rgb("A6482B"), cardBorder: rgb("CCBDB8"), widgetBorder: rgb("BFACA6"),
        notice: rgb("1F8BC1")
    )

    // 最终（等价 Android palette()）色板：懒加载一次并缓存，避免每次
    // AppTheme.adaptive 求值都重复做 HSL/WCAG 计算。
    private static let deepBlueDerived = deepBlue.derived()
    private static let graphiteDerived = graphite.derived()
    private static let warmSandDerived = warmSand.derived()
    private static let oceanBlueDerived = oceanBlue.derived()
    private static let irisDerived = iris.derived()
    private static let clayDerived = clay.derived()
    private static let deepBlueLightDerived = deepBlueLight.derived()
    private static let graphiteLightDerived = graphiteLight.derived()
    private static let warmSandLightDerived = warmSandLight.derived()
    private static let oceanBlueLightDerived = oceanBlueLight.derived()
    private static let irisLightDerived = irisLight.derived()
    private static let clayLightDerived = clayLight.derived()

    static func resolve(_ settings: AppearanceSettings, mode: ThemeMode = .dark) -> AppPalette {
        if mode == .light {
            switch settings.themePreset {
            case .graphite: return .graphiteLightDerived
            case .warmSand: return .warmSandLightDerived
            case .deepBlue: return .deepBlueLightDerived
            case .oceanBlue: return .oceanBlueLightDerived
            case .iris: return .irisLightDerived
            case .clay: return .clayLightDerived
            }
        }
        switch settings.themePreset {
        case .graphite: return .graphiteDerived
        case .warmSand: return .warmSandDerived
        case .deepBlue: return .deepBlueDerived
        case .oceanBlue: return .oceanBlueDerived
        case .iris: return .irisDerived
        case .clay: return .clayDerived
        }
    }
}

@MainActor
enum AppTheme {
    /// 主题色缓存：每个 SwiftUI body 求值都会取一次 AppTheme.*，未缓存时
    /// 会反复做「两张调色板 + 动态 UIColor」的构造，滚动/动画时开销明显。
    /// key 里带上主题与明暗模式，切换主题后自动失效。
    private final class ColorCache {
        static let shared = ColorCache()
        private let lock = NSLock()
        private var storage: [String: Color] = [:]

        func color(_ key: String, build: () -> Color) -> Color {
            lock.lock()
            if let hit = storage[key] {
                lock.unlock()
                return hit
            }
            lock.unlock()
            let value = build()
            lock.lock()
            if storage.count > 96 { storage.removeAll(keepingCapacity: true) }
            storage[key] = value
            lock.unlock()
            return value
        }
    }

    private static func cacheKey(_ name: String) -> String {
        let settings = AppearanceStore.shared.settings
        return "\(settings.themePreset.rawValue)|\(settings.appearanceMode.rawValue)|\(name)"
    }

    private static func adaptive(
        _ name: String,
        _ keyPath: KeyPath<AppPalette, RGBColor>
    ) -> Color {
        let settings = AppearanceStore.shared.settings
        let dark = AppPalette.resolve(settings, mode: .dark)[keyPath: keyPath]
        let light = AppPalette.resolve(settings, mode: .light)[keyPath: keyPath]
        return ColorCache.shared.color(cacheKey(name)) {
            Color(uiColor: UIColor { traits in
                let mode = settings.appearanceMode.themeMode(
                    systemDark: traits.userInterfaceStyle == .dark
                )
                return mode == .light ? light.uiColor : dark.uiColor
            })
        }
    }

    static var backgroundTop: Color { adaptive("backgroundTop", \.backgroundTop) }
    static var background: Color { adaptive("background", \.background) }
    static var surface: Color { adaptive("surface", \.surface) }
    static var surfaceTop: Color { adaptive("surfaceTop", \.surfaceTop) }
    static var surfaceRaised: Color { adaptive("surfaceRaised", \.surfaceRaised) }
    static var accent: Color { adaptive("accent", \.accent) }
    static var onAccent: Color {
        let settings = AppearanceStore.shared.settings
        let dark = AppPalette.resolve(settings, mode: .dark).onAccent
        let light = AppPalette.resolve(settings, mode: .light).onAccent
        return ColorCache.shared.color(cacheKey("onAccent")) {
            Color(uiColor: UIColor { traits in
                let mode = settings.appearanceMode.themeMode(
                    systemDark: traits.userInterfaceStyle == .dark
                )
                return UIColor(mode == .light ? light : dark)
            })
        }
    }
    static var gold: Color {
        // 浅色用派生后的 accent（不再近白，均 >=4.5:1），深色用派生后的
        // accentSecondary（主题校准后的浅金色，而不是近白的 raw 值）。
        let settings = AppearanceStore.shared.settings
        let light = AppPalette.resolve(settings, mode: .light)
        let dark = AppPalette.resolve(settings, mode: .dark)
        return ColorCache.shared.color(cacheKey("gold")) {
            Color(uiColor: UIColor { traits in
                let mode = settings.appearanceMode.themeMode(
                    systemDark: traits.userInterfaceStyle == .dark
                )
                return (mode == .light ? light.accent : dark.accentSecondary).uiColor
            })
        }
    }
    static var success: Color { adaptive("success", \.success) }
    static var warning: Color { adaptive("warning", \.warning) }
    static var danger: Color { adaptive("danger", \.danger) }
    static var notice: Color { adaptive("notice", \.notice) }
    static var textPrimary: Color { adaptive("textPrimary", \.textPrimary) }
    static var textSecondary: Color { adaptive("textSecondary", \.textSecondary) }
    static var textTertiary: Color { adaptive("textTertiary", \.textTertiary) }
    static var outline: Color { adaptive("outline", \.outline) }
    static var divider: Color { adaptive("divider", \.divider) }
    static var widgetSurface: Color { adaptive("widgetSurface", \.widgetSurface) }
    static var widgetOverlay: Color { adaptive("widgetOverlay", \.widgetOverlay) }
    static var surfaceContainerLow: Color { adaptive("surfaceContainerLow", \.surfaceContainerLow) }
    static var cardBorder: Color { adaptive("cardBorder", \.cardBorder) }
    static var widgetBorder: Color { adaptive("widgetBorder", \.widgetBorder) }

    static var backgroundGradient: LinearGradient {
        LinearGradient(
            colors: [backgroundTop, background],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    static var cardGradient: LinearGradient {
        // v1.3：KeyPath 不能可靠指向计算属性，改为按 traits 显式取两套色板，
        // 深色仍用 surfaceTop/surface（零漂移），浅色用 surface/surfaceContainerLow。
        let settings = AppearanceStore.shared.settings
        let light = AppPalette.resolve(settings, mode: .light)
        let dark = AppPalette.resolve(settings, mode: .dark)
        let top = Color(uiColor: UIColor { traits in
            let mode = settings.appearanceMode.themeMode(
                systemDark: traits.userInterfaceStyle == .dark
            )
            return (mode == .light
                ? light.cardGradientTop : dark.cardGradientTop).uiColor
        })
        let bottom = Color(uiColor: UIColor { traits in
            let mode = settings.appearanceMode.themeMode(
                systemDark: traits.userInterfaceStyle == .dark
            )
            return (mode == .light
                ? light.cardGradientBottom : dark.cardGradientBottom).uiColor
        })
        return LinearGradient(colors: [top, bottom], startPoint: .top, endPoint: .bottom)
    }

    static func accent(for _: HomeWidgetCategory?) -> Color {
        accent
    }
}

struct AppearanceBackgroundView: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let settings = appearance.settings
        let palette = appearance.palette(for: colorScheme)
        let mode = settings.appearanceMode.themeMode(systemDark: colorScheme == .dark)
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
                        mode == .light
                            ? Color.white.opacity(DesignTokens.Opacity.scrimImageLight)
                            : Color.black.opacity(DesignTokens.Opacity.scrimImage)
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
