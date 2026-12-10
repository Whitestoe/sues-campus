// AUTO-GENERATED from shared/design-tokens.json. Do not edit by hand.
// Change the value in the JSON, then run tools/generate-design-tokens.ps1 (Android is the baseline).

import SwiftUI

enum GeneratedDesignTokens {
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
        static let pagePaddingWide: CGFloat = 24
        static let pagePaddingMedium: CGFloat = 20
        static let pagePaddingCompact: CGFloat = 16
        static let pagePaddingWideThreshold: CGFloat = 600
        static let pagePaddingMediumThreshold: CGFloat = 412

        static func pagePadding(width: CGFloat) -> CGFloat {
            if width >= 600 { return 24 }
            if width >= 412 { return 20 }
            return 16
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
        static let pill: CGFloat = 999
        static let accentBar: CGFloat = 2
        static let chip: CGFloat = 8
        static let control: CGFloat = 12
        static let sidebarItem: CGFloat = 12
        static let entryTile: CGFloat = 16
        static let iconContainer: CGFloat = 16
        static let sectionCard: CGFloat = 24
        static let widgetCard: CGFloat = 24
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
        static let sidebarItem: CGFloat = 13
        static let sidebarHeaderTitle: CGFloat = 20
        static let sidebarHeaderSubtitle: CGFloat = 11
        static let topBarTitle: CGFloat = 19
        static let topBarSubtitle: CGFloat = 12
        static let topBarAction: CGFloat = 12
        static let minPointSize: CGFloat = 12
    }
    enum Elevation {
        struct Level {
            let ambient: Double
            let key: Double
            let blur: CGFloat
            let y: CGFloat
        }

        static let level0 = Level(ambient: 0, key: 0, blur: 0, y: 0)
        static let level1 = Level(ambient: 0.1, key: 0.06, blur: 6, y: 0)
        static let level2 = Level(ambient: 0.16, key: 0.1, blur: 14, y: 0)
        static let level3 = Level(ambient: 0.2, key: 0.14, blur: 24, y: 0)
    }
    enum Opacity {
        static let widgetMin: Double = 0.5
        static let widgetMax: Double = 1
        static let widgetDefault: Double = 0.92
        static let imageModeFloor: Double = 0.5
        static let imageModeFloorLight: Double = 0.5
        static let sectionCardDefault: Double = 1
        static let hairline: Double = 0.12
        static let borderAlphaLight: Double = 1
        static let hairlineLight: Double = 0.14
        static let topHighlight: Double = 0.1
        static let topHighlightLight: Double = 0.7
        static let shadowScaleLight: Double = 0.6
        static let scrimImage: Double = 0.48
        static let scrimImageLight: Double = 0.24
        static let scrimModal: Double = 0.52
        static let statePressed: Double = 0.12
        static let stateDisabled: Double = 0.38
        static let stateDragging: Double = 0.62
        static let stateSelected: Double = 0.14
    }
    enum Motion {
        static let micro: TimeInterval = 0.1
        static let short: TimeInterval = 0.2
        static let standard: TimeInterval = 0.3
        static let page: TimeInterval = 0.4
        static let theme: TimeInterval = 0.22
        static let appear: TimeInterval = 0.2
        static let dismiss: TimeInterval = 0.16
        static let scrim: TimeInterval = 0.2
        static let stateSwap: TimeInterval = 0.2
    }
    enum Touch {
        static let minTarget: CGFloat = 44
    }
    enum Layout {
        static let sidebarBreakpoint: CGFloat = 840
        static let sidebarWidthNarrow: CGFloat = 128
        static let sidebarWidthCompact: CGFloat = 136
        static let sidebarWidthMedium: CGFloat = 144
        static let sidebarWidthWide: CGFloat = 152
        static let sidebarWidthNarrowMax: CGFloat = 360
        static let sidebarWidthCompactMax: CGFloat = 600
        static let sidebarWidthMediumMax: CGFloat = 840
        static let sidebarPanelCorner: CGFloat = 28
        static let sidebarItemSpacing: CGFloat = 6
        static let sidebarListPadding: CGFloat = 12
        static let sidebarHeaderPadding: CGFloat = 20
        static let gridBreakpoint4: CGFloat = 840
        static let gridBreakpoint3: CGFloat = 600

        static func sidebarWidth(screenWidth: CGFloat) -> CGFloat {
            if screenWidth < 360 { return 128 }
            if screenWidth < 600 { return 136 }
            if screenWidth < 840 { return 144 }
            return 152
        }

        static func homeColumns(contentWidth: CGFloat) -> Int {
            if contentWidth >= 840 { return 4 }
            if contentWidth >= 600 { return 3 }
            return 2
        }
    }
    enum Widget {
        static let screenPadding: CGFloat = 16
        static let cardPadding: CGFloat = 12
        static let titleRowHeight: CGFloat = 20
        static let accentBarWidth: CGFloat = 3
        static let accentBarHeight: CGFloat = 11
        static let meterHeight: CGFloat = 2
        static let deleteButtonSize: CGFloat = 26
        static let widePrimaryFraction: CGFloat = 0.6
        static let heightCompactMax: CGFloat = 150
        static let heightCompact: CGFloat = 224
        static let heightMediumMax: CGFloat = 190
        static let heightMedium: CGFloat = 212
        static let heightDefault: CGFloat = 196
    }
}
