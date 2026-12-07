import SwiftUI

@main
struct SUESCampusApp: App {
    @StateObject private var store = AppStore()
    @StateObject private var appearance = AppearanceStore.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .environmentObject(appearance)
                .preferredColorScheme(preferredColorScheme)
        }
    }

    private var preferredColorScheme: ColorScheme? {
        switch appearance.settings.appearanceMode {
        case .SYSTEM: nil
        case .LIGHT: .light
        case .DARK: .dark
        }
    }
}
