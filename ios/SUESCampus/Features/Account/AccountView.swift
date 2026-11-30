import SwiftUI

struct AccountView: View {
    @EnvironmentObject private var store: AppStore
    @State private var username = ""
    @State private var password = ""
    @State private var campusPhone = ""
    @State private var campusCode = ""
    @State private var ujingPhone = ""
    @State private var ujingCode = ""
    @State private var activeWeb: WebDestination?
    @State private var showingAcademicSync = false
    @State private var confirmingClear = false

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageHeader(title: "账户与登录", subtitle: "账号资料只保存在本机")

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
                        .buttonStyle(.borderedProminent)
                        .tint(AppTheme.accent)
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
                        activeWeb = .learning
                    } label: {
                        Label("打开学习通登录", systemImage: "graduationcap.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(AppTheme.accent)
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
                            .buttonStyle(.borderedProminent)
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
                        .buttonStyle(.borderedProminent)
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
                            .buttonStyle(.borderedProminent)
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
                        .buttonStyle(.borderedProminent)
                        .tint(AppTheme.accent)
                        .disabled(ujingPhone.isEmpty || ujingCode.isEmpty || store.ujingBusy)
                    }
                    if !store.ujingStatus.isEmpty {
                        Text(store.ujingStatus)
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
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
            }
            .padding(16)
        }
        .appScreen()
        .onAppear {
            username = store.savedAcademicUsername
        }
        .sheet(item: $activeWeb) { destination in
            WebLoginView(title: destination.title, url: destination.url)
        }
        .fullScreenCover(isPresented: $showingAcademicSync) {
            AcademicSyncView()
                .environmentObject(store)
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
            Text("课程、成绩、校园卡缓存、首页布局和 Keychain 账号都会被删除。")
        }
    }
}

private enum WebDestination: String, Identifiable {
    case learning

    var id: String { rawValue }

    var title: String {
        switch self {
        case .learning: "学习通登录"
        }
    }

    var url: URL {
        switch self {
        case .learning:
            URL(string: "https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com")!
        }
    }
}
