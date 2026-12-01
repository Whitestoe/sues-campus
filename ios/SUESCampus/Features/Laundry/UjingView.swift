import SwiftUI

struct UjingView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedKind: LaundryKind?

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 13) {
                    PageHeader(
                        title: "U净",
                        subtitle: "只读订单 · 近 30 天 · 本月 \(String(format: "¥%.2f", store.thisMonthLaundrySpend))"
                    )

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
                        Text("全部").tag(LaundryKind?.none)
                        ForEach(LaundryKind.allCases, id: \.self) { kind in
                            Text(kind.rawValue).tag(Optional(kind))
                        }
                    }
                    .pickerStyle(.segmented)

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
                .padding(16)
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

    private var filteredRecords: [LaundryRecord] {
        let cutoff = Date().addingTimeInterval(-30 * 86_400)
        return store.snapshot.laundry
            .filter { $0.createdAt >= cutoff && (selectedKind == nil || $0.kind == selectedKind) }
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
