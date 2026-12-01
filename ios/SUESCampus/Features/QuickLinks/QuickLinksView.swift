import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

struct QuickLinksView: View {
    @StateObject private var links = QuickLinkStore.shared
    @State private var editing = false
    @State private var showingAdd = false
    @State private var dragging: QuickLink?
    @State private var pendingVpnLink: QuickLink?

    private let columns = Array(
        repeating: GridItem(.flexible(), spacing: 10),
        count: 3
    )

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                SectionCard {
                    HStack {
                        VStack(alignment: .leading, spacing: 3) {
                            Text("便捷入口")
                                .font(.title3.weight(.bold))
                            Text(
                                editing
                                    ? "长按图标拖动排序，点击 × 删除自定义网站。"
                                    : "每行三个入口；自定义网站可设置图片和 VPN 要求。"
                            )
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer()
                        Button(editing ? "完成" : "管理") {
                            editing.toggle()
                        }
                        .buttonStyle(.bordered)
                        .tint(AppTheme.accent)
                        .disabled(links.items.isEmpty && !editing)
                    }
                }

                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(links.items) { item in
                        QuickLinkTile(
                            item: item,
                            image: links.icon(for: item),
                            editing: editing,
                            onOpen: { open(item) },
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

                    if !editing {
                        Button {
                            showingAdd = true
                        } label: {
                            VStack(spacing: 8) {
                                Text("＋")
                                    .font(.system(size: 34, weight: .light))
                                    .foregroundStyle(AppTheme.accent)
                                Text("添加网站")
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.accent)
                            }
                            .frame(maxWidth: .infinity)
                            .aspectRatio(0.82, contentMode: .fit)
                            .background(
                                AppTheme.surface,
                                in: RoundedRectangle(cornerRadius: 16)
                            )
                            .overlay {
                                RoundedRectangle(cornerRadius: 16)
                                    .stroke(AppTheme.divider, lineWidth: 1)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }

                if links.items.isEmpty {
                    EmptyHint(text: "还没有网站，点击加号添加。")
                }
            }
            .padding(16)
        }
        .appScreen()
        .sheet(isPresented: $showingAdd) {
            AddQuickLinkView { name, url, requiresVpn, image in
                links.add(
                    name: name,
                    url: url,
                    requiresVpn: requiresVpn,
                    image: image
                )
            }
            .presentationDetents([.medium, .large])
        }
        .alert(
            "需要手动连接 VPN",
            isPresented: Binding(
                get: { pendingVpnLink != nil },
                set: { if !$0 { pendingVpnLink = nil } }
            )
        ) {
            Button("取消", role: .cancel) {
                pendingVpnLink = nil
            }
            Button("仍要打开") {
                if let link = pendingVpnLink {
                    openWebsite(link)
                }
                pendingVpnLink = nil
            }
        } message: {
            Text("iOS 不允许本 App 自动连接或检测奇安信 VPN。请先在奇安信 VPN 官方 App 中完成连接，再返回打开网站。")
        }
    }

    private func open(_ item: QuickLink) {
        guard !editing else { return }
        if item.requiresVpn {
            pendingVpnLink = item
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

private struct QuickLinkTile: View {
    let item: QuickLink
    let image: UIImage?
    let editing: Bool
    let onOpen: () -> Void
    let onDelete: () -> Void

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Button(action: onOpen) {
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
                                    .font(.system(size: 22, weight: .semibold))
                                    .foregroundStyle(AppTheme.accent)
                            }
                        }
                    }
                    .frame(width: 54, height: 54)
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                    Text(item.name)
                        .font(.caption)
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                        .multilineTextAlignment(.center)
                    if item.requiresVpn {
                        Text("VPN")
                            .font(.system(size: 8, weight: .semibold))
                            .foregroundStyle(AppTheme.gold)
                    }
                }
                .frame(maxWidth: .infinity)
                .aspectRatio(0.82, contentMode: .fit)
                .background(AppTheme.surface, in: RoundedRectangle(cornerRadius: 16))
                .overlay {
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(AppTheme.divider, lineWidth: 1)
                }
            }
            .buttonStyle(.plain)
            .disabled(editing)

            if editing {
                Button(action: onDelete) {
                    Image(systemName: "xmark")
                        .font(.system(size: 10, weight: .bold))
                        .foregroundStyle(AppTheme.danger)
                        .frame(width: 24, height: 24)
                        .background(.black.opacity(0.5), in: Circle())
                }
                .buttonStyle(.plain)
                .padding(5)
            }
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

private struct AddQuickLinkView: View {
    @Environment(\.dismiss) private var dismiss
    let onSave: (String, String, Bool, UIImage?) -> Void

    @State private var name = ""
    @State private var url = ""
    @State private var requiresVpn = false
    @State private var photoItem: PhotosPickerItem?
    @State private var image: UIImage?

    var body: some View {
        NavigationStack {
            Form {
                Section("网站") {
                    TextField("网站名称", text: $name)
                    TextField("https://example.com", text: $url)
                        .textInputAutocapitalization(.never)
                        .keyboardType(.URL)
                    Toggle("打开前连接 VPN", isOn: $requiresVpn)
                }

                Section("图标") {
                    HStack {
                        iconPreview
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label("选择图片", systemImage: "photo")
                        }
                    }
                    Text("未上传图片时显示网站名称第一个字。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }

                if requiresVpn {
                    Section {
                        Text("iOS 不允许 App 自动连接或检测 VPN。打开时会提示先手动连接奇安信 VPN。")
                            .font(.caption)
                            .foregroundStyle(AppTheme.gold)
                    }
                }
            }
            .navigationTitle("添加便捷入口")
            .navigationBarTitleDisplayMode(.inline)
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
                            image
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
                    if let data = try? await item.loadTransferable(type: Data.self),
                       let value = UIImage(data: data) {
                        image = value
                    }
                }
            }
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
