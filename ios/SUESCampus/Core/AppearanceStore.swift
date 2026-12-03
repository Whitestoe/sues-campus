import ImageIO
import SwiftUI
import UIKit

enum BackgroundMode: String, Codable, CaseIterable {
    case THEME
    case SOLID
    case IMAGE
}

enum ThemePreset: String, Codable, CaseIterable, Identifiable {
    case deepBlue = "deep_blue"
    case amoledBlack = "amoled_black"
    case forestGreen = "forest_green"
    case warmAmber = "warm_amber"
    case coolViolet = "cool_violet"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .deepBlue: "Deep Blue"
        case .amoledBlack: "AMOLED Black"
        case .forestGreen: "Forest Green"
        case .warmAmber: "Warm Amber"
        case .coolViolet: "Cool Violet"
        }
    }
}

enum WidgetAccent: String, Codable, CaseIterable, Identifiable {
    case theme
    case blue
    case violet
    case teal
    case gold

    var id: String { rawValue }

    var label: String {
        switch self {
        case .theme: "跟随主题"
        case .blue: "蓝色"
        case .violet: "紫色"
        case .teal: "青绿"
        case .gold: "金色"
        }
    }
}

enum HomeWidgetCategory: String, CaseIterable, Identifiable {
    case STUDY
    case CAMPUS
    case ACADEMIC

    var id: String { rawValue }

    var title: String {
        switch self {
        case .STUDY: "学习规划"
        case .CAMPUS: "校园生活"
        case .ACADEMIC: "学业数据"
        }
    }
}

enum AppearanceFiles {
    static let directory = "Appearance"
    static let background = "background.jpg"
}

struct AppearanceSettings: Codable {
    var schemaVersion = 1
    var themePreset: ThemePreset = .deepBlue
    var customAccent: String?
    var backgroundMode: BackgroundMode = .THEME
    var solidColor: String?
    var imagePath: String?
    var imageScale = 1.05
    var imageOffsetX = 0.0
    var imageOffsetY = 0.0
    var dimAmount = 0.48
    var blurRadius = 0.0
    var widgetOpacity = 0.92
    var widgetCategoryThemes: [String: String] = [:]

    init() {}

    private enum CodingKeys: String, CodingKey {
        case schemaVersion, themePreset, customAccent, backgroundMode, solidColor
        case imagePath, imageScale, imageOffsetX, imageOffsetY, dimAmount, blurRadius
        case widgetOpacity, widgetCategoryThemes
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
        customAccent = try container.decodeIfPresent(String.self, forKey: .customAccent)
        backgroundMode = (try? container.decode(BackgroundMode.self, forKey: .backgroundMode))
            ?? defaults.backgroundMode
        solidColor = try container.decodeIfPresent(String.self, forKey: .solidColor)
        imagePath = try container.decodeIfPresent(String.self, forKey: .imagePath)
        imageScale = try container.decodeIfPresent(Double.self, forKey: .imageScale)
            ?? defaults.imageScale
        imageOffsetX = try container.decodeIfPresent(Double.self, forKey: .imageOffsetX)
            ?? defaults.imageOffsetX
        imageOffsetY = try container.decodeIfPresent(Double.self, forKey: .imageOffsetY)
            ?? defaults.imageOffsetY
        dimAmount = try container.decodeIfPresent(Double.self, forKey: .dimAmount)
            ?? defaults.dimAmount
        blurRadius = try container.decodeIfPresent(Double.self, forKey: .blurRadius)
            ?? defaults.blurRadius
        widgetOpacity = try container.decodeIfPresent(Double.self, forKey: .widgetOpacity)
            ?? defaults.widgetOpacity
        widgetCategoryThemes = try container.decodeIfPresent(
            [String: String].self,
            forKey: .widgetCategoryThemes
        ) ?? defaults.widgetCategoryThemes
        self = normalized()
    }

    func normalized() -> AppearanceSettings {
        var value = self
        value.schemaVersion = 1
        value.customAccent = Self.normalizedColor(customAccent)
        value.solidColor = Self.normalizedColor(solidColor)
        value.imagePath = imagePath == AppearanceFiles.background ? imagePath : nil
        if value.backgroundMode == .IMAGE && value.imagePath == nil {
            value.backgroundMode = .THEME
        }
        value.imageScale = imageScale.clamped(to: 1...3)
        value.imageOffsetX = imageOffsetX.clamped(to: -1...1)
        value.imageOffsetY = imageOffsetY.clamped(to: -1...1)
        value.dimAmount = dimAmount.clamped(to: 0.20...0.75)
        value.blurRadius = blurRadius.clamped(to: 0...25)
        value.widgetOpacity = widgetOpacity.clamped(to: 0.55...1)
        value.widgetCategoryThemes = widgetCategoryThemes.reduce(into: [String: String]()) { result, item in
            guard HomeWidgetCategory(rawValue: item.key) != nil,
                  let accent = WidgetAccent(rawValue: item.value),
                  accent != .theme else { return }
            result[item.key] = item.value
        }
        return value
    }

    private static func normalizedColor(_ value: String?) -> String? {
        guard var text = value?.trimmingCharacters(in: .whitespacesAndNewlines),
              text.hasPrefix("#") else { return nil }
        text.removeFirst()
        guard text.count == 6, UInt32(text, radix: 16) != nil else { return nil }
        return "#\(text.uppercased())"
    }
}

private extension Double {
    func clamped(to range: ClosedRange<Double>) -> Double {
        min(max(self, range.lowerBound), range.upperBound)
    }
}

enum AppearanceStoreError: LocalizedError {
    case invalidImage
    case imageTooLarge
    case exportFailed

    var errorDescription: String? {
        switch self {
        case .invalidImage: "无法识别这张图片"
        case .imageTooLarge: "图片超过 30 MB 或压缩后仍超过 3 MB"
        case .exportFailed: "图片处理失败，请换一张重试"
        }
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
        AppPalette.resolve(settings)
    }

    var effectiveWidgetOpacity: Double {
        let requested = settings.widgetOpacity
        let imageSafety = settings.backgroundMode == .IMAGE &&
            (settings.dimAmount < 0.30 || requested < 0.70)
        return imageSafety ? max(requested, 0.78) : requested
    }

    func binding<Value>(for keyPath: WritableKeyPath<AppearanceSettings, Value>) -> Binding<Value> {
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

    func importImage(data source: Data) async throws {
        guard !source.isEmpty else { throw AppearanceStoreError.invalidImage }
        guard source.count <= 30 * 1_024 * 1_024 else {
            throw AppearanceStoreError.imageTooLarge
        }
        let data = try await Task.detached(priority: .userInitiated) {
            try Self.downsampledJPEG(from: source)
        }.value
        guard let image = UIImage(data: data) else {
            throw AppearanceStoreError.invalidImage
        }
        let fileURL = Self.backgroundFileURL
        try FileManager.default.createDirectory(
            at: fileURL.deletingLastPathComponent(),
            withIntermediateDirectories: true,
            attributes: nil
        )
        try data.write(to: fileURL, options: .atomic)
        backgroundImage = image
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
        try? FileManager.default.removeItem(at: Self.imageDirectory)
        settings = AppearanceSettings()
        backgroundImage = nil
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
        guard FileManager.default.fileExists(atPath: backgroundFileURL.path) else { return nil }
        return UIImage(contentsOfFile: backgroundFileURL.path)
    }

    private static var imageDirectory: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent(AppearanceFiles.directory, isDirectory: true)
    }

    private static var backgroundFileURL: URL {
        imageDirectory.appendingPathComponent(AppearanceFiles.background, isDirectory: false)
    }

    nonisolated private static func downsampledJPEG(from data: Data) throws -> Data {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else {
            throw AppearanceStoreError.invalidImage
        }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: 2_048,
        ]
        guard let thumbnail = CGImageSourceCreateThumbnailAtIndex(
            source,
            0,
            options as CFDictionary
        ) else {
            throw AppearanceStoreError.invalidImage
        }
        let image = UIImage(cgImage: thumbnail)
        let qualities: [CGFloat] = [0.82, 0.70, 0.58, 0.46]
        for quality in qualities {
            guard let encoded = image.jpegData(compressionQuality: quality) else {
                throw AppearanceStoreError.exportFailed
            }
            if encoded.count <= 3 * 1_024 * 1_024 {
                return encoded
            }
        }
        throw AppearanceStoreError.imageTooLarge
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
