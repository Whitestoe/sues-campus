import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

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
    @Environment(\.scenePhase) private var scenePhase

    private let columns = Array(
        repeating: GridItem(.flexible(), spacing: 10),
        count: 3
    )

    private struct BuiltinEntry {
        let name: String
        let symbol: String
        let page: AppPage
    }

    private var builtinEntries: [BuiltinEntry] {
        [
            BuiltinEntry(name: "完美校园", symbol: "完", page: .campusCard),
            BuiltinEntry(name: "奇安信VPN", symbol: "V", page: .account),
            BuiltinEntry(name: "U净", symbol: "U", page: .ujing)
        ]
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                // 与 Android `WebShortcutsPage.kt:159-202` 一致：标题卡右侧放「管理」。
                SectionCard {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text("便捷入口")
                                .font(.system(size: 19, weight: .semibold))
                            Text(
                                editing
                                    ? "点击图标编辑，长按图标拖动排序，点击 × 删除。"
                                    : "每行三个入口；自定义网站可设置图片和 VPN 要求。"
                            )
                            .font(.system(size: 11))
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer(minLength: 8)
                        Button(editing ? "完成" : "管理") {
                            editing.toggle()
                        }
                        .buttonStyle(.borderless)
                        .foregroundStyle(AppTheme.accent)
                        .disabled(links.items.isEmpty && !editing)
                    }
                }

                LazyVGrid(columns: columns, spacing: 12) {
                    // 与 Android `WebShortcutsPage.kt:203-226` 一致：内置「完美校园 / 奇安信 VPN / U净」三个入口，
                    // 点击跳到 App 内的对应页面，而不是外链网页。
                    ForEach(builtinEntries, id: \.name) { entry in
                        QuickLaunchTile(name: entry.name, symbol: entry.symbol) {
                            store.navigate(entry.page)
                        }
                    }
                }

                // Android `WebShortcutsPage.kt:227-234`：自定义网站小节标题始终展示。
                Text("自定义网站")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)

                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(links.items) { item in
                        QuickLinkTile(
                            item: item,
                            image: links.icon(for: item),
                            editing: editing,
                            onOpen: { open(item) },
                            onEdit: { editingLink = item },
                            onDelete: { links.remove(item) }
                        )
                        .if(editing) { view in
                            view
                                .onDrag {
                                    dragging = item
                                    return NSItemProvider(object: item.id.uuidString as NSString)
                                }
                                .onDrop(
                                    of: [UTType.text],
                                    delegate: QuickLinkDropDelegate(
                                        target: item,
                                        source: { dragging },
                                        move: { source, target in
                                            links.move(from: source, to: target)
                                        },
                                        finish: { dragging = nil }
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
        }
        .onDisappear {
            vpnWaitTask?.cancel()
        }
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
                    vpnHint = "等待 30 秒仍未检测到校园网直连。请确认奇安信 VPN 已连接校园节点后重试。"
                }
            }
        }
    }

    /// 尝试用官方 App 的 scheme 拉起奇安信 VPN；全部失败时给安装提示。
    private func openQaxVpn() {
        vpnHint = nil
        tryOpenScheme(["qaxvpn://", "qax://", "qaxsecure://"])
    }

    private func tryOpenScheme(_ candidates: [String]) {
        guard let raw = candidates.first, let url = URL(string: raw) else {
            vpnHint = "未检测到奇安信 VPN App；请先在 App Store 安装并连接，再返回本页。"
            return
        }
        UIApplication.shared.open(url, options: [:]) { opened in
            if !opened {
                tryOpenScheme(Array(candidates.dropFirst()))
            }
        }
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

/// Android `QuickLaunchTile`：内置入口与自定义入口同尺寸（宽高比 0.82、最小 136pt）。
private struct QuickLaunchTile: View {
    let name: String
    let symbol: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            GeometryReader { proxy in
                let width = proxy.size.width
                let iconSize: CGFloat = width < 120 ? 40 : 56
                let compact = width < 96
                VStack(spacing: compact ? 5 : 7) {
                    Text(symbol)
                        .font(.system(size: 22, weight: .semibold))
                        .foregroundStyle(AppTheme.accent)
                        .frame(width: iconSize, height: iconSize)
                        .background(AppTheme.accent.opacity(0.16))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    Text(name)
                        .font(.system(size: 13))
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .padding(12)
                .frame(width: proxy.size.width, height: proxy.size.height)
            }
            .aspectRatio(0.82, contentMode: .fit)
            .frame(minHeight: 136)
            .background(QuickLinkCardBackground())
        }
        .buttonStyle(.plain)
    }
}

/// Android `AddShortcutTile`：与普通入口同尺寸卡片；图标容器 + 26sp「＋」+ 13sp 文案。
private struct QuickLinkAddTile: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            GeometryReader { proxy in
                let width = proxy.size.width
                let iconSize: CGFloat = width < 120 ? 40 : 56
                VStack(spacing: 7) {
                    Text("＋")
                        .font(.system(size: 26, weight: .semibold))
                        .foregroundStyle(AppTheme.accent)
                        .frame(width: iconSize, height: iconSize)
                        .background(AppTheme.accent.opacity(0.16))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    Text("添加网站")
                        .font(.system(size: 13))
                        .foregroundStyle(AppTheme.accent)
                }
                .frame(width: proxy.size.width, height: proxy.size.height)
            }
            .aspectRatio(0.82, contentMode: .fit)
            .frame(minHeight: 136)
            .background(QuickLinkCardBackground())
        }
        .buttonStyle(.plain)
    }
}

private struct QuickLinkTile: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let item: QuickLink
    let image: UIImage?
    let editing: Bool
    let onOpen: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Button(action: editing ? onEdit : onOpen) {
                GeometryReader { proxy in
                    // Android `WebShortcutsPage.kt:432-433`：窄卡用 40dp，宽卡 56dp。
                    let iconSize: CGFloat = proxy.size.width < 120 ? 40 : 56
                    let compact = proxy.size.width < 96
                    // v1.3 三段固定结构：图标固定 / 名称吃掉剩余空间最多两行 /
                    // VPN 独立不可压缩状态行。长名称不再把标签挤出卡片。
                    VStack(spacing: compact ? 5 : 7) {
                        Group {
                            if let image {
                                Image(uiImage: image)
                                    .resizable()
                                    .scaledToFill()
                            } else {
                                ZStack {
                                    AppTheme.accent.opacity(0.16)
                                    Text(String(item.name.prefix(1)).uppercased())
                                        .font(.system(size: iconSize * 0.4, weight: .semibold))
                                        .foregroundStyle(AppTheme.accent)
                                }
                            }
                        }
                        .frame(width: iconSize, height: iconSize)
                        .clipShape(RoundedRectangle(cornerRadius: 14))

                        Text(item.name)
                            .font(.system(size: 13))
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(DesignTokens.Typography.maxLinesEntryName)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)

                        ZStack {
                            if item.requiresVpn {
                                Text("需 VPN")
                                    .font(.system(
                                        size: DesignTokens.Typography.entryStatus,
                                        weight: .semibold
                                    ))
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
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .aspectRatio(0.82, contentMode: .fit)
                .frame(minHeight: minimumTileHeight)
                .background(QuickLinkCardBackground())
            }
            .buttonStyle(.plain)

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
            }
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

private struct QuickLinkDropDelegate: DropDelegate {
    let target: QuickLink
    let source: () -> QuickLink?
    let move: (QuickLink, QuickLink) -> Void
    let finish: () -> Void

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
                                preparingIcon ? "正在准备图标…" : "选择并裁切图标",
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
            .navigationTitle(existing == nil ? "添加便捷入口" : "编辑便捷入口")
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
