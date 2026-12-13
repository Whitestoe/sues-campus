import SwiftUI
import UIKit

struct ToolboxView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.scenePhase) private var scenePhase
    @State private var message = ""
    @State private var messageIsError = false
    @State private var showingAppearance = false
    @State private var notificationsAllowed = false
    @State private var knownNotificationPermission: Bool?
    @AppStorage(NotificationScheduler.Key.course) private var courseReminders = false
    @AppStorage(NotificationScheduler.Key.exam) private var examReminders = false
    @AppStorage(NotificationScheduler.Key.learning) private var learningReminders = false
    @AppStorage(NotificationScheduler.Key.laundry) private var laundryReminders = false

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                PageIntroCard(
                    title: "工具箱",
                    detail: "集中放置常用入口和需要手动开启的扩展功能。"
                )
                // 与 Android `MainActivity.kt:1681-2352` 的分组顺序一致：事项提醒排在最前。
                remindersSection

                SectionCard(title: "外观设置", badge: appearance.settings.themePreset.label) {
                    Text("设置六套主题、可裁切的图片背景和组件透明度。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    Button {
                        showingAppearance = true
                    } label: {
                        Label("打开外观设置", systemImage: "paintpalette.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .appProminentButton()
                    .tint(AppTheme.accent)
                }

                SectionCard(title: "权限管理", badge: "系统设置") {
                    LazyVGrid(
                        columns: [
                            GridItem(.flexible(), spacing: 10),
                            GridItem(.flexible(), spacing: 10)
                        ],
                        spacing: 10
                    ) {
                        PermissionTile(
                            title: "通知权限",
                            detail: "事项与洗衣提醒",
                            enabled: notificationsAllowed
                        ) {
                            if let url = URL(string: UIApplication.openSettingsURLString) {
                                UIApplication.shared.open(url)
                            }
                        }
                    }
                }


                SectionCard(title: "VPN 与校园网", badge: "手动连接") {
                    Text("App 会先检测校园网是否可直连；iOS 不允许自动操作奇安信 VPN，无法直连时请先在官方 App 中连接，再返回同步。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }

                SectionCard(title: "演示数据", badge: store.isDemoData ? "使用中" : nil) {
                    Text("演示数据只用于检查界面，不是学校真实信息。接入真实账户后可清除。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    Button("载入演示数据") {
                        store.restoreDemo()
                        message = "已载入演示数据"
                        messageIsError = false
                    }
                    .buttonStyle(.bordered)
                    .tint(AppTheme.gold)
                }

                SectionCard(title: "iOS 受限功能", badge: "系统限制") {
                    VStack(alignment: .leading, spacing: 7) {
                        Text("• 宿舍余电和充值")
                        Text("• 快递短信读取与快递页面")
                        Text("• 跨 App 无障碍点击")
                        Text("• 自动连接或操作奇安信 VPN")
                        Text("• 小程序后台数据读取")
                        Text("• 学习通短信监听与后台自动同步（App 内 WKWebView 登录后仍可手动刷新）")
                        Text("• WidgetKit 桌面组件（免费签名路径）")
                    }
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                }

                SectionCard(title: "意见反馈", badge: "GitHub Issue") {
                    Text("请勿填写账号、Cookie、寝室或其他隐私信息。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    Menu {
                        feedbackButton("问题反馈")
                        feedbackButton("功能建议")
                        feedbackButton("数据错误")
                    } label: {
                        Label("填写反馈", systemImage: "exclamationmark.bubble.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .tint(AppTheme.accent)
                }

                if !message.isEmpty {
                    Text(message)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(messageIsError ? AppTheme.warning : AppTheme.success)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .sheet(isPresented: $showingAppearance) {
            AppearanceSettingsView()
                .environmentObject(store)
                .environmentObject(appearance)
                .presentationDetents([.medium, .large])
        }
        .onChange(of: store.statusMessage) { _, value in
            guard !value.isEmpty else { return }
            message = value
            messageIsError = Self.isFailureMessage(value)
        }
        .task {
            await refreshNotificationPermission()
        }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            Task { await refreshNotificationPermission() }
        }
    }

    /// 开关切换后立即重排：关闭某类会移除该类待发通知，开启则补回来。
    private var remindersSection: some View {
        SectionCard(title: "事项提醒", badge: "本地通知") {
            Text("课程提前 15 分钟，考试与学习通任务提前 2 小时，洗衣按预计结束时间。")
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
            Toggle("课程提醒", isOn: $courseReminders)
                .tint(AppTheme.accent)
                .onChange(of: courseReminders) { _, _ in reschedule() }
            Toggle("考试提醒", isOn: $examReminders)
                .tint(AppTheme.accent)
                .onChange(of: examReminders) { _, _ in reschedule() }
            Toggle("学习通任务提醒", isOn: $learningReminders)
                .tint(AppTheme.accent)
                .onChange(of: learningReminders) { _, _ in reschedule() }
            Toggle("洗衣结束提醒", isOn: $laundryReminders)
                .tint(AppTheme.accent)
                .onChange(of: laundryReminders) { _, _ in reschedule() }
            Button {
                Task {
                    let granted = await NotificationScheduler.requestPermissionIfNeeded()
                    if granted {
                        await NotificationScheduler.schedule(snapshot: store.snapshot)
                        message = "已重新安排本地提醒"
                        messageIsError = false
                    } else {
                        message = "请在系统设置中允许通知"
                        messageIsError = true
                    }
                }
            } label: {
                Label("重新安排提醒", systemImage: "bell.badge.fill")
                    .frame(maxWidth: .infinity)
            }
            .appProminentButton()
            .tint(AppTheme.accent)
        }
    }

    private func reschedule() {
        Task { @MainActor in
            await NotificationScheduler.schedule(snapshot: store.snapshot)
        }
    }

    @MainActor
    private func refreshNotificationPermission() async {
        let granted = await NotificationScheduler.authorizationGranted()
        if let previous = knownNotificationPermission, previous != granted {
            if granted {
                message = "通知权限已恢复，请重新安排提醒"
                messageIsError = false
            } else {
                NotificationScheduler.cancelAll()
                message = "通知权限已关闭，事项提醒已停止"
                messageIsError = true
            }
        }
        knownNotificationPermission = granted
        notificationsAllowed = granted
    }

    private func feedbackButton(_ category: String) -> some View {
        Button(category) {
            openFeedback(category: category)
        }
    }

    private func openFeedback(category: String) {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String
            ?? "未知"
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
                """,
            ),
        ]
        guard let url = components?.url else {
            message = "无法生成反馈链接"
            messageIsError = true
            return
        }
        UIApplication.shared.open(url)
    }

    private static func isFailureMessage(_ text: String) -> Bool {
        let markers = ["失败", "不可用", "请先", "异常", "超时", "错误", "无法", "未"]
        return markers.contains { text.contains($0) }
    }
}

private struct PermissionTile: View {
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
                Text(enabled ? "已开启" : "未开启")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(enabled ? AppTheme.success : AppTheme.gold)
                Text(detail)
                    .font(.caption2)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(1)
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
