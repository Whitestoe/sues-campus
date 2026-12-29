import Foundation

/// 便捷入口的明确目标：站内页面与第三方 App 互斥。
///
/// 外部 App 只允许通过它自己的唤起地址打开；打不开时必须向用户显示失败提示，
/// 不能静默回退到 `.inApp` 的某个无关页面。
enum QuickLaunchTarget: Hashable {
    case inApp(AppPage)
    case externalApp(BuiltinExternalApp)

    /// 仅当目标是外部 App 时返回对应 App；站内目标返回 nil。
    var externalApp: BuiltinExternalApp? {
        if case .externalApp(let app) = self {
            return app
        }
        return nil
    }
}

/// 便捷入口内置的三个第三方 App。
///
/// Android 用 package name 启动（`com.newcapec.mobile.ncp`、`com.legendsec.sslvpn`、
/// `com.midea.vm.washer`），但 iOS 没有按包名唤起 App 的公开 API，只能尝试 App 自己
/// 注册的 URL scheme 或 universal link。因此这里只保存可供 `UIApplication.open`
/// 尝试的地址；没有候选地址时直接走失败提示，不会退回任何站内页面。
enum BuiltinExternalApp: String, CaseIterable, Identifiable {
    case perfectCampus
    case qiAnXinVPN
    case ujing

    /// 核实过官方文档或在真机上验证可用的完整唤起地址，只在这里配置。
    /// 空数组表示当前没有经过验证的 iOS 直达方式，入口会直接显示失败提示。
    private static let perfectCampusLaunchCandidates: [String] = []
    private static let qiAnXinVPNLaunchCandidates: [String] = [
        "qaxvpn://",
        "qax://",
        "qaxsecure://"
    ]
    private static let ujingLaunchCandidates: [String] = []

    var id: String { rawValue }

    /// 内置入口在便捷入口网格里的明确目标类型。
    var target: QuickLaunchTarget { .externalApp(self) }

    var displayName: String {
        switch self {
        case .perfectCampus:
            return L10n.text("完美校园")
        case .qiAnXinVPN:
            return L10n.text("奇安信VPN")
        case .ujing:
            return L10n.text("U净")
        }
    }

    var symbol: String {
        switch self {
        case .perfectCampus:
            return L10n.text("完")
        case .qiAnXinVPN:
            return "V"
        case .ujing:
            return "U"
        }
    }

    /// 依次尝试的原始候选地址（完整 URL，不只是一段 scheme）。
    ///
    /// - 奇安信 VPN：沿用 iOS 端既有实现里的三个候选手写。它们不是官方公开文档中的
    ///   承诺，仍需在安装了官方 App 的真机上确认；失败时会给出提示。
    /// - 完美校园 / U净：目前没有可核实的 iOS 官方 scheme 或 universal link。
    ///   Android 的包名和只在 Android 上使用的 `ujing://index` 不能证明 iOS 可用，
    ///   所以先留空。以后核实到官方地址后，加入文件顶部的对应候选数组即可，无需改视图。
    var launchCandidateStrings: [String] {
        switch self {
        case .perfectCampus:
            return Self.perfectCampusLaunchCandidates
        case .qiAnXinVPN:
            return Self.qiAnXinVPNLaunchCandidates
        case .ujing:
            return Self.ujingLaunchCandidates
        }
    }

    var launchPlan: ExternalAppLaunchPlan {
        ExternalAppLaunchPlan(app: self)
    }

    /// 中国区 App Store 页面，仅作为打开失败后用户主动点击的兜底入口，不会自动打开。
    /// 安装状态和页面可用性仍需真机确认。
    var appStoreURL: URL? {
        switch self {
        case .perfectCampus:
            return URL(string: "https://apps.apple.com/cn/app/id912164020")
        case .qiAnXinVPN:
            return URL(string: "https://apps.apple.com/cn/app/id1167843570")
        case .ujing:
            return URL(string: "https://apps.apple.com/cn/app/id1142157881")
        }
    }
}

/// 某个外部 App 本次实际可尝试的唤起计划（已清洗、去重并保持顺序）。
struct ExternalAppLaunchPlan: Equatable {
    let app: BuiltinExternalApp
    let urls: [URL]

    init(app: BuiltinExternalApp) {
        self.app = app
        self.urls = ExternalAppLaunchPolicy.sanitizedURLs(from: app.launchCandidateStrings)
    }

    var firstURL: URL? { urls.first }

    var hasDirectLaunchCandidate: Bool { !urls.isEmpty }
}

/// `UIApplication.open` 完成后的下一步：成功就结束；失败且还有候选就继续；否则必须给出失败提示。
enum ExternalAppLaunchDecision: Equatable {
    case opened
    case tryNext(URL)
    case failed
}

/// 外部 App 目标与失败策略的纯逻辑，不依赖 UIKit，方便单元测试。
enum ExternalAppLaunchPolicy {
    /// 只保留可解析且带 scheme 的绝对地址，去掉空项、重复项，并保持原始顺序。
    static func sanitizedURLs(from rawCandidates: [String]) -> [URL] {
        var seen = Set<String>()
        var result: [URL] = []
        for raw in rawCandidates {
            let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            guard let url = URL(string: trimmed),
                  let scheme = url.scheme,
                  !scheme.isEmpty else {
                continue
            }
            guard seen.insert(url.absoluteString).inserted else { continue }
            result.append(url)
        }
        return result
    }

    /// - Parameters:
    ///   - opened: `UIApplication.open` 完成回调里的成功标志；只有 true 才算已打开。
    ///   - remainingURLs: 刚尝试的地址之后剩余的候选，按计划顺序排列。
    static func decision(opened: Bool, remainingURLs: [URL]) -> ExternalAppLaunchDecision {
        if opened { return .opened }
        if let next = remainingURLs.first { return .tryNext(next) }
        return .failed
    }

    static func failureTitle(for app: BuiltinExternalApp) -> String {
        L10n.format("无法打开%@", app.displayName)
    }

    /// 失败提示既要说明是哪个 App，也要给出可执行的下一步（安装或手动打开）。
    static func failureHint(for app: BuiltinExternalApp) -> String {
        switch app {
        case .perfectCampus:
            return L10n.text("无法直接打开完美校园。请确认已安装官方 App；若已安装仍无法从本页打开，请手动打开 App，或前往 App Store 检查。")
        case .qiAnXinVPN:
            return L10n.text("无法直接打开奇安信VPN。请确认已从 App Store 安装官方 App 并手动连接校园节点；若已安装仍无法打开，请手动打开 VPN App。")
        case .ujing:
            return L10n.text("无法直接打开U净。请确认已安装官方 App；若已安装仍无法从本页打开，请手动打开 App，或前往 App Store 检查。")
        }
    }
}
