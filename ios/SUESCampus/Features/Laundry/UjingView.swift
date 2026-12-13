import SwiftUI

struct UjingView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedKind: LaundryKind = .wash

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 12) {
                    // 与 Android `MainActivity.kt:1153-1173` 的头部卡一致：标题、登录态、说明、入口。
                    PageIntroCard(
                        title: "U净",
                        status: store.ujingStatus.isEmpty
                            ? (store.ujingLoggedIn ? "已登录，订单只读" : "未登录，登录后可查看订单")
                            : store.ujingStatus,
                        statusColor: store.ujingLoggedIn ? AppTheme.success : AppTheme.warning,
                        detail: "只读订单 · 近 30 天 · 本月 \(String(format: "¥%.2f", store.thisMonthLaundrySpend))"
                    ) {
                        if !store.ujingLoggedIn {
                            Button("前往账户页登录") {
                                store.navigate(.account)
                            }
                            .appProminentButton()
                            .tint(AppTheme.accent)
                        }
                    }

                    if let order = store.snapshot.runningLaundry {
                        SectionCard(title: "当前订单", badge: "运行中", badgeColor: AppTheme.success) {
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("\(order.kind.rawValue) · \(order.deviceNo)")
                                        .font(.callout.weight(.medium))
                                    Text(order.storeName)
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textSecondary)
                                }
                                Spacer()
                                Text(countdown(order.estimatedEnd, now: context.date))
                                    .font(.title3.monospacedDigit().weight(.semibold))
                                    .foregroundStyle(AppTheme.success)
                            }
                        }
                    }

                    Picker("分类", selection: $selectedKind) {
                        ForEach(LaundryKind.allCases, id: \.self) { kind in
                            Text(kind.rawValue).tag(kind)
                        }
                    }
                    .pickerStyle(.segmented)
                    .tint(AppTheme.accent)

                    // 与 Android `MainActivity.kt` 的「本月统计」一致：按洗衣/烘干/饮水分别显示金额与笔数。
                    SectionCard(title: "本月统计", badge: "按分类") {
                        HStack(spacing: 10) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                let stats = monthlyStats(kind)
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(kind.rawValue)
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textSecondary)
                                    Text(String(format: "¥%.2f", stats.0))
                                        .font(.callout.weight(.semibold))
                                        .foregroundStyle(AppTheme.textPrimary)
                                    Text("\(stats.1) 笔")
                                        .font(.caption2)
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                    }

                    ForEach(filteredRecords) { record in
                        SectionCard(title: record.kind.rawValue, badge: money(record.amount)) {
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(record.title)
                                        .font(.callout.weight(.medium))
                                    Text(record.location)
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textSecondary)
                                }
                                Spacer()
                                Text(Formatters.dateTime.string(from: record.createdAt))
                                    .font(.caption2)
                                    .foregroundStyle(AppTheme.textTertiary)
                            }
                        }
                    }

                    if filteredRecords.isEmpty {
                        EmptyHint(text: "近 30 天暂无记录")
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 24)
            }
            .appScreen()
        }
        .refreshable {
            await store.refreshUjing()
        }
        .task(id: runningOrderTaskId) {
            guard let order = store.snapshot.runningLaundry else { return }
            let wait = max(2, order.estimatedEnd.timeIntervalSinceNow + 2)
            try? await Task.sleep(for: .seconds(wait))
            guard store.snapshot.runningLaundry?.orderId == order.orderId else { return }
            await store.refreshUjing()
        }
    }

    /// 当月某分类的（金额合计，笔数），与 Android「本月统计」口径一致。
    private func monthlyStats(_ kind: LaundryKind) -> (Double, Int) {
        let calendar = Calendar.current
        let now = Date()
        let records = store.snapshot.laundry.filter {
            $0.kind == kind
                && calendar.isDate($0.createdAt, equalTo: now, toGranularity: .month)
        }
        let total = records.compactMap(\.amount).reduce(0, +)
        return (total, records.count)
    }

    private var filteredRecords: [LaundryRecord] {
        let cutoff = Date().addingTimeInterval(-30 * 86_400)
        return store.snapshot.laundry
            .filter { $0.createdAt >= cutoff && $0.kind == selectedKind }
            .sorted { $0.createdAt > $1.createdAt }
    }

    private func money(_ value: Double?) -> String {
        guard let value else { return "金额未知" }
        return String(format: "¥%.2f", value)
    }

    private var runningOrderTaskId: String {
        guard let order = store.snapshot.runningLaundry else { return "none" }
        return "\(order.orderId)-\(order.estimatedEnd.timeIntervalSince1970)"
    }

    private func countdown(_ date: Date, now: Date) -> String {
        let seconds = max(0, Int(date.timeIntervalSince(now)))
        let hours = seconds / 3_600
        let minutes = seconds % 3_600 / 60
        return hours > 0
            ? String(format: "%d:%02d:%02d", hours, minutes, seconds % 60)
            : String(format: "%02d:%02d", minutes, seconds % 60)
    }
}
