import SwiftUI

enum AppTheme {
    static let backgroundTop = Color(red: 0.043, green: 0.106, blue: 0.180)
    static let background = Color(red: 0.020, green: 0.043, blue: 0.075)
    static let surface = Color(red: 0.059, green: 0.118, blue: 0.180)
    static let surfaceTop = Color(red: 0.090, green: 0.160, blue: 0.243)
    static let surfaceRaised = Color(red: 0.114, green: 0.216, blue: 0.322)
    static let accent = Color(red: 0.361, green: 0.722, blue: 1.0)
    static let gold = Color(red: 1.0, green: 0.788, blue: 0.471)
    static let success = Color(red: 0.388, green: 0.839, blue: 0.698)
    static let danger = Color(red: 1.0, green: 0.498, blue: 0.439)
    static let textPrimary = Color(red: 0.945, green: 0.969, blue: 0.992)
    static let textSecondary = Color(red: 0.647, green: 0.729, blue: 0.800)
    static let textTertiary = Color(red: 0.478, green: 0.569, blue: 0.651)
    static let divider = Color.white.opacity(0.08)

    static var backgroundGradient: LinearGradient {
        LinearGradient(
            colors: [backgroundTop, background],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }

    static var cardGradient: LinearGradient {
        LinearGradient(
            colors: [surfaceTop, surface],
            startPoint: .top,
            endPoint: .bottom
        )
    }
}

extension View {
    func appScreen() -> some View {
        scrollContentBackground(.hidden)
            .background(AppTheme.backgroundGradient.ignoresSafeArea())
    }
}
