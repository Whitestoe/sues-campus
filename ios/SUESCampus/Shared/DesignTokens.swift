import SwiftUI
import UIKit

/// iOS 对外只暴露一套令牌名字，值全部来自共享 JSON 生成的类型。
/// 旧的双份手写数值已移除，避免生成值与运行时值再次漂移。
enum DesignTokens {
    typealias Space = GeneratedDesignTokens.Space
    typealias Radius = GeneratedDesignTokens.Radius
    typealias Typography = GeneratedDesignTokens.Typography
    typealias Elevation = GeneratedDesignTokens.Elevation
    typealias Opacity = GeneratedDesignTokens.Opacity
    typealias Motion = GeneratedDesignTokens.Motion
    typealias Touch = GeneratedDesignTokens.Touch
}

extension GeneratedDesignTokens.Typography {
    static let widgetPadding = GeneratedDesignTokens.Widget.cardPadding
    static let titleRowHeight = GeneratedDesignTokens.Widget.titleRowHeight
    static let innerGapTight = GeneratedDesignTokens.Space.xxs
    static let innerGapNormal = GeneratedDesignTokens.Space.xs
    static let maxLinesEntryName = 2
    static let maxLinesPrimaryValue = 2
}

enum ThemeMode {
    case dark
    case light
}

enum SurfaceKind {
    case sectionCard
    case widget
    case entryTile
    case sheet
}

struct SurfaceSpec {
    let colors: [Color]
    let cornerRadius: CGFloat
    let strokeColor: Color
    let strokeAlpha: Double
    let shadowColor: Color
    let shadowRadius: CGFloat
    let shadowY: CGFloat
    let shadowAlpha: Double
    let surfaceOpacity: Double
    let mode: ThemeMode
}

@MainActor
func surfaceSpec(
    _ kind: SurfaceKind,
    appearance: AppearanceStore,
    palette: AppPalette,
    mode: ThemeMode
) -> SurfaceSpec {
    let isComponent = kind == .widget || kind == .entryTile
    let baseOpacity: Double
    switch kind {
    case .sheet:
        baseOpacity = DesignTokens.Opacity.sectionCardDefault
    case .sectionCard:
        baseOpacity = appearance.effectiveWidgetOpacity(for: mode)
    case .widget, .entryTile:
        baseOpacity = appearance.effectiveWidgetOpacity(for: mode)
    }
    let level: DesignTokens.Elevation.Level
    let radius: CGFloat
    switch kind {
    case .sectionCard:
        level = DesignTokens.Elevation.level0
        radius = DesignTokens.Radius.sectionCard
    case .entryTile:
        level = DesignTokens.Elevation.level0
        radius = DesignTokens.Radius.entryTile
    case .widget:
        level = DesignTokens.Elevation.level0
        radius = DesignTokens.Radius.widgetCard
    case .sheet:
        level = DesignTokens.Elevation.level3
        radius = DesignTokens.Radius.sheet
    }
    let shadowScale = mode == .light ? DesignTokens.Opacity.shadowScaleLight : 1
    return SurfaceSpec(
        colors: [palette.surfaceRaised.color, palette.surface.color],
        cornerRadius: radius,
        // 结构描边始终使用主题中性边框，强调色只用于交互和指示元素。
        strokeColor: mode == .light
            ? (isComponent ? palette.widgetBorder : palette.cardBorder).color
            : (isComponent ? palette.widgetBorder : palette.outline).color,
        strokeAlpha: mode == .light
            ? DesignTokens.Opacity.borderAlphaLight
            : DesignTokens.Opacity.hairline,
        shadowColor: .black,
        shadowRadius: level.blur,
        shadowY: level.y,
        shadowAlpha: level.ambient * shadowScale,
        surfaceOpacity: baseOpacity,
        mode: mode
    )
}
