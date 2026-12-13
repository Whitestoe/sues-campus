import Foundation

/// CI 截图模式：用启动参数把界面固定到某一页并注入演示数据，方便在模拟器里
/// 逐页截图做「iOS ↔ Android」视觉对照。只在显式传参时生效，不影响正常启动。
///
/// 用法（simctl launch）：
///   -uiScreenshot -uiScreenshotPage home
///   -uiScreenshot -uiScreenshotPage sidebar   （首页 + 抽屉侧栏展开）
///
/// 页面参数取 `AppPage.rawValue`：home / schedule / grades / exams / learning /
/// quickLinks / ujing / campusCard / toolbox / account。
enum ScreenshotMode {
    static var isEnabled: Bool {
        ProcessInfo.processInfo.arguments.contains("-uiScreenshot")
    }

    static var page: AppPage? {
        guard let token = value(for: "-uiScreenshotPage"), token != "sidebar" else {
            return nil
        }
        return AppPage(rawValue: token)
    }

    static var showsSidebar: Bool {
        value(for: "-uiScreenshotPage") == "sidebar"
    }

    static var showsAppearance: Bool {
        value(for: "-uiScreenshotPage") == "appearance"
    }

    private static func value(for flag: String) -> String? {
        let arguments = ProcessInfo.processInfo.arguments
        guard let index = arguments.firstIndex(of: flag),
              index + 1 < arguments.count else {
            return nil
        }
        return arguments[index + 1]
    }
}
