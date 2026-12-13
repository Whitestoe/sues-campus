import SwiftUI

/// 账户页：对应 Android `MainActivity.kt:1380-1600` 的 `AccountPage`。
/// 结构是「无页面大标题 + 若干卡片」，每张卡 18sp 半粗标题、12sp 状态、10sp 说明，
/// 主按钮 44pt 填充、次按钮 44pt 描边、危险按钮浅红底。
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

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                accountCard("教务账号") {
                    let hasSavedAccount = !store.savedAcademicUsername.isEmpty
                    accountStatus(
                        hasSavedAccount ? "已保存账号，可拉取教务数据" : "未保存账号",
                        active: hasSavedAccount
                    )
                    accountDescription("账号只保存在系统 Keychain；密码不参与自动登录。")
                    TextField("学号或账号", text: $username)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .textFieldStyle(.roundedBorder)
                    SecureField("密码", text: $password)
                        .textFieldStyle(.roundedBorder)
                    HStack(spacing: 10) {
                        Button("保存到 Keychain") {
                            store.saveAcademicCredentials(username: username, password: password)
                            password = ""
                        }
                        .modifier(AccountSecondaryButtonStyle())
                        .disabled(
                            username.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                                password.isEmpty
                        )
                        Button("打开教务登录") {
                            showingAcademicSync = true
                        }
                        .modifier(AccountPrimaryButtonStyle())
                    }
                }

                accountCard("学习通") {
                    accountStatus(
                        store.learningLoggedIn ? "独立网页会话已连接" : "尚未登录学习通",
                        active: store.learningLoggedIn
                    )
                    accountDescription("在 App 内完成一次网页登录，Cookie 由系统 WebView 保存。本版本不读取密码，也不会自动签到或交卷。")
                    if store.learningLoggedIn {
                        HStack(spacing: 10) {
                            Button("打开学习通登录") {
                                showingLearningSync = true
                            }
                            .modifier(AccountSecondaryButtonStyle())
                            Button("退出学习通") {
                                store.logoutLearning()
                            }
                            .modifier(AccountDangerButtonStyle())
                        }
                    } else {
                        Button("打开学习通登录") {
                            showingLearningSync = true
                        }
                        .modifier(AccountPrimaryButtonStyle())
                    }
                }

                accountCard("完美校园") {
                    accountStatus(
                        store.campusLoggedIn ? "已登录，可读取余额与交易" : "未登录，只显示缓存",
                        active: store.campusLoggedIn
                    )
                    accountDescription("只读取校园卡余额和交易。完美校园只允许一个有效会话，本 App 登录可能使官方 App 下线。")
                    if store.campusLoggedIn {
                        Text(String(format: "¥%.2f", store.snapshot.card.balance))
                            .font(.system(size: 22, weight: .semibold))
                        HStack(spacing: 10) {
                            Button("刷新余额") {
                                Task { await store.refreshCampusCard() }
                            }
                            .modifier(AccountSecondaryButtonStyle())
                            Button("退出完美校园") {
                                store.logoutPerfectCampus()
                            }
                            .modifier(AccountDangerButtonStyle())
                        }
                    } else {
                        TextField("完美校园手机号", text: $campusPhone)
                            .keyboardType(.phonePad)
                            .textFieldStyle(.roundedBorder)
                        HStack(spacing: 10) {
                            TextField("短信验证码", text: $campusCode)
                                .keyboardType(.numberPad)
                                .textFieldStyle(.roundedBorder)
                            Button("发送") {
                                Task { await store.sendPerfectCampusCode(phone: campusPhone) }
                            }
                            .modifier(AccountSecondaryButtonStyle())
                        }
                        Button("登录完美校园") {
                            Task {
                                await store.loginPerfectCampus(phone: campusPhone, code: campusCode)
                            }
                        }
                        .modifier(AccountPrimaryButtonStyle())
                        .disabled(campusPhone.isEmpty || campusCode.isEmpty || store.campusBusy)
                    }
                    if !store.campusStatus.isEmpty {
                        Text(store.campusStatus)
                            .font(.system(size: 10))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }

                accountCard("U净") {
                    accountStatus(
                        store.ujingLoggedIn ? "已登录，可查看订单与消费" : "未登录，只显示缓存",
                        active: store.ujingLoggedIn
                    )
                    accountDescription("会话保存在 Keychain，只读取订单和近 30 天记录。")
                    if store.ujingLoggedIn {
                        HStack(spacing: 10) {
                            Button("刷新 U净") {
                                Task { await store.refreshUjing() }
                            }
                            .modifier(AccountSecondaryButtonStyle())
                            Button("退出 U净") {
                                store.logoutUjing()
                            }
                            .modifier(AccountDangerButtonStyle())
                        }
                    } else {
                        TextField("U净绑定手机号", text: $ujingPhone)
                            .keyboardType(.phonePad)
                            .textFieldStyle(.roundedBorder)
                        HStack(spacing: 10) {
                            TextField("短信验证码", text: $ujingCode)
                                .keyboardType(.numberPad)
                                .textFieldStyle(.roundedBorder)
                            Button("发送") {
                                Task { await store.sendUjingCode(phone: ujingPhone) }
                            }
                            .modifier(AccountSecondaryButtonStyle())
                        }
                        Button("登录 U净") {
                            Task { await store.loginUjing(phone: ujingPhone, code: ujingCode) }
                        }
                        .modifier(AccountPrimaryButtonStyle())
                        .disabled(ujingPhone.isEmpty || ujingCode.isEmpty || store.ujingBusy)
                    }
                    if !store.ujingStatus.isEmpty {
                        Text(store.ujingStatus)
                            .font(.system(size: 10))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }

                accountCard("VPN 与校园网") {
                    accountDescription("校园网可直连时无需 VPN；校外无法直连时，请先在奇安信 VPN 官方 App 中连接，再返回更新教务信息。")
                }

                accountCard("本机数据") {
                    accountDescription("清除后课程、成绩、校园卡缓存、首页布局、外观图片和 Keychain 账号都会被删除。")
                    Button {
                        confirmingClear = true
                    } label: {
                        Text("清除全部本地数据")
                            .frame(maxWidth: .infinity)
                    }
                    .modifier(AccountDangerButtonStyle())
                }

                if !store.statusMessage.isEmpty {
                    Text(store.statusMessage)
                        .font(.system(size: 10))
                        .foregroundStyle(AppTheme.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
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

    /// Android `CardBlock { AccountSectionTitle; ... }`：卡片标题 18sp 半粗，无强调条与右上角徽标。
    private func accountCard<Content: View>(
        _ title: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        SectionCard {
            Text(title)
                .font(.system(size: 18, weight: .semibold))
            content()
        }
    }

    /// Android `AccountStatusText`：12sp 半粗，已连接用成功色、未连接用提醒色。
    private func accountStatus(_ text: String, active: Bool) -> some View {
        Text(text)
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(active ? AppTheme.success : AppTheme.warning)
    }

    /// Android `AccountDescription`：10sp 二级文字。
    private func accountDescription(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 10))
            .foregroundStyle(AppTheme.textSecondary)
    }
}

/// Android `AccountPrimaryButton`：44dp 高、胶囊、Primary 填充。
private struct AccountPrimaryButtonStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(AppTheme.onAccent)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(AppTheme.accent, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// Android `AccountSecondaryButton`：44dp 高、胶囊、SurfaceVariant 底 + Primary 描边。
private struct AccountSecondaryButtonStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(AppTheme.accent)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(AppTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(AppTheme.accent.opacity(0.72), lineWidth: 1)
            }
    }
}

/// Android `AccountDangerButton`：44dp 高、胶囊、错误色 12% 底 + 错误色描边。
private struct AccountDangerButtonStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(AppTheme.danger)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(AppTheme.danger.opacity(0.12), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(AppTheme.danger.opacity(0.6), lineWidth: 1)
            }
    }
}
