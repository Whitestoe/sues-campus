import SwiftUI
import UIKit

enum DesignTokens {
    enum Space {
        static let xxs: CGFloat = 4
        static let xs: CGFloat = 8
        static let sm: CGFloat = 12
        static let md: CGFloat = 16
        static let lg: CGFloat = 20
        static let xl: CGFloat = 24
        static let xxl: CGFloat = 32
        static let section: CGFloat = 40
        static let gridGap: CGFloat = 12
        static let safeAreaBottom: CGFloat = 24

        static func pagePadding(width: CGFloat) -> CGFloat {
            width >= 600 ? 24 : (width >= 412 ? 20 : 16)
        }
    }

    enum Radius {
        static let xs: CGFloat = 4
        static let sm: CGFloat = 8
        static let md: CGFloat = 12
        static let lg: CGFloat = 16
        static let xl: CGFloat = 20
        static let card: CGFloat = 24
        static let sheet: CGFloat = 28

        static let accentBar = xs
        static let chip = sm
        static let control = md
        static let sidebarItem = md
        static let entryTile = lg
        static let iconContainer = lg
        static let sectionCard = card
        static let widgetCard = card
    }

    enum Typography {
        static let pageTitle: CGFloat = 19
        static let pageSubtitle: CGFloat = 12
        static let sectionTitle: CGFloat = 15
        static let widgetTitle: CGFloat = 13
        static let widgetBadge: CGFloat = 12
        static let widgetPrimaryCompact: CGFloat = 30
        static let widgetPrimaryWide: CGFloat = 34
        static let widgetUnit: CGFloat = 13
        static let widgetSecondary: CGFloat = 13
        static let widgetTertiary: CGFloat = 12
        static let widgetAction: CGFloat = 13
        static let entryName: CGFloat = 13
        static let entryStatus: CGFloat = 12
        static let minPointSize: CGFloat = 12
        static let widgetPadding: CGFloat = 12
        static let titleRowHeight: CGFloat = 20
        static let innerGapTight: CGFloat = 4
        static let innerGapNormal: CGFloat = 8
        static let maxLinesEntryName = 2
        static let maxLinesPrimaryValue = 2
    }

    enum Elevation {
        struct Level {
            let ambient: Double
            let key: Double
            let radius: CGFloat
            let y: CGFloat
        }

        // Android Compose shadow 没有 y 偏移；iOS 若保留 2/6/12 会让卡片看起来更「浮」，
        // 与安卓的平面观感不一致，这里统一为 0。
        static let level0 = Level(ambient: 0, key: 0, radius: 0, y: 0)
        static let level1 = Level(ambient: 0.10, key: 0.06, radius: 6, y: 0)
        static let level2 = Level(ambient: 0.16, key: 0.10, radius: 14, y: 0)
        static let level3 = Level(ambient: 0.20, key: 0.14, radius: 24, y: 0)
    }

    enum Opacity {
        static let widgetMin = 0.5
        static let widgetMax = 1.0
        static let widgetDefault = 0.92
        // 图片模式的背景像素不可控：半透明卡面叠在任意亮/暗照片上时，
        // 即使调色板对纯色 surface 达到 4.5:1，最终文字对比度也无法静态保证。
        // 图片模式下卡面保持不透明，自定义图片仍可见于页面留白与组件间隙。
        // 这是有意比 Android 的 0.5 下限更严格的可访问性取舍。
        static let imageModeFloor = 1.0
        static let imageModeFloorLight = 1.0
        static let sectionCardDefault = 1.0
        static let hairline = 0.12
        // v1.3：浅色描边改为不透明最终色，不再用 0.14 alpha 冲淡。
        // hairlineLight 保留为历史常量，surfaceSpec 已不再引用。
        static let borderAlphaLight = 1.0
        static let hairlineLight = 0.14
        static let topHighlight = 0.10
        static let topHighlightLight = 0.70
        static let shadowScaleLight = 0.60
        static let scrimImage = 0.48
        static let scrimImageLight = 0.24
        static let scrimModal = 0.52
        static let statePressed = 0.12
        static let stateDisabled = 0.38
        static let stateDragging = 0.62
        static let stateSelected = 0.14
    }

    enum Motion {
        static let micro: TimeInterval = 0.10
        static let short: TimeInterval = 0.20
        static let standard: TimeInterval = 0.30
        static let page: TimeInterval = 0.40
        static let theme: TimeInterval = 0.22
        static let appear: TimeInterval = 0.20
        static let dismiss: TimeInterval = 0.16
        static let scrim: TimeInterval = 0.20
        static let stateSwap: TimeInterval = 0.20
        static let autoScrollEdge: CGFloat = 48
    }

    enum Touch {
        static let minTarget: CGFloat = 44
    }

    // v1.3 侧栏宽度（SUES_UI_FIX_AGENT_HANDOFF.md §4.1）
    enum Layout {
        static let sidebarPersistentPt: CGFloat = 140
        static let sidebarOverlayMaxPt: CGFloat = 148
        static let sidebarOverlayWidthRatio: CGFloat = 0.52

        // 浮层不超过 148pt，且不超过屏宽 52%；常驻侧栏固定 140pt
        static func sidebarOverlayWidth(totalWidth: CGFloat) -> CGFloat {
            min(sidebarOverlayMaxPt, totalWidth * sidebarOverlayWidthRatio)
        }
    }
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
        level = DesignTokens.Elevation.level1
        radius = DesignTokens.Radius.sectionCard
    case .entryTile:
        level = DesignTokens.Elevation.level1
        radius = DesignTokens.Radius.entryTile
    case .widget:
        level = DesignTokens.Elevation.level2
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
        shadowRadius: level.radius,
        shadowY: level.y,
        shadowAlpha: level.ambient * shadowScale,
        surfaceOpacity: baseOpacity,
        mode: mode
    )
}
