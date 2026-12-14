import PhotosUI
import SwiftUI

struct AppearanceSettingsView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme

    @State private var photoItem: PhotosPickerItem?
    @State private var cropRequest: ImageCropRequest?
    @State private var importingImage = false
    @State private var confirmingReset = false
    @State private var errorMessage = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 10) {
                    previewCard
                    themeCard
                    backgroundCard
                    glassCard
                    if !errorMessage.isEmpty {
                        Text(errorMessage)
                            .font(.caption)
                            .foregroundStyle(AppTheme.danger)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 4)
                    }
                }
                .padding(14)
                .padding(.top, 12)
                .padding(.bottom, 24)
            }
            .appScreen(standalone: true)
            .navigationTitle("外观")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    // 与 Android 外观页头部一致：左侧「重置」。
                    Button("重置") { confirmingReset = true }
                        .disabled(importingImage)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                        .disabled(importingImage)
                }
            }
            .overlay {
                if importingImage {
                    ProgressView("正在处理图片…")
                        .padding(18)
                        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.lg))
                }
            }
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task { await preparePhoto(item) }
            }
        }
        .tint(AppTheme.accent)
        .fullScreenCover(item: $cropRequest) { request in
            ImageCropView(request: request) { cropped in
                saveBackground(cropped)
            }
            .environmentObject(appearance)
        }
        .confirmationDialog("恢复默认外观？", isPresented: $confirmingReset) {
            Button("恢复默认", role: .destructive) {
                appearance.resetToDefaults()
                photoItem = nil
                cropRequest = nil
                errorMessage = ""
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("主题、模糊度和组件透明度会恢复默认；自定义图片背景会保留。")
        }
    }

    private var previewCard: some View {
        let palette = appearance.palette(for: colorScheme)
        let mode = appearance.settings.appearanceMode.themeMode(
            systemDark: colorScheme == .dark
        )
        return ZStack {
            palette.backgroundGradient
            if appearance.settings.backgroundMode == .IMAGE,
               let image = appearance.backgroundImage {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .blur(radius: CGFloat(appearance.settings.blurRadius))
                    .overlay {
                        mode == .light
                            ? Color.white.opacity(DesignTokens.Opacity.scrimImageLight)
                            : Color.black.opacity(DesignTokens.Opacity.scrimImage)
                    }
            }
            VStack(alignment: .leading, spacing: 8) {
                Text("预览")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(palette.textPrimary.color)
                HStack(spacing: 10) {
                    WidgetContentView(widget: .nextClassCompact, now: Date())
                        .homeWidgetCategory(.STUDY)
                    WidgetContentView(widget: .campusCardCompact, now: Date())
                        .homeWidgetCategory(.CAMPUS)
                }
                .frame(height: 150)
            }
            .padding(GeneratedDesignTokens.Space.sm)
        }
        .frame(height: 200)
        .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.card))
        .overlay {
            RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                .stroke(palette.outline.color, lineWidth: 1)
        }
    }

    private var themeCard: some View {
        let mode = appearance.settings.appearanceMode.themeMode(
            systemDark: colorScheme == .dark
        )
        return AppearanceCard(title: "主题") {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ThemePreset.allCases) { preset in
                        ThemePresetCard(
                            preset: preset,
                            palette: AppPalette.resolve(
                                AppearanceSettings(themePreset: preset),
                                mode: mode
                            ),
                            selected: appearance.settings.themePreset == preset
                        ) {
                            withAnimation(.easeInOut(duration: DesignTokens.Motion.theme)) {
                                appearance.update {
                                    $0.themePreset = preset
                                }
                            }
                        }
                    }
                }
            }
            Text("首页、设置页和组件统一跟随主题。")
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)
            Text("明暗模式")
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
            Picker(
                "明暗模式",
                selection: appearance.binding(for: \.appearanceMode)
            ) {
                ForEach(AppearanceMode.allCases) { mode in
                    Text(mode.label).tag(mode)
                }
            }
            .pickerStyle(.segmented)
            .tint(AppTheme.accent)
        }
    }

    private var backgroundCard: some View {
        AppearanceCard(title: "图片背景") {
            Text("选择照片后可自由调整裁切范围；图片只保存在本机。")
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)

            if let image = appearance.backgroundImage {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(maxWidth: .infinity)
                    .frame(height: 150)
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.control))
                    .overlay {
                        RoundedRectangle(cornerRadius: DesignTokens.Radius.control)
                            .stroke(AppTheme.divider, lineWidth: 1)
                    }
            }

            HStack(spacing: 8) {
                PhotosPicker(selection: $photoItem, matching: .images) {
                    Label(
                        appearance.backgroundImage == nil ? "选择图片" : "更换图片",
                        systemImage: "photo"
                    )
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .tint(AppTheme.accent)
                .disabled(importingImage)

                if appearance.backgroundImage != nil {
                    Button("删除图片", role: .destructive) {
                        appearance.removeImage()
                        photoItem = nil
                    }
                    .buttonStyle(.bordered)
                    .tint(AppTheme.danger)
                    .disabled(importingImage)
                }
            }

            Text(
                appearance.settings.backgroundMode == .IMAGE
                    ? "当前使用自定义图片"
                    : "当前使用主题背景"
            )
            .font(.caption2)
            .foregroundStyle(AppTheme.textTertiary)

            labeledSlider(
                "背景模糊",
                value: appearance.binding(for: \.blurRadius),
                range: 0...24,
                format: "%.0f",
                suffix: "dp"
            )
        }
    }

    private var glassCard: some View {
        let usesImageBackground = appearance.settings.backgroundMode == .IMAGE
        return AppearanceCard(title: "组件玻璃") {
            labeledSlider(
                "透明度",
                value: appearance.binding(for: \.widgetOpacity),
                range: Double(DesignTokens.Opacity.widgetMin)...1,
                format: "%.0f",
                multiplier: 100,
                suffix: "%"
            )
            .disabled(usesImageBackground)
            .opacity(usesImageBackground ? DesignTokens.Opacity.stateDisabled : 1)
            Text(
                usesImageBackground
                    ? "自定义图片模式下组件保持不透明，以确保任意照片上的文字可读；切回主题背景后可继续调节。"
                    : "数值越低组件越通透，最低可设置为 50%。"
            )
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)

        }
    }

    private func labeledSlider(
        _ title: String,
        value: Binding<Double>,
        range: ClosedRange<Double>,
        format: String,
        multiplier: Double = 1,
        suffix: String
    ) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(title)
                    .foregroundStyle(AppTheme.textSecondary)
                Spacer()
                Text(String(format: format, value.wrappedValue * multiplier) + suffix)
                    .foregroundStyle(AppTheme.textPrimary)
            }
            .font(.caption)
            Slider(value: value, in: range)
                .tint(AppTheme.accent)
        }
    }

    @MainActor
    private func preparePhoto(_ item: PhotosPickerItem) async {
        importingImage = true
        errorMessage = ""
        defer { importingImage = false }
        do {
            guard let data = try await item.loadTransferable(type: Data.self) else {
                throw ImageProcessingError.invalidImage
            }
            let image = try await Task.detached(priority: .userInitiated) {
                try ImageProcessing.prepare(data: data)
            }.value
            let screenSize = UIScreen.main.bounds.size
            let displayAspectRatio = screenSize.width / max(screenSize.height, 1)
            cropRequest = .background(
                image,
                aspectRatio: min(max(displayAspectRatio, 0.42), 1.5)
            )
            photoItem = nil
        } catch {
            photoItem = nil
            errorMessage = error.localizedDescription
        }
    }

    private func saveBackground(_ image: UIImage) {
        importingImage = true
        errorMessage = ""
        Task {
            defer { importingImage = false }
            do {
                try await appearance.importImage(image)
            } catch {
                errorMessage = error.localizedDescription
            }
        }
    }
}

private struct AppearanceCard<Content: View>: View {
    let title: String
    let content: Content

    init(title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        SectionCard(title: title) {
            content
        }
    }
}

private struct ThemePresetCard: View {
    let preset: ThemePreset
    let palette: AppPalette
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                ZStack(alignment: .bottom) {
                    palette.backgroundGradient
                    HStack(spacing: 4) {
                        RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.xs)
                            .fill(palette.accent.color)
                            .frame(height: 12)
                        RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.xs)
                            .fill(palette.surfaceRaised.color)
                            .frame(height: 12)
                    }
                    .padding(7)
                }
                .frame(width: 82, height: 42)
                .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.sm))

                HStack(spacing: 4) {
                    Text(preset.label)
                        .font(.caption)
                        .foregroundStyle(palette.textPrimary.color)
                    if selected {
                        Circle()
                            .fill(palette.accent.color)
                            .frame(width: 5, height: 5)
                    }
                }
            }
            .padding(6)
            .frame(width: 94)
            .background(
                palette.surfaceRaised.color,
                in: RoundedRectangle(cornerRadius: DesignTokens.Radius.control)
            )
            .overlay {
                RoundedRectangle(cornerRadius: DesignTokens.Radius.control)
                    .stroke(
                        selected ? palette.accent.color : palette.outline.color,
                        lineWidth: selected ? 2 : 1
                    )
            }
        }
        .buttonStyle(.plain)
    }
}
