import XCTest
@testable import SUESCampus

final class QuickLaunchTargetTests: XCTestCase {
    func testBuiltinEntriesTargetExternalAppsInsteadOfInAppPages() {
        XCTAssertEqual(
            BuiltinExternalApp.allCases.map(\.target),
            [.externalApp(.perfectCampus), .externalApp(.qiAnXinVPN), .externalApp(.ujing)]
        )
        XCTAssertEqual(
            Array(BuiltinExternalApp.allCases.map(\.displayName)),
            [L10n.text("完美校园"), L10n.text("奇安信VPN"), L10n.text("U净")]
        )
        XCTAssertEqual(Array(BuiltinExternalApp.allCases.map(\.symbol)), [L10n.text("完"), "V", "U"])

        // 回归：这三个入口曾错误地跳到 .campusCard / .account / .ujing 站内页。
        let unrelatedInAppPages: [QuickLaunchTarget] = [
            .inApp(.campusCard),
            .inApp(.account),
            .inApp(.ujing)
        ]
        for app in BuiltinExternalApp.allCases {
            XCTAssertEqual(app.target.externalApp, app)
            XCTAssertFalse(unrelatedInAppPages.contains(app.target))
        }
    }

    func testInAppTargetStaysExplicitlyInApp() {
        let target = QuickLaunchTarget.inApp(.campusCard)
        XCTAssertNil(target.externalApp)
        XCTAssertNotEqual(target, .externalApp(.perfectCampus))
        XCTAssertNotEqual(target, .externalApp(.ujing))
    }

    func testVPNPlanKeepsExistingCandidateOrder() {
        XCTAssertEqual(
            BuiltinExternalApp.qiAnXinVPN.launchPlan.urls.map(\.absoluteString),
            ["qaxvpn://", "qax://", "qaxsecure://"]
        )
        XCTAssertEqual(BuiltinExternalApp.qiAnXinVPN.launchPlan.firstURL?.absoluteString, "qaxvpn://")
        XCTAssertTrue(BuiltinExternalApp.qiAnXinVPN.launchPlan.hasDirectLaunchCandidate)
    }

    func testPerfectCampusAndUjingDoNotInventIOSLaunchAddresses() {
        // 没有可核实的 iOS 官方 scheme / universal link：Android 包名和 Android 专用链接不能直接照搬。
        for app in [BuiltinExternalApp.perfectCampus, .ujing] {
            let plan = app.launchPlan
            XCTAssertTrue(plan.urls.isEmpty)
            XCTAssertNil(plan.firstURL)
            XCTAssertFalse(plan.hasDirectLaunchCandidate)
            XCTAssertTrue(
                app.launchCandidateStrings.allSatisfy { !$0.contains("ujing://") && !$0.contains("com.") }
            )
        }
    }

    func testSanitizerDropsInvalidAndDuplicateCandidatesWhileKeepingOrder() {
        let urls = ExternalAppLaunchPolicy.sanitizedURLs(from: [
            "  demo://one  ",
            "",
            "   ",
            "not a url with spaces",
            "relative/path",
            "demo://one",
            "other://two"
        ])
        XCTAssertEqual(urls.map(\.absoluteString), ["demo://one", "other://two"])
    }

    func testDecisionOnlyTreatsOpenedTrueAsSuccess() {
        let next = URL(string: "other://two")!
        XCTAssertEqual(
            ExternalAppLaunchPolicy.decision(opened: true, remainingURLs: [next]),
            .opened
        )
        XCTAssertEqual(
            ExternalAppLaunchPolicy.decision(opened: false, remainingURLs: [next]),
            .tryNext(next)
        )
        XCTAssertEqual(
            ExternalAppLaunchPolicy.decision(opened: false, remainingURLs: []),
            .failed
        )
        XCTAssertEqual(
            ExternalAppLaunchPolicy.decision(opened: true, remainingURLs: []),
            .opened
        )
    }

    func testFailureMessagesNameTheAppAndGiveInstallOrManualGuidance() {
        for app in BuiltinExternalApp.allCases {
            let title = ExternalAppLaunchPolicy.failureTitle(for: app)
            let hint = ExternalAppLaunchPolicy.failureHint(for: app)

            XCTAssertFalse(title.isEmpty)
            XCTAssertTrue(title.contains(app.displayName))
            XCTAssertFalse(hint.isEmpty)
            XCTAssertTrue(hint.contains(app.displayName))
            XCTAssertTrue(hint.contains("App Store") || hint.contains(L10n.text("手动打开")))
        }
    }

    func testAppStoreFallbackLinksAreDistinctHTTPSPages() {
        let urls = BuiltinExternalApp.allCases.compactMap(\.appStoreURL)
        XCTAssertEqual(urls.count, BuiltinExternalApp.allCases.count)
        XCTAssertEqual(Set(urls).count, urls.count)
        XCTAssertTrue(urls.allSatisfy { $0.scheme == "https" && $0.host == "apps.apple.com" })
        XCTAssertEqual(
            urls.map(\.absoluteString),
            [
                "https://apps.apple.com/cn/app/id912164020",
                "https://apps.apple.com/cn/app/id1167843570",
                "https://apps.apple.com/cn/app/id1142157881"
            ]
        )
    }
}
