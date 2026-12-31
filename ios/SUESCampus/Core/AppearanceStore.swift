import SwiftUI
import UIKit

enum BackgroundMode: String, Codable, CaseIterable {
    case THEME
    case SOLID
    case IMAGE
}

enum AppearanceMode: String, Codable, CaseIterable, Identifiable {
    case SYSTEM
    case LIGHT
    case DARK

    var id: String { rawValue }

    var label: String {
        switch self {
        case .SYSTEM: L10n.text("跟随系统")
        case .LIGHT: L10n.text("浅色")
        case .DARK: L10n.text("深色")
        }
    }

    func themeMode(systemDark: Bool) -> ThemeMode {
        switch self {
        case .SYSTEM: systemDark ? .dark : .light
        case .LIGHT: .light
        case .DARK: .dark
        }
    }
}

enum ThemePreset: String, Codable, CaseIterable, Identifiable {
    case graphite = "amoled_black"
    case warmSand = "warm_sand"
    case deepBlue = "deep_blue"
    case oceanBlue = "ocean_blue"
    case iris = "iris"
    case clay = "clay"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .graphite: L10n.text("石墨")
        case .warmSand: L10n.text("暖沙")
        case .deepBlue: L10n.text("靛蓝")
        case .oceanBlue: L10n.text("雾蓝")
        case .iris: L10n.text("鸢尾")
        case .clay: L10n.text("陶土")
        }
    }

    init(from decoder: Decoder) throws {
        let raw = try decoder.singleValueContainer().decode(String.self)
        switch raw {
        case Self.warmSand.rawValue, "warm_amber":
            self = .warmSand
        case Self.deepBlue.rawValue:
            self = .deepBlue
        case Self.oceanBlue.rawValue, "forest_green":
            self = .oceanBlue
        case Self.iris.rawValue, "cool_violet":
            self = .iris
        case Self.clay.rawValue:
            self = .clay
        default:
            self = .graphite
        }
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(rawValue)
    }
}

enum HomeWidgetCategory: String, CaseIterable, Identifiable {
    case STUDY
    case CAMPUS
    case ACADEMIC

    var id: String { rawValue }

    var title: String {
        switch self {
        case .STUDY: L10n.text("学习规划")
        case .CAMPUS: L10n.text("校园生活")
        case .ACADEMIC: L10n.text("学业数据")
        }
    }
}

enum AppearanceFiles {
    static let directory = "Appearance"
    static let background = "background.jpg"
}

struct AppearanceSettings: Codable {
    static let minimumBackgroundScrim = 0.24

    var schemaVersion = 1
    var themePreset: ThemePreset = .graphite
    var appearanceMode: AppearanceMode = .SYSTEM
    var backgroundMode: BackgroundMode = .THEME
    var imagePath: String?
    var blurRadius = 0.0
    var widgetOpacity = 0.92
    var backgroundScrim = DesignTokens.Opacity.scrimImage

    init() {}

    init(themePreset: ThemePreset) {
        self.themePreset = themePreset
    }

    private enum CodingKeys: String, CodingKey {
        case schemaVersion, themePreset, appearanceMode, backgroundMode, imagePath, blurRadius
        case widgetOpacity, backgroundScrim
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let defaults = AppearanceSettings()
        let version = try container.decodeIfPresent(Int.self, forKey: .schemaVersion) ?? 1
        guard version == 1 else {
            self = defaults
            return
        }
        schemaVersion = version
        themePreset = (try? container.decode(ThemePreset.self, forKey: .themePreset))
            ?? defaults.themePreset
        appearanceMode = (
            try? container.decode(AppearanceMode.self, forKey: .appearanceMode)
        ) ?? defaults.appearanceMode
        backgroundMode = (
            try? container.decode(BackgroundMode.self, forKey: .backgroundMode)
        ) ?? defaults.backgroundMode
        imagePath = try container.decodeIfPresent(String.self, forKey: .imagePath)
        blurRadius = try container.decodeIfPresent(Double.self, forKey: .blurRadius)
            ?? defaults.blurRadius
        widgetOpacity = try container.decodeIfPresent(Double.self, forKey: .widgetOpacity)
            ?? defaults.widgetOpacity
        backgroundScrim = try container.decodeIfPresent(Double.self, forKey: .backgroundScrim)
            ?? defaults.backgroundScrim
        self = normalized()
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encode(schemaVersion, forKey: .schemaVersion)
        try container.encode(themePreset, forKey: .themePreset)
        try container.encode(appearanceMode, forKey: .appearanceMode)
        try container.encode(backgroundMode, forKey: .backgroundMode)
        try container.encodeIfPresent(imagePath, forKey: .imagePath)
        try container.encode(blurRadius, forKey: .blurRadius)
        try container.encode(widgetOpacity, forKey: .widgetOpacity)
        try container.encode(backgroundScrim, forKey: .backgroundScrim)
    }

    func normalized() -> AppearanceSettings {
        var value = self
        value.schemaVersion = 1
        value.imagePath = imagePath == AppearanceFiles.background ? imagePath : nil
        if value.backgroundMode == .SOLID {
            value.backgroundMode = .THEME
        }
        if value.backgroundMode == .IMAGE && value.imagePath == nil {
            value.backgroundMode = .THEME
        }
        value.blurRadius = blurRadius.isFinite
            ? min(max(blurRadius, 0), 24)
            : 0
        value.widgetOpacity = widgetOpacity.isFinite
            ? min(max(widgetOpacity, DesignTokens.Opacity.widgetMin), 1)
            : 0.92
        value.backgroundScrim = backgroundScrim.isFinite
            ? min(max(backgroundScrim, Self.minimumBackgroundScrim), 1)
            : DesignTokens.Opacity.scrimImage
        return value
    }
}

@MainActor
final class AppearanceStore: ObservableObject {
    static let shared = AppearanceStore()

    @Published private(set) var settings: AppearanceSettings
    @Published private(set) var backgroundImage: UIImage?

    private let defaultsKey = "ios-appearance-settings-v1"

    private init() {
        settings = Self.loadSettings()
        backgroundImage = Self.loadBackgroundImage()
    }

    var palette: AppPalette {
        AppPalette.resolve(settings, mode: .dark)
    }

    func palette(for scheme: ColorScheme) -> AppPalette {
        AppPalette.resolve(
            settings,
            mode: settings.appearanceMode.themeMode(systemDark: scheme == .dark)
        )
    }

    var effectiveWidgetOpacity: Double {
        effectiveWidgetOpacity(for: .dark)
    }

    func effectiveWidgetOpacity(for mode: ThemeMode) -> Double {
        let base = min(max(settings.widgetOpacity, DesignTokens.Opacity.widgetMin),
                       DesignTokens.Opacity.widgetMax)
        guard settings.backgroundMode == .IMAGE else { return base }
        let floor = mode == .light
            ? DesignTokens.Opacity.imageModeFloorLight
            : DesignTokens.Opacity.imageModeFloor
        return max(base, floor)
    }

    func binding<Value>(
        for keyPath: WritableKeyPath<AppearanceSettings, Value>
    ) -> Binding<Value> {
        Binding(
            get: { self.settings[keyPath: keyPath] },
            set: { value in self.update { $0[keyPath: keyPath] = value } }
        )
    }

    func update(_ change: (inout AppearanceSettings) -> Void) {
        var updated = settings
        change(&updated)
        settings = updated.normalized()
        persist()
    }

    func importImage(_ image: UIImage) async throws {
        let data = try await Task.detached(priority: .userInitiated) {
            try ImageProcessing.compressedData(from: image)
        }.value
        guard let storedImage = UIImage(data: data) else {
            throw ImageProcessingError.invalidImage
        }
        // 图片通常 1-3MB，落盘不要阻塞主线程。
        let target = Self.backgroundFileURL
        try await Task.detached(priority: .userInitiated) {
            try FileManager.default.createDirectory(
                at: target.deletingLastPathComponent(),
                withIntermediateDirectories: true,
                attributes: nil
            )
            try data.write(to: target, options: .atomic)
        }.value
        backgroundImage = storedImage
        update {
            $0.imagePath = AppearanceFiles.background
            $0.backgroundMode = .IMAGE
        }
    }

    func removeImage() {
        try? FileManager.default.removeItem(at: Self.backgroundFileURL)
        backgroundImage = nil
        update {
            $0.imagePath = nil
            if $0.backgroundMode == .IMAGE {
                $0.backgroundMode = .THEME
            }
        }
    }

    func resetToDefaults() {
        let preservedImage = backgroundImage
        let keepImage = settings.imagePath == AppearanceFiles.background &&
            FileManager.default.fileExists(atPath: Self.backgroundFileURL.path)
        var reset = AppearanceSettings()
        if keepImage {
            reset.imagePath = AppearanceFiles.background
            reset.backgroundMode = .IMAGE
        }
        settings = reset.normalized()
        backgroundImage = keepImage ? preservedImage : nil
        persist()
    }

    func clear() {
        UserDefaults.standard.removeObject(forKey: defaultsKey)
        try? FileManager.default.removeItem(at: Self.imageDirectory)
        settings = AppearanceSettings()
        backgroundImage = nil
    }

    private func persist() {
        guard let data = try? JSONEncoder().encode(settings) else { return }
        UserDefaults.standard.set(data, forKey: defaultsKey)
    }

    private static func loadSettings() -> AppearanceSettings {
        guard let data = UserDefaults.standard.data(forKey: "ios-appearance-settings-v1"),
              var settings = try? JSONDecoder().decode(AppearanceSettings.self, from: data) else {
            return AppearanceSettings()
        }
        if settings.imagePath != nil,
           !FileManager.default.fileExists(atPath: backgroundFileURL.path) {
            settings.imagePath = nil
            if settings.backgroundMode == .IMAGE {
                settings.backgroundMode = .THEME
            }
        }
        return settings.normalized()
    }

    private static func loadBackgroundImage() -> UIImage? {
        guard FileManager.default.fileExists(atPath: backgroundFileURL.path) else {
            return nil
        }
        return UIImage(contentsOfFile: backgroundFileURL.path)
    }

    private static var imageDirectory: URL {
        let base = FileManager.default.urls(
            for: .applicationSupportDirectory,
            in: .userDomainMask
        ).first ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent(AppearanceFiles.directory, isDirectory: true)
    }

    private static var backgroundFileURL: URL {
        imageDirectory.appendingPathComponent(AppearanceFiles.background, isDirectory: false)
    }
}

extension HomeWidgetKind {
    var category: HomeWidgetCategory {
        switch self {
        case .nextClassCompact, .nextClassWide, .learningCompact, .learningWide,
             .examCompact, .examWide:
            .STUDY
        case .campusCardCompact, .campusCardWide, .ujingCompact, .ujingWide:
            .CAMPUS
        case .gradesCompact, .gradesWide:
            .ACADEMIC
        }
    }
}
