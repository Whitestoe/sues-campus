import SwiftUI

struct SectionCard<Content: View>: View {
    let title: String?
    let badge: String?
    let badgeColor: Color
    let content: Content

    init(
        title: String? = nil,
        badge: String? = nil,
        badgeColor: Color = AppTheme.accent,
        @ViewBuilder content: () -> Content
    ) {
        self.title = title
        self.badge = badge
        self.badgeColor = badgeColor
        self.content = content()
    }

    var body: some View {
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
                            .foregroundStyle(badgeColor)
                    }
                }
            }
            content
        }
        .padding(15)
        .background(AppTheme.cardGradient, in: RoundedRectangle(cornerRadius: 22))
        .overlay {
            RoundedRectangle(cornerRadius: 22)
                .stroke(Color.white.opacity(0.08), lineWidth: 1)
        }
        .shadow(color: .black.opacity(0.28), radius: 14, y: 7)
    }
}

struct MetricText: View {
    let value: String
    let caption: String
    var color: Color = AppTheme.textPrimary

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                .font(.system(size: 30, weight: .semibold, design: .serif))
                .foregroundStyle(color)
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
