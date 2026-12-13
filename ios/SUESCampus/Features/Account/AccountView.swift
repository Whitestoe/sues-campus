import SwiftUI

/// 账户页：对应 Android `MainActivity.kt:1382-1578` 的 `AccountPage`。
/// 结构：无页面大标题，若干卡片；每张卡 18sp 半粗标题、12sp 状态、10sp 说明；
/// 主按钮 44pt 填充、次按钮 44pt 描边、危险按钮浅红底。
/// 登录输入全部放进弹窗（Android 用 `onConfigureAcademic` / `onLogin` 打开对话框），
/// 页面本身只保留状态与按钮。
struct AccountView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showingAcademicSettings = false
    @State private var showingCampusLogin = false
    @State private var showingUjingLogin = false
    @State private var showingAcademicSync = false
    @State private var showingLearningSync = false
    @State private var confirmingClear = false
    @State private var openSyncAfterAcademicSettings = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                academicCard
                learningCard
                campusCard
                ujingCard
                localDataCard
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
        .sheet(isPresented: $showingAcademicSettings, onDismiss: {
            // 先等设置页真正消失，再打开同步页，避免两个 sheet 抢同一个呈现事务。
            if openSyncAfterAcademicSettings {
                openSyncAfterAcademicSettings = false
                showingAcademicSync = true
            }
        }) {
            AcademicAccountSheet(onOpenLogin: {
                openSyncAfterAcademicSettings = true
                showingAcademicSettings = false
            })
            .environmentObject(store)
        }
        .sheet(isPresented: $showingCampusLogin) {
            CampusLoginSheet()
                .environmentObject(store)
        }
        .sheet(isPresented: $showingUjingLogin) {
            UjingLoginSheet()
                .environmentObject(store)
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
        .confirmationDialog("确认清空本地数据？", isPresented: $confirmingClear) {
            Button("清空", role: .destructive) {
                store.clearAllData()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("退出全部账号，并删除本机缓存、配置和网页会话。")
        }
    }

    // MARK: - 卡片

    private var academicCard: some View {
        accountCard("教务账号") {
            let username = store.savedAcademicUsername
            let saved = !username.isEmpty
            accountStatus(
                saved ? "已在本机加密保存：\(username)" : "尚未保存教务账号",
                active: saved
            )
            accountDescription("账号仅用于自动填写，密码加密保存在本机。无法直连时再使用 VPN。")
            Button("设置账号") { showingAcademicSettings = true }
                .modifier(AccountSecondaryButtonStyle())
        }
    }

    private var learningCard: some View {
        accountCard("学习通") {
            let connected = store.learningLoggedIn
            accountStatus(
                connected
                    ? (store.learningDisplayName.isEmpty ? "已登录" : store.learningDisplayName)
                    : "尚未登录",
                active: connected
            )
            accountDescription("独立网页会话，不保存密码。")
            if connected {
                HStack(spacing: 10) {
                    Button("切换账号") { showingLearningSync = true }
                        .modifier(AccountSecondaryButtonStyle())
                    Button("退出学习通") { store.logoutLearning() }
                        .modifier(AccountDangerButtonStyle())
                }
            } else {
                Button("登录学习通") { showingLearningSync = true }
                    .modifier(AccountPrimaryButtonStyle())
            }
        }
    }

    private var campusCard: some View {
        accountCard("完美校园") {
            accountStatus(
                store.campusLoggedIn ? "已连接本机账户" : "尚未连接",
                active: store.campusLoggedIn
            )
            if store.campusLoggedIn {
                HStack(spacing: 10) {
                    Button("重新登录") { showingCampusLogin = true }
                        .modifier(AccountSecondaryButtonStyle())
                    Button("断开") { store.logoutPerfectCampus() }
                        .modifier(AccountDangerButtonStyle())
                }
            } else {
                Button("连接账号") { showingCampusLogin = true }
                    .modifier(AccountPrimaryButtonStyle())
            }
            accountDescription("单会话登录，可能使官方完美校园下线。")
            if !store.campusStatus.isEmpty {
                Text(store.campusStatus)
                    .font(.system(size: 10))
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
    }

    private var ujingCard: some View {
        accountCard("U净") {
            accountStatus(
                store.ujingLoggedIn
                    ? (store.ujingPhoneMasked.isEmpty ? "已登录" : "已登录 \(store.ujingPhoneMasked)")
                    : "尚未登录",
                active: store.ujingLoggedIn
            )
            accountDescription("只读洗衣、烘干和饮水记录；可能使官方 U净下线。")
            if store.ujingLoggedIn {
                HStack(spacing: 10) {
                    Button("重新登录") { showingUjingLogin = true }
                        .modifier(AccountSecondaryButtonStyle())
                    Button("退出 U净") { store.logoutUjing() }
                        .modifier(AccountDangerButtonStyle())
                }
            } else {
                Button("登录 U净") { showingUjingLogin = true }
                    .modifier(AccountPrimaryButtonStyle())
            }
            if !store.ujingStatus.isEmpty {
                Text(store.ujingStatus)
                    .font(.system(size: 10))
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
    }

    private var localDataCard: some View {
        accountCard("本地数据") {
            accountDescription("退出全部账号，并删除本机缓存、配置和网页会话。")
            Button {
                confirmingClear = true
            } label: {
                Text("清空本地数据")
                    .frame(maxWidth: .infinity)
            }
            .modifier(AccountDangerButtonStyle())
        }
    }

    // MARK: - 样式

    /// Android `CardBlock { AccountSectionTitle; ... }`：18sp 半粗标题，无强调条与徽标。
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

    /// Android `AccountStatusText`：12sp 半粗，已连接成功色、未连接提醒色。
    private func accountStatus(_ text: String, active: Bool) -> some View {
        Text(text)
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(active ? AppTheme.success : AppTheme.warning)
            .lineLimit(2)
    }

    /// Android `AccountDescription`：10sp 二级文字。
    private func accountDescription(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 10))
            .foregroundStyle(AppTheme.textSecondary)
    }
}

// MARK: - 教务账号设置弹窗

private struct AcademicAccountSheet: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var username = ""
    @State private var password = ""
    let onOpenLogin: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("账号仅用于自动填写，密码加密保存在本机 Keychain。")
                        .font(.system(size: 11))
                        .foregroundStyle(AppTheme.textSecondary)
                    TextField("学号或账号", text: $username)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .textFieldStyle(.roundedBorder)
                    SecureField("密码", text: $password)
                        .textFieldStyle(.roundedBorder)
                    Button("保存账号") {
                        if store.saveAcademicCredentials(username: username, password: password) {
                            password = ""
                            dismiss()
                        }
                    }
                    .modifier(AccountPrimaryButtonStyle())
                    .disabled(
                        username.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                            password.isEmpty
                    )
                    Button("打开教务登录（网页）") {
                        onOpenLogin()
                        dismiss()
                    }
                    .modifier(AccountSecondaryButtonStyle())
                }
                .padding(16)
            }
            .navigationTitle("设置教务账号")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
            .onAppear { username = store.savedAcademicUsername }
        }
    }
}

// MARK: - 完美校园登录弹窗

private struct CampusLoginSheet: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var phone = ""
    @State private var code = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("完美校园只允许一个有效会话，本 App 登录可能使官方 App 下线。")
                        .font(.system(size: 11))
                        .foregroundStyle(AppTheme.textSecondary)
                    TextField("完美校园手机号", text: $phone)
                        .keyboardType(.phonePad)
                        .textFieldStyle(.roundedBorder)
                    HStack(spacing: 10) {
                        TextField("短信验证码", text: $code)
                            .keyboardType(.numberPad)
                            .textFieldStyle(.roundedBorder)
                        Button("发送") {
                            Task { await store.sendPerfectCampusCode(phone: phone) }
                        }
                        .modifier(AccountSecondaryButtonStyle())
                        .frame(width: 90)
                        .disabled(phone.isEmpty || store.campusBusy)
                    }
                    Button("连接账号") {
                        Task {
                            await store.loginPerfectCampus(phone: phone, code: code)
                            if store.campusLoggedIn { dismiss() }
                        }
                    }
                    .modifier(AccountPrimaryButtonStyle())
                    .disabled(phone.isEmpty || code.isEmpty || store.campusBusy)
                    if !store.campusStatus.isEmpty {
                        Text(store.campusStatus)
                            .font(.system(size: 10))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                .padding(16)
            }
            .navigationTitle("连接完美校园")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
        }
    }
}

// MARK: - U净登录弹窗

private struct UjingLoginSheet: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var phone = ""
    @State private var code = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("会话保存在 Keychain，只读取订单和近 30 天记录。")
                        .font(.system(size: 11))
                        .foregroundStyle(AppTheme.textSecondary)
                    TextField("U净绑定手机号", text: $phone)
                        .keyboardType(.phonePad)
                        .textFieldStyle(.roundedBorder)
                    HStack(spacing: 10) {
                        TextField("短信验证码", text: $code)
                            .keyboardType(.numberPad)
                            .textFieldStyle(.roundedBorder)
                        Button("发送") {
                            Task { await store.sendUjingCode(phone: phone) }
                        }
                        .modifier(AccountSecondaryButtonStyle())
                        .frame(width: 90)
                        .disabled(phone.isEmpty || store.ujingBusy)
                    }
                    Button("登录 U净") {
                        Task {
                            await store.loginUjing(phone: phone, code: code)
                            if store.ujingLoggedIn { dismiss() }
                        }
                    }
                    .modifier(AccountPrimaryButtonStyle())
                    .disabled(phone.isEmpty || code.isEmpty || store.ujingBusy)
                    if !store.ujingStatus.isEmpty {
                        Text(store.ujingStatus)
                            .font(.system(size: 10))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                .padding(16)
            }
            .navigationTitle("登录 U净")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
        }
    }
}

// MARK: - 按钮样式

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
