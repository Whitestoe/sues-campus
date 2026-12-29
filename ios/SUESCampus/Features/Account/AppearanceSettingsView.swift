import PhotosUI
import SwiftUI

/// 外观设置：inset grouped 分组列表 + 真实主题 9:16 迷你手机预览。
/// 主题、明暗模式、图片背景（大图预览 + 模糊滑杆）、组件透明度、重置各自成组；
/// 保留照片选取/裁剪/删除/恢复默认/错误处理与导入中的进度遮罩。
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

    private var activeMode: ThemeMode {
        appearance.settings.appearanceMode.themeMode(systemDark: colorScheme == .dark)
    }

    private var activeModeLabel: String {
        activeMode == .dark ? L10n.text("深色") : L10n.text("浅色")
    }

    var body: some View {
        NavigationStack {
            List {
                themeSection
                modeSection
                backgroundSection
                componentSection
                if !errorMessage.isEmpty {
                    Section {
                        Text(errorMessage)
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.danger)
                            .fixedSize(horizontal: false, vertical: true)
                            .appListRow()
                    }
                }
                resetSection
            }
            .listStyle(.insetGrouped)
            .appScreen(standalone: true)
            .navigationTitle("外观")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                        .disabled(importingImage)
                }
            }
            .overlay {
                if importingImage {
                    ProgressView("正在处理图片…")
                        .padding(18)
                        .background(
                            .ultraThinMaterial,
                            in: RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.lg)
                        )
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

    // MARK: - 主题

    @ViewBuilder
    private var themeSection: some View {
        let mode = activeMode
        Section {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(ThemePreset.allCases) { preset in
                        ThemePresetPreview(
                            preset: preset,
                            palette: AppPalette.resolve(
                                AppearanceSettings(themePreset: preset),
                                mode: mode
                            ),
                            modeLabel: activeModeLabel,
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
                .padding(.horizontal, 4)
                .padding(.vertical, 6)
            }
            .listRowInsets(EdgeInsets(top: 2, leading: 8, bottom: 2, trailing: 8))
            .appListRow()
        } header: {
            SettingsSectionHeader(title: L10n.text("主题"))
        } footer: {
            SettingsSectionFooter(text: L10n.text("首页、设置页和组件统一跟随主题。点击预览即可切换；预览下方标注当前明暗模式。"))
        }
    }

    private var modeSection: some View {
        Section {
            Picker("明暗模式", selection: appearance.binding(for: \.appearanceMode)) {
                ForEach(AppearanceMode.allCases) { mode in
                    Text(mode.label).tag(mode)
                }
            }
            .pickerStyle(.segmented)
            .tint(AppTheme.accent)
            .appListRow()
        } header: {
            SettingsSectionHeader(title: L10n.text("明暗模式"))
        } footer: {
            SettingsSectionFooter(text: L10n.text("跟随系统时，主题预览与标签会随系统深浅外观变化。"))
        }
    }

    // MARK: - 图片背景

    private var backgroundSection: some View {
        Section {
            BackgroundPreview(
                appearance: appearance,
                palette: appearance.palette(for: colorScheme),
                mode: activeMode
            )
            .listRowInsets(EdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 12))
            .appListRow()

            PhotosPicker(selection: $photoItem, matching: .images) {
                Label(
                    appearance.backgroundImage == nil ? L10n.text("选择图片") : L10n.text("更换图片"),
                    systemImage: "photo"
                )
                .font(.app(15, weight: .medium))
                .frame(maxWidth: .infinity, minHeight: DesignTokens.Touch.minTarget)
            }
            .buttonStyle(.borderedProminent)
            .tint(AppTheme.accent)
            .disabled(importingImage)
            .appListRow()

            if appearance.backgroundImage != nil {
                Button(role: .destructive) {
                    appearance.removeImage()
                    photoItem = nil
                } label: {
                    Label("删除图片", systemImage: "trash")
                        .font(.app(15, weight: .medium))
                        .frame(maxWidth: .infinity, minHeight: DesignTokens.Touch.minTarget)
                }
                .buttonStyle(.bordered)
                .tint(AppTheme.danger)
                .disabled(importingImage)
                .appListRow()
            }

            labeledSlider(
                L10n.text("背景模糊"),
                value: appearance.binding(for: \.blurRadius),
                range: 0...24,
                format: "%.0f",
                suffix: "dp"
            )
            .appListRow()
        } header: {
            SettingsSectionHeader(title: L10n.text("图片背景"))
        } footer: {
            SettingsSectionFooter(
                text: L10n.format(
                    "选择照片后可自由调整裁切范围；图片只保存在本机。当前%@。",
                    appearance.settings.backgroundMode == .IMAGE ? L10n.text("使用自定义图片") : L10n.text("使用主题背景")
                )
            )
        }
    }

    // MARK: - 组件玻璃

    private var componentSection: some View {
        let usesImageBackground = appearance.settings.backgroundMode == .IMAGE
        return Section {
            labeledSlider(
                L10n.text("组件透明度"),
                value: appearance.binding(for: \.widgetOpacity),
                range: Double(DesignTokens.Opacity.widgetMin)...1,
                format: "%.0f",
                multiplier: 100,
                suffix: "%"
            )
            .disabled(usesImageBackground)
            .opacity(usesImageBackground ? DesignTokens.Opacity.stateDisabled : 1)
            .appListRow()
        } header: {
            SettingsSectionHeader(title: L10n.text("组件玻璃"))
        } footer: {
            SettingsSectionFooter(
                text: usesImageBackground
                    ? L10n.text("自定义图片模式下组件保持不透明，以确保任意照片上的文字可读；切回主题背景后可继续调节。")
                    : L10n.text("数值越低组件越通透，最低可设置为 50%。")
            )
        }
    }

    // MARK: - 重置

    private var resetSection: some View {
        Section {
            SettingsDestructiveRow(
                title: L10n.text("恢复默认外观"),
                subtitle: L10n.text("主题、模糊度和组件透明度恢复默认；自定义图片背景会保留。"),
                systemImage: "arrow.counterclockwise"
            ) {
                confirmingReset = true
            }
            .disabled(importingImage)
            .appListRow()
        } header: {
            SettingsSectionHeader(title: L10n.text("重置"))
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
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline) {
                Text(title)
                    .font(.app(15, weight: .medium))
                    .foregroundStyle(AppTheme.textPrimary)
                Spacer(minLength: 8)
                Text(String(format: format, value.wrappedValue * multiplier) + suffix)
                    .font(.app(13, style: .footnote, weight: .medium))
                    .foregroundStyle(AppTheme.textSecondary)
                    .monospacedDigit()
            }
            Slider(value: value, in: range)
                .tint(AppTheme.accent)
        }
        .padding(.vertical, 4)
        .frame(minHeight: DesignTokens.Touch.minTarget)
    }

    // MARK: - 图片导入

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

// MARK: - 背景大图预览

private struct BackgroundPreview: View {
    let appearance: AppearanceStore
    let palette: AppPalette
    let mode: ThemeMode

    private var usesImage: Bool {
        appearance.settings.backgroundMode == .IMAGE && appearance.backgroundImage != nil
    }

    var body: some View {
        ZStack {
            palette.backgroundGradient
            if appearance.settings.backgroundMode == .IMAGE,
               let image = appearance.backgroundImage {
                GeometryReader { proxy in
                    ZStack {
                        Image(uiImage: image)
                            .resizable()
                            .scaledToFill()
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .blur(radius: CGFloat(appearance.settings.blurRadius))
                            .frame(width: proxy.size.width, height: proxy.size.height)
                            .clipped()
                        mode == .light
                            ? Color.white.opacity(DesignTokens.Opacity.scrimImageLight)
                            : Color.black.opacity(DesignTokens.Opacity.scrimImage)
                    }
                }
            }
            VStack(alignment: .leading, spacing: 4) {
                Text("当前外观预览")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(palette.textPrimary.color)
                Text(usesImage ? L10n.text("自定义图片背景") : L10n.text("主题背景"))
                    .font(.system(size: 11))
                    .foregroundStyle(palette.textSecondary.color)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            .padding(12)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 188)
        .clipShape(RoundedRectangle(cornerRadius: DesignTokens.Radius.lg, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: DesignTokens.Radius.lg, style: .continuous)
                .stroke(
                    palette.outline.color.opacity(mode == .light ? 0.9 : 0.5),
                    lineWidth: 1
                )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            Text(L10n.format("背景预览，%@", usesImage ? L10n.text("自定义图片背景") : L10n.text("主题背景")))
        )
    }
}

// MARK: - 主题迷你手机预览

private struct ThemePresetPreview: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .footnote) private var scaledPreviewWidth: CGFloat = 112

    let preset: ThemePreset
    let palette: AppPalette
    let modeLabel: String
    let selected: Bool
    let action: () -> Void

    /// 预览宽度随 Dynamic Type 温和放大并封顶，避免辅助功能字号下 9:16 预览把整行撑得不可用。
    private var previewWidth: CGFloat {
        min(scaledPreviewWidth, dynamicTypeSize.isAccessibilitySize ? 150 : 132)
    }

    private var previewHeight: CGFloat {
        previewWidth * 16 / 9
    }

    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                ThemePhonePreview(palette: palette)
                    .frame(width: previewWidth, height: previewHeight)
                    .clipShape(
                        RoundedRectangle(
                            cornerRadius: previewWidth * 0.14,
                            style: .continuous
                        )
                    )
                    .overlay {
                        RoundedRectangle(
                            cornerRadius: previewWidth * 0.14,
                            style: .continuous
                        )
                        .stroke(
                            selected ? AppTheme.accent : AppTheme.divider,
                            lineWidth: selected ? 2.5 : 1
                        )
                    }
                    .overlay(alignment: .topTrailing) {
                        if selected {
                            Image(systemName: "checkmark")
                                .font(.system(size: 10, weight: .bold))
                                .foregroundStyle(AppTheme.onAccent)
                                .frame(width: 22, height: 22)
                                .background(AppTheme.accent, in: Circle())
                                .overlay {
                                    Circle().stroke(AppTheme.surface, lineWidth: 2)
                                }
                                .offset(x: 6, y: -6)
                                .accessibilityHidden(true)
                        }
                    }
                    .padding(.top, 4)
                    .accessibilityHidden(true)

                VStack(spacing: 2) {
                    Text(preset.label)
                        .font(.app(14, style: .body, weight: .semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(modeLabel)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(AppTheme.textSecondary)
                }
                .multilineTextAlignment(.center)
                .frame(width: previewWidth + 8)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(L10n.format("%@，%@", preset.label, modeLabel)))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// 9:16 迷你手机：真实主题调色板的背景渐变、主卡（校园卡）、次卡（学习通）与底部导航条。
/// 内部为纯装饰性缩略图，使用固定小字号避免 Dynamic Type 撑破 9:16 比例；语义由外层预览按钮承担。
private struct ThemePhonePreview: View {
    let palette: AppPalette

    var body: some View {
        ZStack(alignment: .topLeading) {
            palette.backgroundGradient
            VStack(alignment: .leading, spacing: 7) {
                HStack(alignment: .firstTextBaseline) {
                    Text("SUES")
                        .font(.system(size: 9, weight: .bold))
                        .foregroundStyle(palette.textPrimary.color)
                    Spacer(minLength: 0)
                    Capsule()
                        .fill(palette.accent.color.opacity(0.85))
                        .frame(width: 18, height: 4)
                }
                Text("校园速查")
                    .font(.system(size: 6.5, weight: .medium))
                    .foregroundStyle(palette.textTertiary.color)

                // 主卡：校园卡（强调容器）
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 3) {
                        RoundedRectangle(cornerRadius: 1.5)
                            .fill(palette.accent.color)
                            .frame(width: 3, height: 8)
                        Text("校园卡")
                            .font(.system(size: 7, weight: .semibold))
                            .foregroundStyle(palette.textSecondary.color)
                        Spacer(minLength: 0)
                        Text("本月")
                            .font(.system(size: 6))
                            .foregroundStyle(palette.accent.color)
                    }
                    Text("¥128.50")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(palette.textPrimary.color)
                        .minimumScaleFactor(0.7)
                        .lineLimit(1)
                    Text("余额 · 本月 2 笔交易")
                        .font(.system(size: 6))
                        .foregroundStyle(palette.textTertiary.color)
                        .lineLimit(1)
                }
                .padding(6)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background {
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(
                            LinearGradient(
                                colors: [
                                    palette.surfaceRaised.color,
                                    palette.surface.color
                                ],
                                startPoint: .top,
                                endPoint: .bottom
                            )
                        )
                }
                .overlay {
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .stroke(palette.accent.color.opacity(0.6), lineWidth: 1)
                }

                // 次卡：学习通（普通低权重容器）
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text("学习通")
                            .font(.system(size: 7, weight: .semibold))
                            .foregroundStyle(palette.textSecondary.color)
                        Spacer(minLength: 0)
                        Text("待交作业")
                            .font(.system(size: 6))
                            .foregroundStyle(palette.accent.color)
                    }
                    Text("1 项")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(palette.textPrimary.color)
                }
                .padding(6)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(
                    palette.surfaceContainerLow.color,
                    in: RoundedRectangle(cornerRadius: 8, style: .continuous)
                )
                .overlay {
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .stroke(palette.outline.color.opacity(0.5), lineWidth: 0.8)
                }

                Spacer(minLength: 0)

                // 底部导航条
                HStack(spacing: 4) {
                    ForEach(0..<4, id: \.self) { index in
                        Capsule()
                            .fill(
                                index == 0
                                    ? palette.accent.color
                                    : palette.textTertiary.color.opacity(0.45)
                            )
                            .frame(height: 4)
                            .frame(maxWidth: .infinity)
                    }
                }
                .padding(.horizontal, 4)
                .padding(.vertical, 4)
                .background(
                    palette.surface.color.opacity(0.92),
                    in: Capsule()
                )
            }
            .padding(8)
        }
    }
}
