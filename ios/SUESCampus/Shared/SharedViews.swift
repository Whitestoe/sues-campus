import SwiftUI

struct SectionCard<Content: View>: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.homeWidgetCategory) private var category
    @Environment(\.colorScheme) private var colorScheme
    let title: String?
    let badge: String?
    let badgeColor: Color?
    let usesWidgetSurface: Bool
    let content: Content

    init(
        title: String? = nil,
        badge: String? = nil,
        badgeColor: Color? = nil,
        usesWidgetSurface: Bool = false,
        @ViewBuilder content: () -> Content
    ) {
        self.title = title
        self.badge = badge
        self.badgeColor = badgeColor
        self.usesWidgetSurface = usesWidgetSurface
        self.content = content()
    }

    var body: some View {
        let usesWidgetStyle = category != nil || usesWidgetSurface
        let mode = appearance.settings.appearanceMode.themeMode(
            systemDark: colorScheme == .dark
        )
        let palette = AppPalette.resolve(appearance.settings, mode: mode)
        let spec = surfaceSpec(
            usesWidgetStyle ? .widget : .sectionCard,
            appearance: appearance,
            palette: palette,
            mode: mode
        )
        VStack(
            alignment: .leading,
            spacing: usesWidgetStyle ? DesignTokens.Typography.innerGapNormal : 12
        ) {
            if title != nil || badge != nil {
                HStack {
                    if let title {
                        HStack(spacing: 6) {
                            RoundedRectangle(cornerRadius: DesignTokens.Radius.accentBar)
                                .fill(AppTheme.accent(for: category))
                                .frame(width: 3, height: 12)
                            Text(title)
                                .font(.system(
                                    size: DesignTokens.Typography.widgetTitle,
                                    weight: .semibold
                                ))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                    }
                    Spacer()
                    if let badge {
                        Text(badge)
                            .font(.system(
                                size: DesignTokens.Typography.widgetBadge,
                                weight: .semibold
                            ))
                            .foregroundStyle(badgeColor ?? AppTheme.accent(for: category))
                    }
                }
            }
            content
        }
        .padding(
            usesWidgetStyle
                ? DesignTokens.Typography.widgetPadding
                : DesignTokens.Space.md
        )
        .background {
            RoundedRectangle(cornerRadius: spec.cornerRadius)
                .fill(
                    LinearGradient(
                        colors: spec.colors,
                        startPoint: .top,
                        endPoint: .bottom
                    )
                )
                .opacity(spec.surfaceOpacity)
        }
        .overlay {
            RoundedRectangle(cornerRadius: spec.cornerRadius)
                .stroke(spec.strokeColor.opacity(spec.strokeAlpha), lineWidth: 1)
        }
        .overlay(alignment: .top) {
            Rectangle()
                .fill(
                    mode == .light
                        ? Color.white.opacity(DesignTokens.Opacity.topHighlightLight)
                        : Color.white.opacity(DesignTokens.Opacity.topHighlight)
                )
                .frame(height: 1)
                .clipShape(RoundedRectangle(cornerRadius: spec.cornerRadius))
        }
        .shadow(
            color: spec.shadowColor.opacity(spec.shadowAlpha),
            radius: spec.shadowRadius,
            y: spec.shadowY
        )
    }
}

struct MetricText: View {
    @ScaledMetric(relativeTo: .title) private var compactSize =
        DesignTokens.Typography.widgetPrimaryCompact
    @ScaledMetric(relativeTo: .largeTitle) private var wideSize =
        DesignTokens.Typography.widgetPrimaryWide
    let value: String
    let caption: String
    var color: Color? = nil
    var wide = false

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                // Android 主数值未设置 fontFamily，两端统一使用系统字体
                .font(.system(size: wide ? wideSize : compactSize, weight: .semibold))
                .monospacedDigit()
                .foregroundStyle(color ?? AppTheme.textPrimary)
                .lineLimit(DesignTokens.Typography.maxLinesPrimaryValue)
                .minimumScaleFactor(0.7)
            Text(caption)
                .font(.system(size: DesignTokens.Typography.widgetUnit))
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(2)
        }
    }
}

struct EmptyHint: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.callout)
            .foregroundStyle(AppTheme.textTertiary)
            .frame(maxWidth: .infinity, minHeight: 70, alignment: .center)
    }
}

struct PageHeader: View {
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.title2.weight(.bold))
            Text(subtitle)
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

enum Formatters {
    static let time: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "HH:mm"
        return formatter
    }()

    static let dateTime: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "MM-dd HH:mm"
        return formatter
    }()

    static func relative(_ date: Date?, pastLabel: String = "已结束") -> String {
        guard let date else { return "时间待确认" }
        let seconds = Int(date.timeIntervalSinceNow)
        if seconds <= 0 { return pastLabel }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return "\(days)天\(hours)小时后" }
        if hours > 0 { return "\(hours)小时\(minutes)分钟后" }
        return "\(minutes)分钟后"
    }

    static func countdownParts(
        _ date: Date?,
        now: Date,
        pastLabel: String
    ) -> (value: String, unit: String) {
        guard let date else { return ("—", "时间待确认") }
        let seconds = Int(date.timeIntervalSince(now))
        if seconds <= 0 { return (pastLabel, "") }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return ("\(days)", "天\(hours)小时") }
        if hours > 0 { return ("\(hours)", "小时\(minutes)分") }
        return ("\(minutes)", "分钟")
    }
}
