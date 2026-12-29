import SwiftUI

/// 验证码行布局策略：辅助功能字号下把发送按钮移到输入框下方，
/// 不再用固定 90pt 宽度挤压验证码输入框与按钮标题。
enum AccountLoginLayoutPolicy {
    static func stacksCodeRow(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

/// 账户卡片操作行布局策略：辅助功能字号下把并排的两个胶囊按钮改为纵向堆叠，
/// 避免 12sp 按钮标题在大字号下被挤成多行并与胶囊底重叠。
enum AccountActionLayoutPolicy {
    static func stacksButtonRow(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

/// 账户页：对应 Android `MainActivity.kt:1382-1578` 的 `AccountPage`。
/// 结构：inset grouped 列表，按教务/学习通/完美校园/U净/本地数据分组；
/// 每组一个 Section header/footer，服务行是图标 + 标题 + 状态 + 操作按钮；
/// 主按钮 44pt 填充、次按钮 44pt 描边、危险按钮浅红底。
/// 登录输入全部放进弹窗（Android 用 `onConfigureAcademic` / `onLogin` 打开对话框），
/// 页面本身只保留状态与按钮。
struct AccountView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var showingAcademicSettings = false
    @State private var showingCampusLogin = false
    @State private var showingUjingLogin = false
    @State private var showingAcademicSync = false
    @State private var showingLearningSync = false
    @State private var confirmingClear = false
    @State private var openSyncAfterAcademicSettings = false

    var body: some View {
        List {
            Section {
                serviceRow(
                    icon: "graduationcap",
                    title: L10n.text("教务账号"),
                    status: store.savedAcademicUsername.isEmpty
                        ? L10n.text("尚未保存教务账号")
                        : L10n.format("已在本机加密保存：%@", store.savedAcademicUsername),
                    active: !store.savedAcademicUsername.isEmpty,
                    extra: nil
                ) {
                    Button("设置账号") { showingAcademicSettings = true }
                        .modifier(AccountSecondaryButtonStyle())
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("教务"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("账号仅用于自动填写，密码加密保存在本机。无法直连时再使用 VPN。"))
            }

            Section {
                serviceRow(
                    icon: "book.closed",
                    title: L10n.text("学习通"),
                    status: store.learningLoggedIn
                        ? (store.learningDisplayName.isEmpty ? L10n.text("已登录") : store.learningDisplayName)
                        : L10n.text("尚未登录"),
                    active: store.learningLoggedIn,
                    extra: nil
                ) {
                    if store.learningLoggedIn {
                        Button("同步学习通") { showingLearningSync = true }
                            .modifier(AccountSecondaryButtonStyle())
                    } else {
                        Button("登录学习通") { showingLearningSync = true }
                            .modifier(AccountPrimaryButtonStyle())
                    }
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("学习通"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("独立网页会话，不保存密码。"))
            }

            Section {
                serviceRow(
                    icon: "creditcard",
                    title: L10n.text("完美校园"),
                    status: store.campusLoggedIn ? L10n.text("已连接本机账户") : L10n.text("尚未连接"),
                    active: store.campusLoggedIn,
                    extra: store.campusStatus.isEmpty ? nil : store.campusStatus
                ) {
                    if store.campusLoggedIn {
                        Button("重新登录") { showingCampusLogin = true }
                            .modifier(AccountSecondaryButtonStyle())
                    } else {
                        Button("连接账号") { showingCampusLogin = true }
                            .modifier(AccountPrimaryButtonStyle())
                    }
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("完美校园"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("单会话登录，可能使官方完美校园下线。"))
            }

            Section {
                serviceRow(
                    icon: "washer",
                    title: L10n.text("U净"),
                    status: store.ujingLoggedIn
                        ? (store.ujingPhoneMasked.isEmpty ? L10n.text("已登录") : L10n.format("已登录 %@", store.ujingPhoneMasked))
                        : L10n.text("尚未登录"),
                    active: store.ujingLoggedIn,
                    extra: store.ujingStatus.isEmpty ? nil : store.ujingStatus
                ) {
                    if store.ujingLoggedIn {
                        Button("重新登录") { showingUjingLogin = true }
                            .modifier(AccountSecondaryButtonStyle())
                    } else {
                        Button("登录 U净") { showingUjingLogin = true }
                            .modifier(AccountPrimaryButtonStyle())
                    }
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("U净"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("只读洗衣、烘干和饮水记录；可能使官方 U净下线。"))
            }

            if !store.statusMessage.isEmpty {
                Section {
                    Text(store.statusMessage)
                        .font(.app(12))
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                        .appListRow()
                }
            }

            if store.learningLoggedIn || store.campusLoggedIn || store.ujingLoggedIn {
                Section {
                    if store.learningLoggedIn {
                        SettingsDestructiveRow(
                            title: L10n.text("退出学习通"),
                            subtitle: L10n.text("清除本机的学习通网页会话，可随时重新登录。"),
                            systemImage: "rectangle.portrait.and.arrow.right"
                        ) {
                            store.logoutLearning()
                        }
                        .appListRow()
                    }
                    if store.campusLoggedIn {
                        SettingsDestructiveRow(
                            title: L10n.text("断开完美校园"),
                            subtitle: L10n.text("移除本机保存的完美校园账户。"),
                            systemImage: "rectangle.portrait.and.arrow.right"
                        ) {
                            store.logoutPerfectCampus()
                        }
                        .appListRow()
                    }
                    if store.ujingLoggedIn {
                        SettingsDestructiveRow(
                            title: L10n.text("退出 U净"),
                            subtitle: L10n.text("清除本机保存的 U净登录状态。"),
                            systemImage: "rectangle.portrait.and.arrow.right"
                        ) {
                            store.logoutUjing()
                        }
                        .appListRow()
                    }
                } header: {
                    SettingsSectionHeader(title: L10n.text("退出登录"))
                } footer: {
                    SettingsSectionFooter(text: L10n.text("仅影响保存在本机的登录状态，不会修改学校或官方账户。"))
                }
            }

            Section {
                SettingsDestructiveRow(
                    title: L10n.text("清空本地数据"),
                    subtitle: L10n.text("退出全部账号，并删除本机缓存、配置和网页会话。"),
                    systemImage: "trash"
                ) {
                    confirmingClear = true
                }
                .appListRow()
            } header: {
                SettingsSectionHeader(title: L10n.text("本地数据"))
            } footer: {
                SettingsSectionFooter(text: L10n.text("此操作不可撤销，执行前会再次确认。"))
            }
        }
        .listStyle(.insetGrouped)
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

    // MARK: - 样式

    @ViewBuilder
    private func actionRow<Content: View>(
        @ViewBuilder content: () -> Content
    ) -> some View {
        if AccountActionLayoutPolicy.stacksButtonRow(for: dynamicTypeSize) {
            VStack(spacing: 10) {
                content()
            }
        } else {
            HStack(spacing: 10) {
                content()
            }
        }
    }

    /// 账户服务行：图标 + 标题 + 状态 + 可选额外说明 + 操作按钮区。
    /// 放进 inset grouped 列表的独立 Section，说明文字移到 Section footer。
    @ViewBuilder
    private func serviceRow<Actions: View>(
        icon: String,
        title: String,
        status: String,
        active: Bool,
        extra: String?,
        @ViewBuilder actions: () -> Actions
    ) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 12) {
                SettingsIcon(
                    systemName: icon,
                    tint: active ? AppTheme.success : AppTheme.warning
                )
                VStack(alignment: .leading, spacing: 3) {
                    Text(title)
                        .font(.app(15, weight: .semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(status)
                        .font(.app(12, style: .footnote, weight: .medium))
                        .foregroundStyle(active ? AppTheme.success : AppTheme.warning)
                        .fixedSize(horizontal: false, vertical: true)
                    if let extra, !extra.isEmpty {
                        Text(extra)
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 0)
            }
            actions()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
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
                        .font(.app(12))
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
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var phone = ""
    @State private var code = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("完美校园只允许一个有效会话，本 App 登录可能使官方 App 下线。")
                        .font(.app(12))
                        .foregroundStyle(AppTheme.textSecondary)
                    TextField("完美校园手机号", text: $phone)
                        .keyboardType(.phonePad)
                        .textFieldStyle(.roundedBorder)
                    if AccountLoginLayoutPolicy.stacksCodeRow(for: dynamicTypeSize) {
                        VStack(alignment: .leading, spacing: 10) {
                            codeField
                            sendCodeButton
                        }
                    } else {
                        HStack(spacing: 10) {
                            codeField
                            sendCodeButton
                                .frame(width: 90)
                        }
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
                            .font(.app(12))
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

    private var codeField: some View {
        TextField("短信验证码", text: $code)
            .keyboardType(.numberPad)
            .textFieldStyle(.roundedBorder)
            .accessibilityLabel(Text("短信验证码"))
    }

    private var sendCodeButton: some View {
        Button("发送") {
            Task { await store.sendPerfectCampusCode(phone: phone) }
        }
        .modifier(AccountSecondaryButtonStyle())
        .accessibilityLabel(Text("发送验证码"))
        .disabled(phone.isEmpty || store.campusBusy)
    }
}

// MARK: - U净登录弹窗

private struct UjingLoginSheet: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var phone = ""
    @State private var code = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("会话保存在 Keychain，只读取订单和近 30 天记录。")
                        .font(.app(12))
                        .foregroundStyle(AppTheme.textSecondary)
                    TextField("U净绑定手机号", text: $phone)
                        .keyboardType(.phonePad)
                        .textFieldStyle(.roundedBorder)
                    if AccountLoginLayoutPolicy.stacksCodeRow(for: dynamicTypeSize) {
                        VStack(alignment: .leading, spacing: 10) {
                            codeField
                            sendCodeButton
                        }
                    } else {
                        HStack(spacing: 10) {
                            codeField
                            sendCodeButton
                                .frame(width: 90)
                        }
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
                            .font(.app(12))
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

    private var codeField: some View {
        TextField("短信验证码", text: $code)
            .keyboardType(.numberPad)
            .textFieldStyle(.roundedBorder)
            .accessibilityLabel(Text("短信验证码"))
    }

    private var sendCodeButton: some View {
        Button("发送") {
            Task { await store.sendUjingCode(phone: phone) }
        }
        .modifier(AccountSecondaryButtonStyle())
        .accessibilityLabel(Text("发送验证码"))
        .disabled(phone.isEmpty || store.ujingBusy)
    }
}

// MARK: - 按钮样式

/// Android `AccountPrimaryButton`：44dp 高、胶囊、Primary 填充。
private struct AccountPrimaryButtonStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.app(12, weight: .medium))
            .foregroundStyle(AppTheme.onAccent)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(AppTheme.accent, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// Android `AccountSecondaryButton`：44dp 高、胶囊、SurfaceVariant 底 + Primary 描边。
private struct AccountSecondaryButtonStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.app(12, weight: .medium))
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
            .font(.app(12, weight: .medium))
            .foregroundStyle(AppTheme.danger)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(AppTheme.danger.opacity(0.12), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(AppTheme.danger.opacity(0.6), lineWidth: 1)
            }
    }
}
