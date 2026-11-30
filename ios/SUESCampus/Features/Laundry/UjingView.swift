import SwiftUI

struct UjingView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedKind: LaundryKind?

    var body: some View {
        ScrollView {
            VStack(spacing: 13) {
                PageHeader(
                    title: "U净",
                    subtitle: "只读订单 · 近 30 天 · 本月 \(String(format: "¥%.2f", store.thisMonthLaundrySpend))"
                )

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
}
