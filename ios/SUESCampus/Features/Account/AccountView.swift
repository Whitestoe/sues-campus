import SwiftUI

struct AccountView: View {
    @EnvironmentObject private var store: AppStore
    @State private var username = ""
    @State private var password = ""
    @State private var campusPhone = ""
    @State private var campusCode = ""
    @State private var ujingPhone = ""
    @State private var ujingCode = ""
    @State private var showingAcademicSync = false
    @State private var showingLearningSync = false
    @State private var confirmingClear = false

    /// 应用内展示版本号：真机反馈曾无法确认装的是哪一版。
    private static var versionText: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "—"
        let build = info?["CFBundleVersion"] as? String ?? "—"
        return "\(version) (\(build))"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                SectionCard(title: "教务账号", badge: "Keychain") {
                    TextField("学号或账号", text: $username)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .textFieldStyle(.roundedBorder)
                    SecureField("密码", text: $password)
                        .textFieldStyle(.roundedBorder)
                    HStack {
                        Button("保存到 Keychain") {
                            store.saveAcademicCredentials(username: username, password: password)
                            password = ""
                        }
                        .appProminentButton()
                        .tint(AppTheme.accent)
                        .disabled(
                            username.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                                password.isEmpty
                        )
                        Spacer()
                        Button("打开教务登录") {
                            showingAcademicSync = true
                        }
                        .buttonStyle(.bordered)
                        .tint(AppTheme.accent)
                    }
                }

                SectionCard(title: "学习通", badge: "独立网页会话") {
                    Text("在 App 内完成一次网页登录，Cookie 由系统 WebView 保存。本版本不读取密码，也不会自动签到或交卷。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    Button {
                        showingLearningSync = true
                    } label: {
                        Label("打开学习通登录", systemImage: "graduationcap.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .appProminentButton()
                    .tint(AppTheme.accent)
                    // 与 Android `MainActivity.kt` 账户页的「退出学习通」对齐：
                    // 清空学习通 Cookie 与快照，避免退出后仍显示上次抓取的事项。
                    if store.learningLoggedIn {
                        Button("退出学习通", role: .destructive) {
                            store.logoutLearning()
                        }
                    }
                }

                SectionCard(
                    title: "完美校园",
                    badge: store.campusLoggedIn ? "已登录" : "短信登录",
                    badgeColor: store.campusLoggedIn ? AppTheme.success : AppTheme.accent
                ) {
                    Text("只读取校园卡余额和交易。完美校园只允许一个有效会话，本 App 登录可能使官方 App 下线。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    if store.campusLoggedIn {
                        HStack {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(String(format: "¥%.2f", store.snapshot.card.balance))
                                    .font(.title3.weight(.semibold))
                                Text("校园卡余额")
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            Spacer()
                            Button("刷新") {
                                Task { await store.refreshCampusCard() }
                            }
                            .appProminentButton()
                            .tint(AppTheme.accent)
                        }
                        Button("退出完美校园", role: .destructive) {
                            store.logoutPerfectCampus()
                        }
                    } else {
                        TextField("完美校园手机号", text: $campusPhone)
                            .keyboardType(.phonePad)
                            .textFieldStyle(.roundedBorder)
                        HStack {
                            TextField("短信验证码", text: $campusCode)
                                .keyboardType(.numberPad)
                                .textFieldStyle(.roundedBorder)
                            Button("发送") {
                                Task { await store.sendPerfectCampusCode(phone: campusPhone) }
                            }
                            .buttonStyle(.bordered)
                            .tint(AppTheme.accent)
                        }
                        Button("登录完美校园") {
                            Task {
                                await store.loginPerfectCampus(phone: campusPhone, code: campusCode)
                            }
                        }
                        .appProminentButton()
                        .tint(AppTheme.accent)
                        .disabled(campusPhone.isEmpty || campusCode.isEmpty || store.campusBusy)
                    }
                    if !store.campusStatus.isEmpty {
                        Text(store.campusStatus)
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }

                SectionCard(
                    title: "U净",
                    badge: store.ujingLoggedIn ? "已登录" : "短信登录",
                    badgeColor: store.ujingLoggedIn ? AppTheme.success : AppTheme.accent
                ) {
                    if store.ujingLoggedIn {
                        Text("会话已保存在 Keychain，只读取订单和近 30 天记录。")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        HStack {
                            Button("刷新 U净") {
                                Task { await store.refreshUjing() }
                            }
                            .appProminentButton()
                            .tint(AppTheme.accent)
                            Button("退出", role: .destructive) {
                                store.logoutUjing()
                            }
                        }
                    } else {
                        TextField("U净绑定手机号", text: $ujingPhone)
                            .keyboardType(.phonePad)
                            .textFieldStyle(.roundedBorder)
                        HStack {
                            TextField("短信验证码", text: $ujingCode)
                                .keyboardType(.numberPad)
                                .textFieldStyle(.roundedBorder)
                            Button("发送") {
                                Task { await store.sendUjingCode(phone: ujingPhone) }
                            }
                            .buttonStyle(.bordered)
                            .tint(AppTheme.accent)
                        }
                        Button("登录 U净") {
                            Task { await store.loginUjing(phone: ujingPhone, code: ujingCode) }
                        }
                        .appProminentButton()
                        .tint(AppTheme.accent)
                        .disabled(ujingPhone.isEmpty || ujingCode.isEmpty || store.ujingBusy)
                    }
                    if !store.ujingStatus.isEmpty {
                        Text(store.ujingStatus)
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }

                SectionCard(title: "VPN 与校园网", badge: "手动连接") {
                    Text("校园网可直连时无需 VPN；校外无法直连时，请先在奇安信 VPN 官方 App 中连接，再返回更新教务信息。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }

                SectionCard(title: "关于", badge: "SUESCampus") {
                    HStack {
                        Text("版本")
                        Spacer()
                        Text(Self.versionText)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    Text("非官方校园客户端；教务、学习通、校园卡与 U净数据仅缓存在本机。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }

                SectionCard(title: "本机数据", badge: store.isDemoData ? "演示" : "已缓存") {
                    Button(role: .destructive) {
                        confirmingClear = true
                    } label: {
                        Label("清除全部本地数据", systemImage: "trash")
                    }
                }

                if !store.statusMessage.isEmpty {
                    Text(store.statusMessage)
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }

                Text("SUES 校园通 \(Self.versionText)")
                    .font(.system(size: 10))
                    .foregroundStyle(AppTheme.textTertiary)
                    .frame(maxWidth: .infinity, alignment: .center)
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .onAppear {
            username = store.savedAcademicUsername
        }
        .fullScreenCover(isPresented: $showingAcademicSync) {
            AcademicSyncView()
                .environmentObject(store)
                .environmentObject(AppearanceStore.shared)
        }
        .fullScreenCover(isPresented: $showingLearningSync) {
            LearningSyncView()
                .environmentObject(store)
                .environmentObject(AppearanceStore.shared)
        }
        .confirmationDialog("确认清除本地数据？", isPresented: $confirmingClear) {
            Button("清除", role: .destructive) {
                store.clearAllData()
                username = ""
                password = ""
                campusPhone = ""
                campusCode = ""
                ujingPhone = ""
                ujingCode = ""
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("课程、成绩、校园卡缓存、首页布局、外观图片和 Keychain 账号都会被删除。")
        }
    }
}
