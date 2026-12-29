import PhotosUI
import SwiftUI
import UIKit
import UniformTypeIdentifiers

/// 便捷入口网格列数策略：xxxLarge 与辅助功能字号减少列数，让入口名称与状态行
/// 有足够宽度换行，不再被固定三列压扁。
enum QuickLinksLayoutPolicy {
    static func columnCount(for dynamicTypeSize: DynamicTypeSize) -> Int {
        if dynamicTypeSize == .xxxLarge || dynamicTypeSize.isAccessibilitySize {
            return 1
        }
        if dynamicTypeSize == .xxLarge {
            return 2
        }
        return 3
    }
}

struct QuickLinksView: View {
    @EnvironmentObject private var store: AppStore
    @StateObject private var links = QuickLinkStore.shared
    @State private var editing = false
    @State private var showingAdd = false
    @State private var editingLink: QuickLink?
    @State private var dragging: QuickLink?
    @State private var pendingVpnLink: QuickLink?
    @State private var checkingLinkId: UUID?
    @State private var vpnWaitTask: Task<Void, Never>?
    @State private var vpnHint: String?
    @State private var openingExternalApp: BuiltinExternalApp?
    @State private var externalAppFailure: BuiltinExternalApp?
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var columns: [GridItem] {
        Array(
            repeating: GridItem(.flexible(), spacing: 10),
            count: QuickLinksLayoutPolicy.columnCount(for: dynamicTypeSize)
        )
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                // 与 Android `WebShortcutsPage.kt:159-202` 一致：标题卡右侧放「管理」。
                SectionCard(variant: .standard) {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text("便捷入口")
                                .font(.app(19, weight: .semibold))
                            Text(
                                editing
                                    ? L10n.text("点击图标编辑，长按图标拖动排序，点击 × 删除。")
                                    : L10n.text("每行三个入口；自定义网站可设置图片和 VPN 要求。")
                            )
                            .font(.app(12))
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer(minLength: 8)
                        Button(editing ? L10n.text("完成") : L10n.text("管理")) {
                            editing.toggle()
                        }
                        .buttonStyle(.borderless)
                        .foregroundStyle(AppTheme.accent)
                        .disabled(links.items.isEmpty && !editing)
                    }
                }

                LazyVGrid(columns: columns, spacing: 12) {
                    // 与 Android `WebShortcutsPage.kt:203-226`、`MainActivity.kt:833-840` 一致：
                    // 内置三个入口唤起各自的外部 App，不经过站内路由。
                    ForEach(BuiltinExternalApp.allCases) { entry in
                        QuickLaunchTile(name: entry.displayName, symbol: entry.symbol) {
                            open(target: entry.target)
                        }
                    }
                }

                if let externalAppFailure {
                    QuickLinkExternalAppFailureBanner(
                        app: externalAppFailure,
                        onOpenAppStore: { openAppStore(for: externalAppFailure) },
                        onDismiss: { self.externalAppFailure = nil }
                    )
                }

                // Android `WebShortcutsPage.kt:227-234`：自定义网站小节标题始终展示。
                Text("自定义网站")
                    .font(.app(12, weight: .semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)

                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(links.items) { item in
                        QuickLinkTile(
                            item: item,
                            editing: editing,
                            onOpen: { open(item) },
                            onEdit: { editingLink = item },
                            onDelete: { links.remove(item) }
                        )
                        .if(editing) { view in
                            view
                                .scaleEffect(isDragged(item) && !reduceMotion ? 1.04 : 1)
                                .shadow(
                                    color: .black.opacity(
                                        isDragged(item) ? (reduceMotion ? 0.16 : 0.22) : 0
                                    ),
                                    radius: isDragged(item) ? 12 : 0,
                                    x: 0,
                                    y: isDragged(item) ? 6 : 0
                                )
                                .zIndex(isDragged(item) ? 1 : 0)
                                .animation(dragAnimation, value: isDragged(item))
                                .onDrag {
                                    // 拖拽视觉只由 @State dragging 驱动；减弱动态效果时不播放过渡动画。
                                    withAnimation(dragAnimation) {
                                        dragging = item
                                    }
                                    QuickLinkDragFeedback.start()
                                    return NSItemProvider(object: item.id.uuidString as NSString)
                                }
                                .onDrop(
                                    of: [UTType.text],
                                    delegate: QuickLinkDropDelegate(
                                        target: item,
                                        source: { dragging },
                                        move: { source, target in
                                            // 只把数组重排放进动画事务；数据仍由 QuickLinkStore.move 负责。
                                            withAnimation(dragAnimation) {
                                                links.move(from: source, to: target)
                                            }
                                            QuickLinkDragFeedback.reorder()
                                        },
                                        finish: {
                                            guard dragging != nil else { return }
                                            withAnimation(
                                                reduceMotion ? nil : .easeOut(duration: 0.18)
                                            ) {
                                                dragging = nil
                                            }
                                            QuickLinkDragFeedback.drop()
                                        }
                                    )
                                )
                        }
                    }

                    if !editing || links.items.isEmpty {
                        QuickLinkAddTile { showingAdd = true }
                    }
                }

                if let vpnHint {
                    Text(vpnHint)
                        .font(.caption)
                        .foregroundStyle(AppTheme.warning)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(AppTheme.warning.opacity(0.12))
                        .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.card))
                        .onTapGesture { self.vpnHint = nil }
                }

            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .sheet(isPresented: $showingAdd) {
            QuickLinkEditorView(
                existing: nil,
                existingImage: nil
            ) { name, url, requiresVpn, image, _ in
                links.add(
                    name: name,
                    url: url,
                    requiresVpn: requiresVpn,
                    image: image
                )
            }
            .presentationDetents([.medium, .large])
            .environmentObject(AppearanceStore.shared)
        }
        .sheet(item: $editingLink) { item in
            QuickLinkEditorView(
                existing: item,
                existingImage: links.icon(for: item)
            ) { name, url, requiresVpn, image, removeIcon in
                links.update(
                    item,
                    name: name,
                    url: url,
                    requiresVpn: requiresVpn,
                    image: image,
                    removeIcon: removeIcon
                )
            }
            .presentationDetents([.medium, .large])
            .environmentObject(AppearanceStore.shared)
        }
        .alert(
            "需要手动连接 VPN",
            isPresented: Binding(
                get: { pendingVpnLink != nil },
                set: { if !$0 { pendingVpnLink = nil } }
            )
        ) {
            Button("取消", role: .cancel) {
                vpnWaitTask?.cancel()
                pendingVpnLink = nil
            }
            Button("打开奇安信 VPN") {
                openQaxVpn()
            }
            Button("重新检测") {
                startVpnWait()
            }
            Button("仍要打开") {
                if let link = pendingVpnLink {
                    openWebsite(link)
                }
                vpnWaitTask?.cancel()
                pendingVpnLink = nil
            }
        } message: {
            Text("当前未检测到校园网直连。iOS 不允许本 App 自动连接奇安信 VPN：请先连接 VPN，回到本页会自动重试；30 秒内未就绪会再次提示。")
        }
        .onChange(of: scenePhase) { _, phase in
            // 对齐 Android `awaitVpnThenOpen`：从 VPN App 回到本页时自动重试。
            if phase == .active, pendingVpnLink != nil {
                startVpnWait()
            }
            // 拖拽被系统取消（例如落在任何卡片之外）时没有 performDrop 回调，
            // 回到前台时清掉抬起状态，避免卡片一直放大/带阴影。
            if phase == .active, dragging != nil {
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.18)) {
                    dragging = nil
                }
            }
        }
        .onChange(of: editing) { _, isEditing in
            if !isEditing, dragging != nil {
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.18)) {
                    dragging = nil
                }
            }
        }
        .onDisappear {
            vpnWaitTask?.cancel()
            dragging = nil
        }
    }

    /// 只有真正的拖拽状态才让对应卡片放大并显示阴影。
    private func isDragged(_ item: QuickLink) -> Bool {
        dragging?.id == item.id
    }

    private var dragAnimation: Animation? {
        reduceMotion ? nil : .spring(response: 0.28, dampingFraction: 0.8)
    }

    /// 弹窗出现后每 3 秒探测一次，最多等 30 秒；连上即自动打开，超时给提示。
    private func startVpnWait() {
        vpnWaitTask?.cancel()
        vpnWaitTask = Task {
            let deadline = Date().addingTimeInterval(30)
            while !Task.isCancelled, Date() < deadline {
                try? await Task.sleep(nanoseconds: 3_000_000_000)
                if Task.isCancelled { return }
                if await CampusNetworkProbe.isAvailable() {
                    await MainActor.run {
                        if let link = pendingVpnLink { openWebsite(link) }
                        pendingVpnLink = nil
                    }
                    return
                }
            }
            if !Task.isCancelled {
                await MainActor.run {
                    vpnHint = L10n.text("等待 30 秒仍未检测到校园网直连。请确认奇安信 VPN 已连接校园节点后重试。")
                }
            }
        }
    }

    /// 尝试拉起奇安信 VPN（沿用既有的三个候选手写）；全部失败时显示安装/手动打开提示。
    private func openQaxVpn() {
        vpnHint = nil
        openExternalApp(.qiAnXinVPN)
    }

    /// 目标分派：只有 `.inApp` 才能调用 `store.navigate`；外部 App 永不落入站内路由。
    private func open(target: QuickLaunchTarget) {
        switch target {
        case .inApp(let page):
            store.navigate(page)
        case .externalApp(let app):
            openExternalApp(app)
        }
    }

    /// 统一的外部 App 打开入口。
    ///
    /// 只有 `UIApplication.open` 完成回调报告 `opened == true` 才算成功。没有已验证的
    /// 候选地址，或所有候选都失败时，只显示失败提示，绝不静默跳转到无关站内页。
    private func openExternalApp(_ app: BuiltinExternalApp) {
        guard openingExternalApp == nil else { return }
        externalAppFailure = nil
        let plan = app.launchPlan
        guard let firstURL = plan.firstURL else {
            showExternalAppFailure(app)
            return
        }
        openingExternalApp = app
        attemptExternalAppOpen(app, url: firstURL, remainingURLs: Array(plan.urls.dropFirst()))
    }

    private func attemptExternalAppOpen(
        _ app: BuiltinExternalApp,
        url: URL,
        remainingURLs: [URL]
    ) {
        UIApplication.shared.open(url, options: [:]) { opened in
            let decision = ExternalAppLaunchPolicy.decision(
                opened: opened,
                remainingURLs: remainingURLs
            )
            // UIKit 不保证完成回调在主线程；状态变更与后续尝试统一回到主线程。
            DispatchQueue.main.async {
                switch decision {
                case .opened:
                    if openingExternalApp == app {
                        openingExternalApp = nil
                    }
                case .tryNext(let nextURL):
                    attemptExternalAppOpen(
                        app,
                        url: nextURL,
                        remainingURLs: Array(remainingURLs.dropFirst())
                    )
                case .failed:
                    showExternalAppFailure(app)
                }
            }
        }
    }

    private func showExternalAppFailure(_ app: BuiltinExternalApp) {
        openingExternalApp = nil
        externalAppFailure = app
    }

    private func openAppStore(for app: BuiltinExternalApp) {
        guard let url = app.appStoreURL else { return }
        UIApplication.shared.open(url)
    }

    private func open(_ item: QuickLink) {
        guard !editing else { return }
        if item.requiresVpn {
            guard checkingLinkId == nil else { return }
            checkingLinkId = item.id
            Task {
                let campusAvailable = await CampusNetworkProbe.isAvailable()
                await MainActor.run {
                    checkingLinkId = nil
                    if campusAvailable {
                        openWebsite(item)
                    } else {
                        pendingVpnLink = item
                        startVpnWait()
                    }
                }
            }
        } else {
            openWebsite(item)
        }
    }

    private func openWebsite(_ item: QuickLink) {
        guard let url = normalizedURL(item.url) else {
            return
        }
        UIApplication.shared.open(url)
    }
}

/// Android `QuickLaunchTile`：内置入口与自定义入口同为卡片，高度由内容与最小 136pt 决定，
/// 大字号下随最小高度/系统字号增长，不再用固定宽高比裁切。
private struct QuickLaunchTile: View {
    let name: String
    let symbol: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 7) {
                Text(symbol)
                    .font(.app(22, weight: .semibold))
                    .foregroundStyle(AppTheme.accent)
                    .frame(width: 48, height: 48)
                    .background(AppTheme.accent.opacity(0.16))
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                Text(name)
                    .font(.app(13))
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
            }
            .padding(12)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 136 + Font.entryTileFontExtra)
            .background(QuickLinkCardBackground())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(name))
    }
}

/// Android `AddShortcutTile`：与普通入口同尺寸卡片；图标容器 + 26sp「＋」+ 13sp 文案。
private struct QuickLinkAddTile: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 7) {
                Text("＋")
                    .font(.app(26, weight: .semibold))
                    .foregroundStyle(AppTheme.accent)
                    .frame(width: 48, height: 48)
                    .background(AppTheme.accent.opacity(0.16))
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                Text("添加网站")
                    .font(.app(13))
                    .foregroundStyle(AppTheme.accent)
            }
            .padding(12)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 136 + Font.entryTileFontExtra)
            .background(QuickLinkCardBackground())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text("添加网站"))
    }
}

private struct QuickLinkTile: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let item: QuickLink
    @State private var image: UIImage? = nil
    let editing: Bool
    let onOpen: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void

    var body: some View {
        let iconSize: CGFloat = QuickLinksLayoutPolicy.columnCount(for: dynamicTypeSize) == 3 ? 44 : 56
        ZStack(alignment: .topTrailing) {
            Button(action: editing ? onEdit : onOpen) {
                // 三段结构：图标 / 名称（大字号可完整换行）/ VPN 状态行。
                // 高度由内容与最小高度共同决定，不再用固定宽高比裁切。
                VStack(spacing: 7) {
                    Group {
                        if let image {
                            Image(uiImage: image)
                                .resizable()
                                .scaledToFill()
                        } else {
                            ZStack {
                                AppTheme.accent.opacity(0.16)
                                Text(String(item.name.prefix(1)).uppercased())
                                    .font(.app(iconSize * 0.4, weight: .semibold))
                                    .foregroundStyle(AppTheme.accent)
                            }
                        }
                    }
                    .frame(width: iconSize, height: iconSize)
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                    Text(item.name)
                        .font(.app(13))
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(
                            dynamicTypeSize.isAccessibilitySize
                                ? nil
                                : DesignTokens.Typography.maxLinesEntryName
                        )
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)

                    ZStack {
                        if item.requiresVpn {
                            Text("需 VPN")
                                .font(.app(DesignTokens.Typography.entryStatus,
                                    weight: .semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 2)
                                .background(AppTheme.background.opacity(0.62), in: Capsule())
                        }
                    }
                    .frame(
                        maxWidth: .infinity,
                        minHeight: DesignTokens.Typography.titleRowHeight
                    )
                    .fixedSize(horizontal: false, vertical: true)
                }
                .padding(GeneratedDesignTokens.Space.xs)
                .frame(maxWidth: .infinity)
                .frame(minHeight: minimumTileHeight + Font.entryTileFontExtra)
                .background(QuickLinkCardBackground())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(
                Text(item.requiresVpn ? L10n.format("%@，需 VPN", item.name) : item.name)
            )
            .accessibilityHint(Text(editing ? L10n.text("编辑入口") : L10n.text("打开入口")))

            if editing {
                Button(action: onDelete) {
                    ZStack {
                        Circle()
                            .fill(AppTheme.danger.opacity(0.20))
                            .frame(width: 26, height: 26)
                            .overlay {
                                Circle().stroke(AppTheme.danger.opacity(0.7), lineWidth: 1)
                            }
                        Image(systemName: "xmark")
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(AppTheme.danger)
                    }
                    .frame(
                        width: DesignTokens.Touch.minTarget,
                        height: DesignTokens.Touch.minTarget
                    )
                }
                .buttonStyle(.plain)
                .padding(5)
                .accessibilityLabel(Text(L10n.format("删除%@", item.name)))
            }
        }
        .task(id: item.iconFileName) {
            let loaded = await QuickLinkStore.shared.loadIcon(for: item)
            // 图标被再次替换/移除时旧任务会取消，晚到的旧图不能覆盖当前状态。
            guard !Task.isCancelled else { return }
            image = loaded
        }
    }

    private var minimumTileHeight: CGFloat {
        switch dynamicTypeSize {
        case .xSmall, .small, .medium, .large:
            136
        case .xLarge:
            144
        case .xxLarge:
            152
        case .xxxLarge:
            160
        case .accessibility1:
            176
        case .accessibility2:
            184
        case .accessibility3:
            192
        case .accessibility4:
            200
        case .accessibility5:
            208
        @unknown default:
            160
        }
    }
}

private struct QuickLinkCardBackground: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let mode = appearance.settings.appearanceMode.themeMode(
            systemDark: colorScheme == .dark
        )
        let palette = AppPalette.resolve(appearance.settings, mode: mode)
        let spec = surfaceSpec(
            .entryTile,
            appearance: appearance,
            palette: palette,
            mode: mode
        )
        RoundedRectangle(cornerRadius: DesignTokens.Radius.entryTile)
            .fill(
                LinearGradient(
                    colors: spec.colors,
                    startPoint: .top,
                    endPoint: .bottom
                )
            )
            .opacity(spec.surfaceOpacity)
            .overlay {
                RoundedRectangle(cornerRadius: DesignTokens.Radius.entryTile)
                    .stroke(spec.strokeColor.opacity(spec.strokeAlpha), lineWidth: 1)
            }
    }
}

/// 外部 App 打开失败提示：常驻在入口网格下方，给出安装/手动打开指引与 App Store 兜底入口。
private struct QuickLinkExternalAppFailureBanner: View {
    let app: BuiltinExternalApp
    let onOpenAppStore: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(.app(15, weight: .semibold))
                .foregroundStyle(AppTheme.warning)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 6) {
                Text(ExternalAppLaunchPolicy.failureTitle(for: app))
                    .font(.app(13, weight: .semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(ExternalAppLaunchPolicy.failureHint(for: app))
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 16) {
                    if app.appStoreURL != nil {
                        Button("前往 App Store", action: onOpenAppStore)
                            .font(.app(12, weight: .semibold))
                            .foregroundStyle(AppTheme.accent)
                            .buttonStyle(.borderless)
                    }
                    Button("关闭", action: onDismiss)
                        .font(.app(12, weight: .semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                        .buttonStyle(.borderless)
                }
                .padding(.top, 2)
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                .fill(AppTheme.warning.opacity(0.12))
        )
        .overlay {
            RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                .stroke(AppTheme.warning.opacity(0.35), lineWidth: 1)
        }
    }
}

/// 拖拽触觉：起拖、跨过其他入口、落点。UIKit 生成器可在当前 iOS 17 目标上直接使用。
@MainActor
private enum QuickLinkDragFeedback {
    static func start() {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
    }

    static func reorder() {
        UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: 0.7)
    }

    static func drop() {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred(intensity: 0.9)
    }
}

private struct QuickLinkDropDelegate: DropDelegate {
    let target: QuickLink
    let source: () -> QuickLink?
    let move: (QuickLink, QuickLink) -> Void
    let finish: () -> Void

    /// 只接受本页正在拖动的入口；其他来源的文本拖入不处理。
    func validateDrop(info: DropInfo) -> Bool {
        source() != nil
    }

    func dropUpdated(info: DropInfo) -> DropProposal? {
        DropProposal(operation: .move)
    }

    func dropEntered(info: DropInfo) {
        guard let source = source(), source != target else { return }
        move(source, target)
    }

    func performDrop(info: DropInfo) -> Bool {
        finish()
        return true
    }
}

private struct QuickLinkEditorView: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss
    let existing: QuickLink?
    let onSave: (String, String, Bool, UIImage?, Bool) -> Void

    @State private var name: String
    @State private var url: String
    @State private var requiresVpn: Bool
    @State private var photoItem: PhotosPickerItem?
    @State private var cropRequest: ImageCropRequest?
    @State private var image: UIImage?
    @State private var removeIcon = false
    @State private var preparingIcon = false
    @State private var iconError = ""

    init(
        existing: QuickLink?,
        existingImage: UIImage?,
        onSave: @escaping (String, String, Bool, UIImage?, Bool) -> Void
    ) {
        self.existing = existing
        self.onSave = onSave
        _name = State(initialValue: existing?.name ?? "")
        _url = State(initialValue: existing?.url ?? "")
        _requiresVpn = State(initialValue: existing?.requiresVpn ?? false)
        _image = State(initialValue: existingImage)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("网站") {
                    TextField("网站名称", text: $name)
                    TextField("https://example.com", text: $url)
                        .textInputAutocapitalization(.never)
                        .keyboardType(.URL)
                    Toggle("需要校园网或 VPN", isOn: $requiresVpn)
                }

                Section("图标") {
                    HStack {
                        iconPreview
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label(
                                preparingIcon ? L10n.text("正在准备图标…") : L10n.text("选择并裁切图标"),
                                systemImage: "photo"
                            )
                        }
                        .disabled(preparingIcon)
                    }
                    Text("未上传图片时显示网站名称第一个字。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    if !iconError.isEmpty {
                        Text(iconError)
                            .font(.caption)
                            .foregroundStyle(AppTheme.danger)
                    }
                    if image != nil || (existing?.iconFileName != nil && !removeIcon) {
                        Button("移除图标", role: .destructive) {
                            image = nil
                            removeIcon = true
                            photoItem = nil
                        }
                    }
                }

                if requiresVpn {
                    Section {
                        Text("校园网环境直接打开；无法直连时提示先手动连接奇安信 VPN。")
                            .font(.caption)
                            .foregroundStyle(AppTheme.gold)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(AppTheme.background)
            .appScreen(standalone: true)
            .navigationTitle(existing == nil ? L10n.text("添加便捷入口") : L10n.text("编辑便捷入口"))
            .navigationBarTitleDisplayMode(.inline)
            .onChange(of: name) { _, value in
                if value.count > 30 {
                    name = String(value.prefix(30))
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        guard let normalized = normalizedURL(url) else { return }
                        onSave(
                            name.trimmingCharacters(in: .whitespacesAndNewlines),
                            normalized.absoluteString,
                            requiresVpn,
                            image,
                            removeIcon
                        )
                        dismiss()
                    }
                    .disabled(
                        name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                            normalizedURL(url) == nil
                    )
                }
            }
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task {
                    preparingIcon = true
                    defer { preparingIcon = false }
                    do {
                        guard let data = try await item.loadTransferable(type: Data.self) else {
                            throw ImageProcessingError.invalidImage
                        }
                        let prepared = try await Task.detached(priority: .userInitiated) {
                            try ImageProcessing.prepare(data: data)
                        }.value
                        cropRequest = .shortcutIcon(prepared)
                        photoItem = nil
                        iconError = ""
                    } catch {
                        photoItem = nil
                        iconError = error.localizedDescription
                    }
                }
            }
        }
        .fullScreenCover(item: $cropRequest) { request in
            ImageCropView(request: request) { cropped in
                image = cropped
                removeIcon = false
            }
            .environmentObject(appearance)
        }
    }

    @ViewBuilder
    private var iconPreview: some View {
        if let image {
            Image(uiImage: image)
                .resizable()
                .scaledToFill()
                .frame(width: 58, height: 58)
                .clipShape(RoundedRectangle(cornerRadius: 14))
        } else {
            ZStack {
                AppTheme.accent.opacity(0.16)
                Text(String(name.prefix(1)).uppercased())
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(AppTheme.accent)
            }
            .frame(width: 58, height: 58)
            .clipShape(RoundedRectangle(cornerRadius: 14))
        }
    }
}

private func normalizedURL(_ value: String) -> URL? {
    let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
    guard !trimmed.isEmpty else { return nil }
    let candidate = trimmed.hasPrefix("http://") || trimmed.hasPrefix("https://")
        ? trimmed
        : "https://\(trimmed)"
    guard let components = URLComponents(string: candidate),
          ["http", "https"].contains(components.scheme?.lowercased() ?? ""),
          components.host?.isEmpty == false else {
        return nil
    }
    return components.url
}

private extension View {
    @ViewBuilder
    func `if`<Content: View>(
        _ condition: Bool,
        transform: (Self) -> Content
    ) -> some View {
        if condition {
            transform(self)
        } else {
            self
        }
    }
}
