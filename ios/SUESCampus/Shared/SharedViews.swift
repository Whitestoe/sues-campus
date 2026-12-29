import SwiftUI

/// 兼容旧调用点的卡片入口：默认降为普通 `.standard` 容器（无阴影/无渐变）；
/// 需要强调的页面显式传 `.primary`（每页至多 1 个）。widget 仍保持原 widget 外观。
struct SectionCard<Content: View>: View {
    let title: String?
    let badge: String?
    let badgeColor: Color?
    let variant: CardVariant
    let usesWidgetSurface: Bool
    let content: Content

    init(
        title: String? = nil,
        badge: String? = nil,
        badgeColor: Color? = nil,
        variant: CardVariant = .standard,
        usesWidgetSurface: Bool = false,
        @ViewBuilder content: () -> Content
    ) {
        self.title = title
        self.badge = badge
        self.badgeColor = badgeColor
        self.variant = variant
        self.usesWidgetSurface = usesWidgetSurface
        self.content = content()
    }

    var body: some View {
        SurfaceCard(
            title: title,
            badge: badge,
            badgeColor: badgeColor,
            variant: variant,
            usesWidgetSurface: usesWidgetSurface
        ) {
            content
        }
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
                // compactSize/wideSize 已经是 @ScaledMetric，别再二次缩放
                .font(.system(size: wide ? wideSize : compactSize, weight: .semibold))
                .monospacedDigit()
                .foregroundStyle(color ?? AppTheme.textPrimary)
                .lineLimit(DesignTokens.Typography.maxLinesPrimaryValue)
                .minimumScaleFactor(0.7)
            Text(caption)
                .font(.app(DesignTokens.Typography.widgetUnit))
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(2)
        }
    }
}

/// 统一空状态：SF Symbol 图标 + 标题 + 可选简短说明。
/// `init(text:)` 保留旧调用兼容：首行作为标题，其余行作为说明。
struct EmptyHint: View {
    let icon: String
    let title: String
    let detail: String?

    init(text: String, icon: String = "tray") {
        self.icon = icon
        let lines = text.split(separator: "\n", omittingEmptySubsequences: true)
            .map(String.init)
        self.title = lines.first ?? text
        self.detail = lines.count > 1 ? lines.dropFirst().joined(separator: "\n") : nil
    }

    init(icon: String = "tray", title: String, detail: String? = nil) {
        self.icon = icon
        self.title = title
        self.detail = detail
    }

    var body: some View {
        VStack(spacing: 6) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(AppTheme.textTertiary)
                .accessibilityHidden(true)
            Text(title)
                .font(.app(15, style: .sectionTitle, weight: .semibold))
                .foregroundStyle(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            if let detail, !detail.isEmpty {
                Text(detail)
                    .font(.app(12, style: .footnote))
                    .foregroundStyle(AppTheme.textTertiary)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 70, alignment: .center)
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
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
            .font(.app(GeneratedDesignTokens.Typography.widgetTertiary))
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
        var label: String { isCurrent ? L10n.format("%@ · 当前", name) : name }
    }

    let terms: [Term]
    let activeId: String
    let onSelect: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("学期")
                .font(.app(12, style: .caption))
                .foregroundStyle(AppTheme.textSecondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(terms) { term in
                        let active = term.id == activeId
                        Button {
                            onSelect(term.id)
                        } label: {
                            Text(term.label)
                                .font(.app(12, style: .footnote))
                                .lineLimit(1)
                                .foregroundStyle(active ? AppTheme.onAccent : AppTheme.textSecondary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 10)
                                .background(
                                    active ? AppTheme.accent : AppTheme.surface.opacity(0.9),
                                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                                )
                                // 视觉胶囊保持紧凑，点击区域至少 44pt。
                                .frame(minHeight: DesignTokens.Touch.minTarget)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(Text(term.label))
                        .accessibilityAddTraits(active ? .isSelected : [])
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
        // 页面头部直接落在页面背景上，不再额外套一层卡片，进一步降低卡片堆叠感。
        SectionCard(variant: .plain) {
            // 卡片背景绘制在 SectionCard 内部，必须让内容本身撑满宽度，
            // 否则外层 frame 只扩了布局宽度、卡片视觉仍是内容宽度。
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.app(24, style: .pageTitle, weight: .semibold))
                if let status {
                    Text(status)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(statusColor ?? AppTheme.textSecondary)
                }
                if let detail {
                    Text(detail)
                        .font(.app(12, style: .footnote))
                        .foregroundStyle(AppTheme.textSecondary)
                }
                actions
                if let footnote {
                    Text(footnote)
                        .font(.app(12, style: .caption))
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

    static func relative(_ date: Date?, pastLabel: String = L10n.text("已结束")) -> String {
        guard let date else { return L10n.text("时间待确认") }
        let seconds = Int(date.timeIntervalSinceNow)
        if seconds <= 0 { return pastLabel }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return L10n.format("%lld天%lld小时后", days, hours) }
        if hours > 0 { return L10n.format("%lld小时%lld分钟后", hours, minutes) }
        return L10n.format("%lld分钟后", minutes)
    }

    /// 对齐 Android `remainingTimeLabel`：徽标里的「剩余 N天M小时」。
    static func remainingBadge(
        _ date: Date?,
        now: Date,
        pastLabel: String = L10n.text("已结束")
    ) -> String {
        guard let date else { return L10n.text("时间待确认") }
        let seconds = Int(date.timeIntervalSince(now))
        if seconds <= 0 { return pastLabel }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return L10n.format("剩余 %lld天%lld小时", days, hours) }
        if hours > 0 { return L10n.format("剩余 %lld小时%lld分钟", hours, minutes) }
        return L10n.format("剩余 %lld分钟", minutes)
    }

    static func countdownParts(
        _ date: Date?,
        now: Date,
        pastLabel: String
    ) -> (value: String, unit: String) {
        guard let date else { return ("—", L10n.text("时间待确认")) }
        let seconds = Int(date.timeIntervalSince(now))
        if seconds <= 0 { return (pastLabel, "") }
        let days = seconds / 86_400
        let hours = seconds % 86_400 / 3_600
        let minutes = seconds % 3_600 / 60
        if days > 0 { return ("\(days)", L10n.format("天%lld小时", hours)) }
        if hours > 0 { return ("\(hours)", L10n.format("小时%lld分", minutes)) }
        return ("\(minutes)", L10n.text("分钟"))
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
