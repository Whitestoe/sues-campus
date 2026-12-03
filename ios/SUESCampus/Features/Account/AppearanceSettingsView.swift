import PhotosUI
import SwiftUI

struct AppearanceSettingsView: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss
    @State private var photoItem: PhotosPickerItem?
    @State private var importingImage = false
    @State private var confirmingReset = false
    @State private var errorMessage = ""

    var body: some View {
        NavigationStack {
            Form {
                previewSection
                themeSection
                backgroundSection
                widgetSection
                Section {
                    Button("恢复默认外观", role: .destructive) {
                        confirmingReset = true
                    }
                }
                if !errorMessage.isEmpty {
                    Section {
                        Text(errorMessage)
                            .font(.caption)
                            .foregroundStyle(AppTheme.danger)
                    }
                }
            }
            .appScreen(standalone: true)
            .navigationTitle("外观设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task { await importPhoto(item) }
            }
        }
        .tint(AppTheme.accent)
        .confirmationDialog("恢复默认外观？", isPresented: $confirmingReset) {
            Button("恢复默认", role: .destructive) {
                appearance.resetToDefaults()
                photoItem = nil
                errorMessage = ""
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("主题、背景图片、组件透明度和分类覆盖都会恢复默认。")
        }
    }

    @ViewBuilder
    private var previewSection: some View {
        Section("实时预览 · 首页组件") {
            HStack(spacing: 10) {
                WidgetContentView(widget: .nextClassCompact, now: Date())
                    .homeWidgetCategory(.STUDY)
                    .frame(maxWidth: .infinity)
                WidgetContentView(widget: .campusCardCompact, now: Date())
                    .homeWidgetCategory(.CAMPUS)
                    .frame(maxWidth: .infinity)
            }
            .frame(height: 188)
            .listRowInsets(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 8))
            .listRowBackground(Color.clear)
        }
    }

    @ViewBuilder
    private var themeSection: some View {
        Section("主题") {
            Picker("配色预设", selection: presetBinding) {
                ForEach(ThemePreset.allCases) { preset in
                    Text(preset.label).tag(preset)
                }
            }
            Toggle("自定义强调色", isOn: customAccentEnabled)
            if appearance.settings.customAccent != nil {
                ColorPicker("强调色", selection: customAccentColor, supportsOpacity: false)
                HStack(spacing: 8) {
                    Circle().fill(AppTheme.accent).frame(width: 18, height: 18)
                    Text("实际显示会自动保证对比度")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }
            }
        }
    }

    @ViewBuilder
    private var backgroundSection: some View {
        Section("背景") {
            Picker("背景模式", selection: backgroundModeBinding) {
                Text("主题渐变").tag(BackgroundMode.THEME)
                Text("纯色").tag(BackgroundMode.SOLID)
                Text("本地图片").tag(BackgroundMode.IMAGE)
            }
            if appearance.settings.backgroundMode == .SOLID {
                ColorPicker("背景颜色", selection: solidColorBinding, supportsOpacity: false)
            }

            if appearance.backgroundImage != nil {
                AppearanceBackgroundView()
                    .frame(maxWidth: .infinity)
                    .frame(height: 160)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                    .overlay {
                        RoundedRectangle(cornerRadius: 14)
                            .stroke(AppTheme.divider, lineWidth: 1)
                    }
            }

            PhotosPicker(selection: $photoItem, matching: .images) {
                if importingImage {
                    HStack {
                        ProgressView()
                        Text("正在处理图片")
                    }
                } else {
                    Label("选择本地图片", systemImage: "photo")
                }
            }
            .disabled(importingImage)

            if appearance.backgroundImage != nil {
                Button("删除背景图片", role: .destructive) {
                    appearance.removeImage()
                    photoItem = nil
                }
            }

            if appearance.settings.backgroundMode == .IMAGE,
               appearance.backgroundImage != nil {
                labeledSlider(
                    "缩放",
                    value: appearance.binding(for: \.imageScale),
                    range: 1...3,
                    format: "%.2f×"
                )
                labeledSlider(
                    "水平偏移",
                    value: appearance.binding(for: \.imageOffsetX),
                    range: -1...1,
                    format: "%.2f"
                )
                labeledSlider(
                    "垂直偏移",
                    value: appearance.binding(for: \.imageOffsetY),
                    range: -1...1,
                    format: "%.2f"
                )
                labeledSlider(
                    "黑色遮罩",
                    value: appearance.binding(for: \.dimAmount),
                    range: 0.20...0.75,
                    format: "%.0f%%",
                    multiplier: 100
                )
                VStack(alignment: .leading) {
                    Text("轻量模糊 \(Int(appearance.settings.blurRadius))")
                    Slider(value: appearance.binding(for: \.blurRadius), in: 0...25)
                }
            }
        } footer: {
            Text("图片仅保存降采样后的副本；不会保存相册原始链接。")
        }
    }

    @ViewBuilder
    private var widgetSection: some View {
        Section("首页组件") {
            labeledSlider(
                "卡片背景不透明度",
                value: appearance.binding(for: \.widgetOpacity),
                range: 0.55...1,
                format: "%.0f%%",
                multiplier: 100
            )
            ForEach(HomeWidgetCategory.allCases) { category in
                Picker(category.title, selection: categoryBinding(category)) {
                    ForEach(WidgetAccent.allCases) { accent in
                        Text(accent.label).tag(accent.rawValue)
                    }
                }
            }
        } footer: {
            Text("分类覆盖只改变对应首页组件的强调色。图片背景较亮时会自动提高卡片不透明度，保证可读性。")
        }
    }

    private var presetBinding: Binding<ThemePreset> {
        Binding(
            get: { appearance.settings.themePreset },
            set: { preset in
                appearance.update {
                    $0.themePreset = preset
                    $0.customAccent = nil
                }
            }
        )
    }

    private var customAccentEnabled: Binding<Bool> {
        Binding(
            get: { appearance.settings.customAccent != nil },
            set: { enabled in
                appearance.update {
                    $0.customAccent = enabled
                        ? ($0.customAccent ?? AppTheme.accent.appearanceHex ?? "#5CB8FF")
                        : nil
                }
            }
        )
    }

    private var customAccentColor: Binding<Color> {
        Binding(
            get: {
                Color(appearanceHex: appearance.settings.customAccent ?? "") ?? AppTheme.accent
            },
            set: { color in
                guard let hex = color.appearanceHex else { return }
                appearance.update { $0.customAccent = hex }
            }
        )
    }

    private var solidColorBinding: Binding<Color> {
        Binding(
            get: {
                Color(appearanceHex: appearance.settings.solidColor ?? "") ?? AppTheme.background
            },
            set: { color in
                guard let hex = color.appearanceHex else { return }
                appearance.update { $0.solidColor = hex }
            }
        )
    }

    private var backgroundModeBinding: Binding<BackgroundMode> {
        Binding(
            get: { appearance.settings.backgroundMode },
            set: { mode in
                if mode == .IMAGE && appearance.backgroundImage == nil {
                    errorMessage = "请先选择一张本地图片"
                    return
                }
                if mode == .SOLID && appearance.settings.solidColor == nil {
                    appearance.update {
                        $0.solidColor = AppTheme.background.appearanceHex ?? "#050B13"
                        $0.backgroundMode = mode
                    }
                } else {
                    appearance.update { $0.backgroundMode = mode }
                }
                errorMessage = ""
            }
        )
    }

    private func categoryBinding(_ category: HomeWidgetCategory) -> Binding<String> {
        Binding(
            get: {
                appearance.settings.widgetCategoryThemes[category.rawValue]
                    ?? WidgetAccent.theme.rawValue
            },
            set: { value in
                appearance.update {
                    $0.widgetCategoryThemes[category.rawValue] =
                        value == WidgetAccent.theme.rawValue ? nil : value
                }
            }
        )
    }

    private func labeledSlider(
        _ title: String,
        value: Binding<Double>,
        range: ClosedRange<Double>,
        format: String,
        multiplier: Double = 1
    ) -> some View {
        VStack(alignment: .leading) {
            Text("\(title) \(String(format: format, value.wrappedValue * multiplier))")
            Slider(value: value, in: range)
        }
    }

    @MainActor
    private func importPhoto(_ item: PhotosPickerItem) async {
        importingImage = true
        errorMessage = ""
        defer { importingImage = false }
        do {
            guard let data = try await item.loadTransferable(type: Data.self) else {
                throw AppearanceStoreError.invalidImage
            }
            try await appearance.importImage(data: data)
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
