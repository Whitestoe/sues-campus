import SwiftUI

/// 设置/工具/账户/外观页共用的 inset grouped 列表组件。
/// 行内容使用主题语义色与 `AppTheme.surface` 行背景，兼容六套主题、深色与图片背景。

extension View {
    /// 统一列表行背景与分隔线着色，避免系统默认的白/灰行底色盖住主题调色板。
    func appListRow() -> some View {
        self
            .listRowBackground(AppTheme.surface)
            .listRowSeparatorTint(AppTheme.divider)
    }
}

struct SettingsSectionHeader: View {
    let title: String

    var body: some View {
        Text(title)
            .font(.app(13, weight: .semibold))
            .foregroundStyle(AppTheme.textSecondary)
            .textCase(nil)
            .fixedSize(horizontal: false, vertical: true)
    }
}

struct SettingsSectionFooter: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.app(12, style: .footnote))
            .foregroundStyle(AppTheme.textTertiary)
            .fixedSize(horizontal: false, vertical: true)
    }
}

/// 行首 SF Symbol 图标：统一尺寸的圆角主题色浅底，读屏跳过（标题已表达语义）。
struct SettingsIcon: View {
    let systemName: String
    var tint: Color = AppTheme.accent

    var body: some View {
        Image(systemName: systemName)
            .font(.system(size: 14, weight: .semibold))
            .foregroundStyle(tint)
            .frame(width: 28, height: 28)
            .background(
                tint.opacity(0.14),
                in: RoundedRectangle(cornerRadius: 7, style: .continuous)
            )
            .accessibilityHidden(true)
    }
}

/// 设置行标签：图标 + 标题 + 可选说明，供 Toggle 行与自定义行复用。
struct SettingsRowLabel: View {
    let title: String
    var subtitle: String? = nil
    var systemImage: String? = nil
    var iconTint: Color = AppTheme.accent

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            if let systemImage {
                SettingsIcon(systemName: systemImage, tint: iconTint)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.app(15, weight: .medium))
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 0)
        }
        .frame(minHeight: DesignTokens.Touch.minTarget)
        .padding(.vertical, 2)
    }
}

/// 可点击的设置行：图标 + 标题/说明 + 右侧当前值 + 箭头。
struct SettingsLinkRow: View {
    let title: String
    var subtitle: String? = nil
    let systemImage: String
    var value: String? = nil
    var iconTint: Color = AppTheme.accent
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                SettingsIcon(systemName: systemImage, tint: iconTint)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.app(15, weight: .medium))
                        .foregroundStyle(AppTheme.textPrimary)
                        .fixedSize(horizontal: false, vertical: true)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 8)
                if let value, !value.isEmpty {
                    Text(value)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                        .layoutPriority(1)
                }
                Image(systemName: "chevron.right")
                    .font(.app(12, weight: .semibold))
                    .foregroundStyle(AppTheme.textTertiary)
                    .accessibilityHidden(true)
            }
            .frame(minHeight: DesignTokens.Touch.minTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}

/// 只读说明行：图标 + 标题 + 可换行说明。
struct SettingsInfoRow: View {
    let title: String
    var subtitle: String? = nil
    var systemImage: String = "info.circle"
    var iconTint: Color = AppTheme.accent

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            SettingsIcon(systemName: systemImage, tint: iconTint)
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.app(15, weight: .medium))
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 0)
        }
        .frame(minHeight: DesignTokens.Touch.minTarget, alignment: .top)
        .padding(.vertical, 2)
        .accessibilityElement(children: .combine)
    }
}

/// 危险操作行：红色 destructive 按钮，独立 Section 使用。
struct SettingsDestructiveRow: View {
    let title: String
    var subtitle: String? = nil
    var systemImage: String = "trash"
    let action: () -> Void

    var body: some View {
        Button(role: .destructive, action: action) {
            HStack(spacing: 12) {
                SettingsIcon(systemName: systemImage, tint: AppTheme.danger)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.app(15, weight: .medium))
                        .foregroundStyle(AppTheme.danger)
                        .fixedSize(horizontal: false, vertical: true)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 0)
            }
            .frame(minHeight: DesignTokens.Touch.minTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
    }
}
