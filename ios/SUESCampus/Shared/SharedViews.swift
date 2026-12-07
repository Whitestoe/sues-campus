import SwiftUI

struct SectionCard<Content: View>: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.homeWidgetCategory) private var category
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
        let opacity = usesWidgetStyle ? appearance.effectiveWidgetOpacity : 1
        let gradient = usesWidgetStyle ? LinearGradient(
            colors: [AppTheme.surfaceTop, AppTheme.widgetSurface],
            startPoint: .top,
            endPoint: .bottom
        ) : AppTheme.cardGradient
        let stroke = usesWidgetStyle ? AppTheme.widgetOverlay : AppTheme.divider
        VStack(alignment: .leading, spacing: 12) {
            if title != nil || badge != nil {
                HStack {
                    if let title {
                        Text(title)
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    Spacer()
                    if let badge {
                        Text(badge)
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(badgeColor ?? AppTheme.accent(for: category))
                    }
                }
            }
            content
        }
        .padding(15)
        .background {
            RoundedRectangle(cornerRadius: 22)
                .fill(gradient)
                .opacity(opacity)
        }
        .overlay {
            RoundedRectangle(cornerRadius: 22)
                .stroke(stroke.opacity(opacity), lineWidth: 1)
        }
        .shadow(color: .black.opacity(0.28), radius: 14, y: 7)
    }
}

struct MetricText: View {
    let value: String
    let caption: String
    var color: Color? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                .font(.system(size: 30, weight: .semibold, design: .serif))
                .foregroundStyle(color ?? AppTheme.textPrimary)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(caption)
                .font(.caption2)
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(1)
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
