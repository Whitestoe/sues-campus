import SwiftUI

/// U净页：对应 Android `MainActivity.kt:1130-1297` 的 `LaundryPage`。
/// 头部状态卡 → 分类三按钮（等宽）→ 当前分类本月花费卡 → 运行中订单 → 记录列表。
struct UjingView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedKind: LaundryKind = .wash

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 12) {
                    PageIntroCard(
                        title: "U净",
                        status: store.ujingLoggedIn ? "最近 30 天 · 下拉刷新" : "尚未登录 U净",
                        statusColor: store.ujingLoggedIn ? AppTheme.success : AppTheme.warning,
                        detail: "只读展示洗衣、烘干和饮水记录；金额来自官方订单详情或饮水记录。"
                    ) {
                        if !store.ujingLoggedIn {
                            Button {
                                store.navigate(.account)
                            } label: {
                                Text("前往账户登录")
                                    .font(.system(size: 14))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                            }
                            .buttonStyle(.plain)
                            .foregroundStyle(AppTheme.onAccent)
                            .background(AppTheme.accent, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                        }
                        if !store.ujingStatus.isEmpty {
                            Text(store.ujingStatus)
                                .font(.system(size: 10))
                                .foregroundStyle(AppTheme.accent)
                        }
                    }

                    // Android：三个等宽按钮，选中 Primary 填充，未选 SurfaceVariant + CardOutline 描边。
                    HStack(spacing: 6) {
                        ForEach(LaundryKind.allCases, id: \.self) { kind in
                            kindButton(kind)
                        }
                    }

                    // Android「本月统计」：一行三列，分类标签 + 金额 + 笔数。
                    SectionCard {
                        HStack {
                            Text("本月统计")
                                .font(.system(size: 11, weight: .semibold))
                            Spacer()
                            Text("按分类")
                                .font(.system(size: 10))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        HStack(spacing: 10) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                let stats = monthlyStats(kind)
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(kind.rawValue)
                                        .font(.system(size: 10))
                                        .foregroundStyle(AppTheme.textSecondary)
                                    Text(String(format: "¥%.2f", stats.0))
                                        .font(.system(size: 13, weight: .semibold))
                                        .monospacedDigit()
                                    Text("\(stats.1) 笔")
                                        .font(.system(size: 10))
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                    }

                    if let order = store.snapshot.runningLaundry {
                        SectionCard {
                            HStack(alignment: .center) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("\(order.kind.rawValue) · \(order.deviceNo)")
                                        .font(.system(size: 15, weight: .semibold))
                                    Text(order.storeName)
                                        .font(.system(size: 11))
                                        .foregroundStyle(AppTheme.accent)
                                }
                                Spacer()
                                Text(countdown(order.estimatedEnd, now: context.date))
                                    .font(.system(size: 20, weight: .semibold).monospacedDigit())
                                    .foregroundStyle(AppTheme.success)
                            }
                            Text("预计结束 \(Formatters.dateTime.string(from: order.estimatedEnd))")
                                .font(.system(size: 10))
                                .foregroundStyle(AppTheme.textTertiary)
                        }
                    }

                    // 未登录但有缓存时也展示记录，与 Android 一致（登录失效仍可查看历史）。
                    if store.ujingLoggedIn || !store.snapshot.laundry.isEmpty {
                        Text("\(selectedKind.rawValue)记录")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                            .frame(maxWidth: .infinity, alignment: .leading)

                        if filteredRecords.isEmpty {
                            SectionCard {
                                Text("暂无\(selectedKind.rawValue)记录")
                                    .font(.system(size: 16, weight: .semibold))
                                Text("近 30 天同步后会在这里显示。")
                                    .font(.system(size: 10))
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        } else {
                            ForEach(filteredRecords) { record in
                                historyCard(record)
                            }
                        }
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

    private func kindButton(_ kind: LaundryKind) -> some View {
        let selected = kind == selectedKind
        return Button {
            selectedKind = kind
        } label: {
            Text("\(kind.rawValue) \(count(for: kind))")
                .font(.system(size: 12))
                .frame(maxWidth: .infinity)
                .frame(height: 44)
                .foregroundStyle(selected ? AppTheme.onAccent : AppTheme.textPrimary)
                .background(
                    selected ? AppTheme.accent : AppTheme.surfaceRaised,
                    in: RoundedRectangle(cornerRadius: 12, style: .continuous)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .stroke(selected ? Color.clear : AppTheme.cardBorder, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }

    /// Android `LaundryHistoryCard`：标题 14sp semibold、分类 12sp、门店 11sp 主色、时间 10sp、金额 10sp success。
    private func historyCard(_ record: LaundryRecord) -> some View {
        SectionCard {
            HStack {
                Text(record.title.isEmpty ? "U净记录" : record.title)
                    .font(.system(size: 14, weight: .semibold))
                Spacer()
                Text(record.kind.rawValue)
                    .font(.system(size: 12))
                    .foregroundStyle(record.kind == .water ? AppTheme.accent : AppTheme.textSecondary)
            }
            if !record.location.isEmpty {
                Text(record.location)
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.accent)
            }
            Text(Formatters.dateTime.string(from: record.createdAt))
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textTertiary)
            if let amount = record.amount {
                Text(String(format: "¥%.2f", amount))
                    .font(.system(size: 10))
                    .foregroundStyle(AppTheme.success)
            }
        }
    }

    private func count(for kind: LaundryKind) -> Int {
        monthlyStats(kind).1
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
