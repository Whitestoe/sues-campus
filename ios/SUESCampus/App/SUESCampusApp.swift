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
                .preferredColorScheme(.dark)
        }
    }
}
