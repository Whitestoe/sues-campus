import SwiftUI

struct ToolboxView: View {
    @EnvironmentObject private var store: AppStore
    @State private var message = ""

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageHeader(title: "工具箱", subtitle: "通知、演示数据和受限功能说明")

                SectionCard(title: "事项提醒", badge: "本地通知") {
                    Text("课程提前 15 分钟，考试和学习通事项提前 2 小时。iOS 后台刷新不保证准时，提醒以本地通知为准。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    Button {
                        Task {
                            let granted = await NotificationScheduler.requestPermission()
                            if granted {
                                await NotificationScheduler.schedule(snapshot: store.snapshot)
                                message = "已重新安排本地提醒"
                            } else {
                                message = "请在系统设置中允许通知"
                            }
                        }
                    } label: {
                        Label("重新安排提醒", systemImage: "bell.badge.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(AppTheme.accent)
                }

                SectionCard(title: "VPN 与校园网", badge: "手动连接") {
                    Text("iOS 不允许当前 App 自动操作奇安信 VPN。离开校园网时，请先在奇安信 VPN 官方 App 中完成连接，再返回同步教务信息。")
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
                    }
                    .buttonStyle(.bordered)
                    .tint(AppTheme.gold)
                }

                SectionCard(title: "iOS 版移除功能", badge: "已取消") {
                    VStack(alignment: .leading, spacing: 7) {
                        Text("• 宿舍余电和充值")
                        Text("• 快递短信读取与快递页面")
                        Text("• 跨 App 无障碍点击")
                        Text("• 自动连接或操作奇安信 VPN")
                        Text("• 小程序后台数据读取")
                    }
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                }

                if !message.isEmpty {
                    Text(message)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(AppTheme.success)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .padding(16)
        }
        .appScreen()
        .onChange(of: store.statusMessage) { _, value in
            if !value.isEmpty { message = value }
        }
    }
}
