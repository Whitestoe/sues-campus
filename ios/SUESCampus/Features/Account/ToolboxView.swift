import SwiftUI
import UIKit

/// 工具箱布局策略：辅助功能字号下权限磁贴改单列并允许详情换行，
/// 导航行的状态说明与排序按钮分行；主按钮改用最小高度让文字撑开，不再被固定 42pt 裁切。
enum ToolboxLayoutPolicy {
    static func permissionColumnCount(for dynamicTypeSize: DynamicTypeSize) -> Int {
        dynamicTypeSize.isAccessibilitySize ? 1 : 2
    }

    static func allowsPermissionDetailWrap(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    static func stacksNavigationStatusRow(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    static func prominentButtonMinHeight(for dynamicTypeSize: DynamicTypeSize) -> CGFloat {
        dynamicTypeSize.isAccessibilitySize ? DesignTokens.Touch.minTarget : 42
    }
}

struct ToolboxView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @EnvironmentObject private var navigation: NavigationPreferencesStore
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var message: ToolboxMessage?
    @State private var showingAppearance = false
    @State private var showingNavigation = false
    @State private var notificationsAllowed = false
    @State private var knownNotificationPermission: Bool?
    @State private var reminderChangeGeneration = 0
    @AppStorage(NotificationScheduler.Key.course) private var courseReminders = false
    @AppStorage(NotificationScheduler.Key.exam) private var examReminders = false
    @AppStorage(NotificationScheduler.Key.learning) private var learningReminders = false
    @AppStorage(NotificationScheduler.Key.laundry) private var laundryReminders = false

    var body: some View {
        List {
            if let message {
                Section {
                    Text(message.text)
                        .font(.app(12, weight: .medium))
                        .foregroundStyle(message.isError ? AppTheme.warning : AppTheme.success)
                        .fixedSize(horizontal: false, vertical: true)
                        .appListRow()
                }
            }

            // 与 Android `MainActivity.kt:1681-2352` 的分组顺序一致：事项提醒排在最前。
            Section {
                Toggle(isOn: reminderBinding($courseReminders)) {
                    SettingsRowLabel(
                        title: L10n.text("课程提醒"),
                        subtitle: L10n.text("提前 15 分钟"),
                        systemImage: "calendar"
                    )
                }
                .tint(AppTheme.accent)
                .appListRow()

                Toggle(isOn: reminderBinding($examReminders)) {
                    SettingsRowLabel(
                        title: L10n.text("考试提醒"),
                        subtitle: L10n.text("提前 2 小时"),
                        systemImage: "graduationcap"
                    )
                }
                .tint(AppTheme.accent)
                .appListRow()

                Toggle(isOn: reminderBinding($learningReminders)) {
                    SettingsRowLabel(
                        title: L10n.text("学习通任务提醒"),
                        subtitle: L10n.text("提前 2 小时"),
                        systemImage: "book.closed"
                    )
                }
                .tint(AppTheme.accent)
                .appListRow()

                Toggle(isOn: reminderBinding($laundryReminders)) {
                    SettingsRowLabel(
                        title: L10n.text("洗衣结束提醒"),
                        subtitle: L10n.text("按预计结束时间"),
                        systemImage: "washer"
                    )
                }
                .tint(AppTheme.accent)
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("事项提醒"))
            } footer: {
                SettingsSectionFooter(
                    text: L10n.text("课程提前 15 分钟，考试与学习通任务提前 2 小时，洗衣按预计结束时间。系统通知权限被关闭时，开关会自动回退为关闭。")
                )
            }

            Section {
                SettingsLinkRow(
                    title: L10n.text("外观设置"),
                    subtitle: L10n.text("六套主题、可裁切的图片背景与组件透明度"),
                    systemImage: "paintbrush",
                    value: appearance.settings.themePreset.label
                ) {
                    showingAppearance = true
                }
                .appListRow()

                SettingsLinkRow(
                    title: L10n.text("导航设置"),
                    subtitle: L10n.text("调整功能页顺序，或隐藏不常用的页面。首页、工具箱与账户始终保留。"),
                    systemImage: "list.bullet"
                ) {
                    showingNavigation = true
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("外观与导航"))
            }

            Section {
                Button {
                    if let url = URL(string: UIApplication.openSettingsURLString) {
                        UIApplication.shared.open(url)
                    }
                } label: {
                    HStack(spacing: 12) {
                        SettingsIcon(
                            systemName: "bell.badge",
                            tint: notificationsAllowed ? AppTheme.success : AppTheme.warning
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text("通知权限")
                                .font(.app(15, weight: .medium))
                                .foregroundStyle(AppTheme.textPrimary)
                            Text("事项与洗衣提醒")
                                .font(.app(12, style: .footnote))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer(minLength: 8)
                        Text(notificationsAllowed ? L10n.text("已开启") : L10n.text("未开启"))
                            .font(.app(12, style: .footnote, weight: .medium))
                            .foregroundStyle(notificationsAllowed ? AppTheme.success : AppTheme.warning)
                        Image(systemName: "chevron.right")
                            .font(.app(12, weight: .semibold))
                            .foregroundStyle(AppTheme.textTertiary)
                            .accessibilityHidden(true)
                    }
                    .frame(minHeight: DesignTokens.Touch.minTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("权限管理"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("通知权限被拒绝时事项提醒会保持关闭；可在这里前往系统设置重新开启。"))
            }

            Section {
                SettingsInfoRow(
                    title: L10n.text("无法直连时先手动连接 VPN"),
                    subtitle: L10n.text("App 会先检测校园网是否可直连；iOS 不允许自动操作奇安信 VPN，无法直连时请先在官方 App 中连接，再返回同步。"),
                    systemImage: "lock.shield"
                )
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("VPN 与校园网"))
            }

            Section {
                Button {
                    store.restoreDemo()
                    message = .success(L10n.text("已载入演示数据"))
                } label: {
                    HStack(spacing: 12) {
                        SettingsIcon(systemName: "wand.and.stars", tint: AppTheme.gold)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("载入演示数据")
                                .font(.app(15, weight: .medium))
                                .foregroundStyle(AppTheme.textPrimary)
                            Text("演示数据只用于检查界面，不是学校真实信息。接入真实账户后可清除。")
                                .font(.app(12, style: .footnote))
                                .foregroundStyle(AppTheme.textSecondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        if store.isDemoData {
                            Text("使用中")
                                .font(.app(12, style: .footnote, weight: .medium))
                                .foregroundStyle(AppTheme.gold)
                        }
                    }
                    .frame(minHeight: DesignTokens.Touch.minTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("演示数据"))
            }

            Section {
                SettingsInfoRow(
                    title: L10n.text("系统限制"),
                    subtitle: L10n.text("• 宿舍余电和充值\n• 快递短信读取与快递页面\n• 跨 App 无障碍点击\n• 自动连接或操作奇安信 VPN\n• 小程序后台数据读取\n• 学习通短信监听与后台自动同步（App 内 WKWebView 登录后仍可手动刷新）\n• WidgetKit 桌面组件（免费签名路径）"),
                    systemImage: "exclamationmark.triangle"
                )
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("iOS 受限功能"))
            }

            Section {
                Menu {
                    feedbackButton(L10n.text("问题反馈"))
                    feedbackButton(L10n.text("功能建议"))
                    feedbackButton(L10n.text("数据错误"))
                } label: {
                    HStack(spacing: 12) {
                        SettingsIcon(systemName: "exclamationmark.bubble")
                        VStack(alignment: .leading, spacing: 2) {
                            Text("填写反馈")
                                .font(.app(15, weight: .medium))
                                .foregroundStyle(AppTheme.textPrimary)
                            Text("GitHub Issue · 请勿填写账号、Cookie、寝室或其他隐私信息。")
                                .font(.app(12, style: .footnote))
                                .foregroundStyle(AppTheme.textSecondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.app(11, weight: .semibold))
                            .foregroundStyle(AppTheme.textTertiary)
                            .accessibilityHidden(true)
                    }
                    .frame(minHeight: DesignTokens.Touch.minTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("意见反馈"))
            }
        }
        .listStyle(.insetGrouped)
        .appScreen()
        .sheet(isPresented: $showingAppearance) {
            AppearanceSettingsView()
                .environmentObject(store)
                .environmentObject(appearance)
                .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: $showingNavigation) {
            NavigationPreferencesView()
                .environmentObject(appearance)
                .environmentObject(navigation)
                .presentationDetents([.medium, .large])
        }
        .onChange(of: store.status) { _, value in
            guard !value.text.isEmpty else { return }
            message = ToolboxMessage(value)
        }
        .task {
            await refreshNotificationPermission()
        }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            Task { await refreshNotificationPermission() }
        }
    }

    private var anyReminderEnabled: Bool {
        courseReminders || examReminders || learningReminders || laundryReminders
    }

    /// 使用自定义 Binding 而不是 `.onChange`，这样权限被拒绝时批量回退开关不会再次触发调度任务。
    private func reminderBinding(_ value: Binding<Bool>) -> Binding<Bool> {
        Binding(
            get: { value.wrappedValue },
            set: { newValue in
                value.wrappedValue = newValue
                reminderChangeGeneration += 1
                let generation = reminderChangeGeneration
                Task { @MainActor in
                    await applyReminderPreferences(generation: generation)
                }
            }
        )
    }

    private func disableAllReminders() {
        courseReminders = false
        examReminders = false
        learningReminders = false
        laundryReminders = false
    }

    @MainActor
    private func applyReminderPreferences(generation: Int) async {
        // 只有真的有开关打开时才申请权限；全部关闭时不该弹系统授权框。
        if anyReminderEnabled {
            let granted = await NotificationScheduler.requestPermissionIfNeeded()
            guard generation == reminderChangeGeneration else { return }
            knownNotificationPermission = granted
            notificationsAllowed = granted
            if !granted {
                disableAllReminders()
                message = .failure(L10n.text("通知权限被拒绝，请在系统设置中开启"))
                await NotificationScheduler.schedule(snapshot: store.notificationSnapshot)
                return
            }
        } else {
            let granted = await NotificationScheduler.authorizationGranted()
            guard generation == reminderChangeGeneration else { return }
            knownNotificationPermission = granted
            notificationsAllowed = granted
        }
        let outcome = await NotificationScheduler.schedule(snapshot: store.notificationSnapshot)
        guard generation == reminderChangeGeneration else { return }
        if let failure = reminderFailureMessage(for: outcome) {
            message = failure
        }
    }

    @MainActor
    private func refreshNotificationPermission() async {
        let generation = reminderChangeGeneration
        let granted = await NotificationScheduler.authorizationGranted()
        // 用户可能在这段 await 期间刚切换了开关；旧权限快照不能覆盖新的排期。
        guard generation == reminderChangeGeneration else { return }
        let previous = knownNotificationPermission
        knownNotificationPermission = granted
        notificationsAllowed = granted
        if let previous, previous != granted {
            if granted {
                // 权限恢复后立刻按当前数据重排，避免用户必须切换一次开关才有提醒。
                let outcome = await NotificationScheduler.schedule(snapshot: store.notificationSnapshot)
                guard generation == reminderChangeGeneration else { return }
                if let failure = reminderFailureMessage(for: outcome) {
                    message = failure
                } else if anyReminderEnabled {
                    message = .success(L10n.text("通知权限已恢复，已重新安排提醒"))
                } else {
                    message = .success(L10n.text("通知权限已恢复"))
                }
            } else {
                NotificationScheduler.cancelAll()
                disableAllReminders()
                message = .failure(L10n.text("通知权限已关闭，事项提醒已停止"))
            }
        } else if !granted, anyReminderEnabled {
            // App 首次进入或重新启动时，旧的已开启开关不能继续显示为可用。
            NotificationScheduler.cancelAll()
            disableAllReminders()
            message = .failure(L10n.text("通知权限已关闭，事项提醒已停止"))
        }
    }

    /// 把结构化排期结果映射为提示；成功或已并入在途排期时不打扰用户。
    private func reminderFailureMessage(
        for outcome: ReminderScheduleOutcome
    ) -> ToolboxMessage? {
        switch outcome {
        case .unauthorized:
            return .failure(L10n.text("通知权限未开启，无法安排提醒"))
        case let .scheduled(_, failed) where failed > 0:
            return .failure(L10n.text("部分提醒未能安排，请稍后重试"))
        case .scheduled, .coalesced:
            return nil
        }
    }

    private func feedbackButton(_ category: String) -> some View {
        Button(category) {
            openFeedback(category: category)
        }
    }

    private func openFeedback(category: String) {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String
            ?? L10n.text("未知")
        let system = UIDevice.current.systemVersion
        var components = URLComponents(
            string: "https://github.com/Whitestoe/sues-campus/issues/new"
        )
        components?.queryItems = [
            URLQueryItem(name: "title", value: "[\(category)] iOS \(version)"),
            URLQueryItem(
                name: "body",
                value: """
                ### 反馈类型
                \(category)

                ### 问题描述
                请在这里补充反馈内容。

                ### 环境
                - 平台：iOS \(system)
                - App 版本：\(version)
                """
            ),
        ]
        guard let url = components?.url else {
            message = .failure(L10n.text("无法生成反馈链接"))
            return
        }
        UIApplication.shared.open(url)
    }
}

/// 工具箱提示的显式状态：颜色只由 `severity` 决定，不再从中文文案猜测。
private enum ToolboxMessage: Equatable {
    case info(String)
    case success(String)
    case failure(String)

    init(_ update: StatusUpdate) {
        switch update.severity {
        case .info:
            self = .info(update.text)
        case .success:
            self = .success(update.text)
        case .failure:
            self = .failure(update.text)
        }
    }

    var text: String {
        switch self {
        case let .info(text), let .success(text), let .failure(text):
            return text
        }
    }

    var isError: Bool {
        if case .failure = self { return true }
        return false
    }
}

/// 只管理可隐藏、可排序的主功能；首页、工具箱与账户固定在边界，避免出现无入口的导航。
private struct NavigationPreferencesView: View {
    @EnvironmentObject private var navigation: NavigationPreferencesStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var optionalPages: [AppPage] {
        navigation.order.filter { !NavigationPreferencesStore.fixedPages.contains($0) }
    }

    private var isDefault: Bool {
        navigation.order == NavigationPreferencesStore.defaultOrder
            && navigation.hiddenPages.isEmpty
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ForEach(optionalPages) { page in
                        NavigationPreferenceRow(page: page)
                            .appListRow()
                    }
                } header: {
                    SettingsSectionHeader(title: L10n.text("显示与排序"))
                } footer: {
                    SettingsSectionFooter(
                        text: L10n.text("开关控制是否显示在导航中；首页、工具箱和账户始终保留，避免隐藏后无法返回或进入设置。上下箭头用于调整功能页顺序。")
                    )
                }

                Section {
                    Button {
                        withAnimation(reduceMotion ? nil : .snappy(
                            duration: DesignTokens.Motion.standard
                        )) {
                            navigation.reset()
                        }
                    } label: {
                        HStack(spacing: 12) {
                            SettingsIcon(
                                systemName: "arrow.counterclockwise",
                                tint: isDefault ? AppTheme.textTertiary : AppTheme.accent
                            )
                            Text("恢复默认")
                                .font(.app(15, weight: .medium))
                                .foregroundStyle(isDefault ? AppTheme.textTertiary : AppTheme.accent)
                            Spacer(minLength: 0)
                        }
                        .frame(minHeight: DesignTokens.Touch.minTarget)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .disabled(isDefault)
                    .appListRow()
                }
            }
            .listStyle(.insetGrouped)
            .appScreen(standalone: true)
            .navigationTitle("导航设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
        }
    }
}

private struct NavigationPreferenceRow: View {
    @EnvironmentObject private var navigation: NavigationPreferencesStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let page: AppPage

    private var visibility: Binding<Bool> {
        Binding(
            get: { navigation.isVisible(page) },
            set: { navigation.setVisible($0, for: page) }
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 8) {
                SettingsIcon(systemName: "square.grid.2x2", tint: AppTheme.accent)
                Text(page.title)
                    .font(.app(15, weight: .medium))
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                Spacer(minLength: 4)
                Toggle(L10n.format("显示%@", page.title), isOn: visibility)
                    .labelsHidden()
                    .tint(AppTheme.accent)
            }
            if ToolboxLayoutPolicy.stacksNavigationStatusRow(for: dynamicTypeSize) {
                VStack(alignment: .leading, spacing: 4) {
                    navigationStatusLabel
                    HStack(spacing: 0) {
                        moveButtons
                    }
                }
            } else {
                HStack(spacing: 0) {
                    navigationStatusLabel
                    Spacer(minLength: 4)
                    moveButtons
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
    }

    private var navigationStatusLabel: some View {
        Text(navigation.isVisible(page) ? L10n.text("显示在导航中") : L10n.text("已隐藏"))
            .font(.caption)
            .foregroundStyle(AppTheme.textSecondary)
            .fixedSize(
                horizontal: false,
                vertical: ToolboxLayoutPolicy.stacksNavigationStatusRow(for: dynamicTypeSize)
            )
    }

    @ViewBuilder
    private var moveButtons: some View {
        Button {
            withAnimation(reduceMotion ? nil : .snappy(
                duration: DesignTokens.Motion.standard
            )) {
                navigation.moveUp(page)
            }
        } label: {
            Image(systemName: "arrow.up")
                .frame(width: GeneratedDesignTokens.Touch.minTarget,
                       height: GeneratedDesignTokens.Touch.minTarget)
        }
        .buttonStyle(.plain)
        .foregroundStyle(navigation.canMoveUp(page) ? AppTheme.accent : AppTheme.textTertiary)
        .disabled(!navigation.canMoveUp(page))
        .accessibilityLabel(L10n.format("上移%@", page.title))

        Button {
            withAnimation(reduceMotion ? nil : .snappy(
                duration: DesignTokens.Motion.standard
            )) {
                navigation.moveDown(page)
            }
        } label: {
            Image(systemName: "arrow.down")
                .frame(width: GeneratedDesignTokens.Touch.minTarget,
                       height: GeneratedDesignTokens.Touch.minTarget)
        }
        .buttonStyle(.plain)
        .foregroundStyle(navigation.canMoveDown(page) ? AppTheme.accent : AppTheme.textTertiary)
        .disabled(!navigation.canMoveDown(page))
        .accessibilityLabel(L10n.format("下移%@", page.title))
    }
}

private struct PermissionTile: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let title: String
    let detail: String
    let enabled: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 5) {
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(enabled ? L10n.text("已开启") : L10n.text("未开启"))
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(enabled ? AppTheme.success : AppTheme.gold)
                Text(detail)
                    .font(.caption2)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(
                        ToolboxLayoutPolicy.allowsPermissionDetailWrap(for: dynamicTypeSize) ? nil : 1
                    )
                    .fixedSize(
                        horizontal: false,
                        vertical: ToolboxLayoutPolicy.allowsPermissionDetailWrap(for: dynamicTypeSize)
                    )
            }
            .frame(maxWidth: .infinity, minHeight: 74, alignment: .leading)
            .padding(10)
            .background(
                AppTheme.surface,
                in: RoundedRectangle(cornerRadius: DesignTokens.Radius.entryTile)
            )
            .overlay {
                RoundedRectangle(cornerRadius: 14)
                    .stroke(AppTheme.divider, lineWidth: 1)
            }
        }
        .buttonStyle(.plain)
    }
}
