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
            // Android AtomicWidgetSurface：标题行与内容之间为 GridGap/3 = 4
            spacing: usesWidgetStyle ? GeneratedDesignTokens.Space.xxs : 12
        ) {
            if title != nil || badge != nil {
                HStack(spacing: 6) {
                    if let title {
                        HStack(spacing: 6) {
                            RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.accentBar)
                                .fill(AppTheme.accent(for: category))
                                .frame(
                                    width: GeneratedDesignTokens.Widget.accentBarWidth,
                                    height: GeneratedDesignTokens.Widget.accentBarHeight
                                )
                            Text(title)
                                .font(.system(
                                    size: usesWidgetStyle
                                        ? GeneratedDesignTokens.Typography.widgetTitle
                                        : 18,
                                    weight: usesWidgetStyle ? .medium : .semibold
                                ))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                    }
                    Spacer()
                    if let badge {
                        Text(badge)
                            .font(.system(
                                size: usesWidgetStyle
                                    ? GeneratedDesignTokens.Typography.widgetBadge
                                    : 12
                            ))
                            .foregroundStyle(badgeColor ?? AppTheme.accent(for: category))
                    }
                }
                .frame(minHeight: GeneratedDesignTokens.Widget.titleRowHeight)
            }
            content
                // Android 内容区顶部额外 4pt
                .padding(.top, usesWidgetStyle ? GeneratedDesignTokens.Space.xxs : 0)
        }
        .padding(
            usesWidgetStyle
                ? DesignTokens.Typography.widgetPadding
                : DesignTokens.Space.md
        )
        // Android AtomicWidgetSurface：Box(fillMaxSize) + Column(fillMaxSize)，
        // 卡片背景必须铺满整格；否则固定 224/212pt 的格子只画出内容高度，
        // 剩余高度会变成行与行之间的大片空白。
        .frame(
            maxWidth: .infinity,
            maxHeight: usesWidgetStyle ? .infinity : nil,
            alignment: .topLeading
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
            // Android AtomicWidgetSurface：顶部 1pt 高光为「透明→白→透明」水平渐变
            Rectangle()
                .fill(
                    LinearGradient(
                        colors: [
                            .clear,
                            mode == .light
                                ? Color.white.opacity(DesignTokens.Opacity.topHighlightLight)
                                : Color.white.opacity(DesignTokens.Opacity.topHighlight),
                            .clear
                        ],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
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

/// 宽版统一布局，对齐 Android `WidgetParts.WidgetWideLayout`：
/// 左侧主指标 60%，右侧第二层信息 40%，两列都从顶部起排。
struct WidgetWideLayout<Primary: View, Secondary: View>: View {
    let primary: Primary
    let secondary: Secondary

    init(
        @ViewBuilder primary: () -> Primary,
        @ViewBuilder secondary: () -> Secondary
    ) {
        self.primary = primary()
        self.secondary = secondary()
    }

    var body: some View {
        GeometryReader { proxy in
            HStack(alignment: .top, spacing: 0) {
                VStack(alignment: .leading, spacing: GeneratedDesignTokens.Space.xxs) {
                    primary
                }
                .frame(
                    width: max(0, proxy.size.width * GeneratedDesignTokens.Widget.widePrimaryFraction),
                    alignment: .leading
                )

                // Android：右列 40%，列间距 GridGap / 2 = 6，不加额外左内边距，
                // 两列共享 60/40 分界；这里补 padding 会把右列整体挤窄。
                VStack(alignment: .leading, spacing: GeneratedDesignTokens.Space.gridGap / 2) {
                    secondary
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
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

/// 对齐 Android `WidgetParts.TimeAnchorChip`：时间锚点用小 chip 承载，
/// 与正文拉开层级；Android 是 11/12sp 文本 + chip 圆角 + PlaceholderIdleFill 底色。
struct WidgetChip: View {
    let text: String
    var color: Color = AppTheme.accent

    var body: some View {
        // 与 Android `AtomicWidgetSurface.kt:114-119` 一致：徽标是纯文字，不加胶囊底色。
        Text(text)
            .font(.system(size: GeneratedDesignTokens.Typography.widgetTertiary))
            .foregroundStyle(color)
            .lineLimit(2)
    }
}

/// 学期 chips：与 Android `AcademicPages.kt:949-989` 的 `TermSelector` 同构。
struct TermChipRow: View {
    struct Term: Identifiable {
        let id: String
        let name: String
        var isCurrent = false
        var label: String { isCurrent ? "\(name) · 当前" : name }
    }

    let terms: [Term]
    let activeId: String
    let onSelect: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("选择学期")
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textSecondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(terms) { term in
                        let active = term.id == activeId
                        Button {
                            onSelect(term.id)
                        } label: {
                            Text(term.label)
                                .font(.system(size: 10))
                                .lineLimit(1)
                                .foregroundStyle(active ? AppTheme.onAccent : AppTheme.textSecondary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(
                                    active ? AppTheme.accent : AppTheme.surface.opacity(0.9),
                                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }
}

/// 页面头部卡：对应 Android 各页首个 `CardBlock`（标题 19sp、状态 11sp、说明 9sp），
/// 顶栏已有页面名，内容区不再渲染重复的大标题。
struct PageIntroCard<Actions: View>: View {
    let title: String
    var status: String? = nil
    var statusColor: Color? = nil
    var detail: String? = nil
    var footnote: String? = nil
    @ViewBuilder var actions: Actions

    init(
        title: String,
        status: String? = nil,
        statusColor: Color? = nil,
        detail: String? = nil,
        footnote: String? = nil
    ) where Actions == EmptyView {
        self.title = title
        self.status = status
        self.statusColor = statusColor
        self.detail = detail
        self.footnote = footnote
        self.actions = EmptyView()
    }

    init(
        title: String,
        status: String? = nil,
        statusColor: Color? = nil,
        detail: String? = nil,
        footnote: String? = nil,
        @ViewBuilder actions: () -> Actions
    ) {
        self.title = title
        self.status = status
        self.statusColor = statusColor
        self.detail = detail
        self.footnote = footnote
        self.actions = actions()
    }

    var body: some View {
        SectionCard {
            // 卡片背景绘制在 SectionCard 内部，必须让内容本身撑满宽度，
            // 否则外层 frame 只扩了布局宽度、卡片视觉仍是内容宽度。
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.system(size: 24, weight: .semibold))
                if let status {
                    Text(status)
                        .font(.system(size: 12))
                        .foregroundStyle(statusColor ?? AppTheme.textSecondary)
                }
                if let detail {
                    Text(detail)
                        .font(.system(size: 11))
                        .foregroundStyle(AppTheme.textSecondary)
                }
                actions
                if let footnote {
                    Text(footnote)
                        .font(.system(size: 10))
                        .foregroundStyle(AppTheme.textTertiary)
                        .padding(.top, 2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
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

    /// 完整日期，用于「最近同步于」这类需要年份的场景。
    static let fullDateTime: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "yyyy-MM-dd HH:mm"
        return formatter
    }()

    /// 带年份的解析器，兼容接口返回的 `2026-12-01 12:30` 与 `2026/12/01 12:30`。
    static let day: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "yyyy-MM-dd HH:mm"
        return formatter
    }()

    static func relative(_ date: Date?, pastLabel: String = "已结束") -> String {        guard let date else { return "时间待确认" }
        let seconds = Int(date.timeIntervalSinceNow)
        if seconds <= 0 { return pastLabel }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return "\(days)天\(hours)小时后" }
        if hours > 0 { return "\(hours)小时\(minutes)分钟后" }
        return "\(minutes)分钟后"
    }

    /// 对齐 Android `remainingTimeLabel`：徽标里的「剩余 N天M小时」。
    static func remainingBadge(
        _ date: Date?,
        now: Date,
        pastLabel: String = "已结束"
    ) -> String {
        guard let date else { return "时间待确认" }
        let seconds = Int(date.timeIntervalSince(now))
        if seconds <= 0 { return pastLabel }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return "剩余 \(days)天\(hours)小时" }
        if hours > 0 { return "剩余 \(hours)小时\(minutes)分钟" }
        return "剩余 \(minutes)分钟"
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

    /// 对齐 Android `HomeWidgetText.formatGpa`：>0 输出三位小数，否则「—」。
    static func gpa(_ value: Double) -> String {
        value > 0 ? String(format: "%.3f", value) : "—"
    }

    /// 对齐 Android `HomeWidgetText.formatCredit`：>0 输出一位小数，否则「0」。
    static func credit(_ value: Double) -> String {
        value > 0 ? String(format: "%.1f", value) : "0"
    }
}
