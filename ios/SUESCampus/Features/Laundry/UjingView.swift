import SwiftUI

/// U净页布局策略：辅助功能字号下分类按钮纵向堆叠并按文字自适应高度，
/// 运行中订单与记录卡头也改为纵向，避免固定 48pt 高度裁切文字或倒计时被挤压。
enum UjingLayoutPolicy {
    static func stacksKindButtons(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    static func stacksRunningOrderRow(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    static func stacksHistoryHeader(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

/// U净页：对应 Android `MainActivity.kt:1130-1297` 的 `LaundryPage`。
/// 头部状态卡 → 分类三按钮（等宽）→ 当前分类本月花费卡 → 运行中订单 → 记录列表。
struct UjingView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var selectedKind: LaundryKind = .wash

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 12) {
                    PageIntroCard(
                        title: L10n.text("U净"),
                        status: store.ujingLoggedIn ? L10n.text("最近 30 天 · 下拉刷新") : L10n.text("尚未登录 U净"),
                        statusColor: store.ujingLoggedIn ? AppTheme.success : AppTheme.warning,
                        detail: L10n.text("只读展示洗衣、烘干和饮水记录；金额来自官方订单详情或饮水记录。")
                    ) {
                        if !store.ujingLoggedIn {
                            Button {
                                store.navigate(.account)
                            } label: {
                                Text("前往账户登录")
                                    .font(.app(14))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                            }
                            .buttonStyle(.plain)
                            .foregroundStyle(AppTheme.onAccent)
                            .background(AppTheme.accent, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                        }
                        if !store.ujingStatus.isEmpty {
                            Text(store.ujingStatus)
                                .font(.app(12))
                                .foregroundStyle(AppTheme.accent)
                        }
                    }

                    // Android：三个等宽按钮，选中 Primary 填充，未选 SurfaceVariant + CardOutline 描边。
                    if UjingLayoutPolicy.stacksKindButtons(for: dynamicTypeSize) {
                        VStack(spacing: 8) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                kindButton(kind, stacked: true)
                            }
                        }
                    } else {
                        HStack(spacing: 6) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                kindButton(kind, stacked: false)
                            }
                        }
                    }

                    // Android `LaundryPage`：统计卡只展示当前分类（`洗衣 · 本月花费`）。
                    let stats = monthlyStats(selectedKind)
                    SectionCard(variant: .standard) {
                        Text(L10n.format("%@ · 本月花费", kindTitle(selectedKind)))
                            .font(.app(12))
                            .foregroundStyle(AppTheme.textSecondary)
                        Text(String(format: "¥%.2f", stats.0))
                            .font(.app(28, weight: .semibold).monospacedDigit())
                            .foregroundStyle(AppTheme.textPrimary)
                        Text(L10n.format("最近 30 天 %lld 条记录", stats.1))
                            .font(.app(12))
                            .foregroundStyle(AppTheme.textTertiary)
                    }

                    if let order = store.snapshot.runningLaundry {
                        SectionCard(variant: .standard) {
                            if UjingLayoutPolicy.stacksRunningOrderRow(for: dynamicTypeSize) {
                                VStack(alignment: .leading, spacing: 6) {
                                    runningOrderIdentity(order)
                                    runningOrderCountdown(order, now: context.date)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            } else {
                                HStack(alignment: .center) {
                                    runningOrderIdentity(order)
                                    Spacer()
                                    runningOrderCountdown(order, now: context.date)
                                }
                            }
                            Text(L10n.format("预计结束 %@", Formatters.dateTime.string(from: order.estimatedEnd)))
                                .font(.app(12))
                                .foregroundStyle(AppTheme.textTertiary)
                        }
                    }

                    // 未登录但有缓存时也展示记录，与 Android 一致（登录失效仍可查看历史）。
                    if store.ujingLoggedIn || !store.snapshot.laundry.isEmpty {
                        Text(L10n.format("%@记录", kindTitle(selectedKind)))
                            .font(.app(12, weight: .semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                            .frame(maxWidth: .infinity, alignment: .leading)

                        if filteredRecords.isEmpty {
                            SectionCard(variant: .outlined) {
                                EmptyHint(
                                    icon: "washer",
                                    title: L10n.format("暂无%@记录", kindTitle(selectedKind)),
                                    detail: L10n.text("近 30 天同步后会在这里显示。")
                                )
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
            // 服务端在预计结束后仍可能返回 status 40；这里至少等 30s，
            // 避免订单“已到点但未完成”时每 2s 轮询一次形成忙循环。
            let wait = max(30, order.estimatedEnd.timeIntervalSinceNow + 2)
            try? await Task.sleep(for: .seconds(wait))
            guard store.snapshot.runningLaundry?.orderId == order.orderId else { return }
            await store.refreshUjing()
        }
    }

    private func runningOrderIdentity(_ order: LaundryOrder) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(L10n.format("%@ · %@", kindTitle(order.kind), order.deviceNo))
                .font(.app(15, weight: .semibold))
                .fixedSize(horizontal: false, vertical: true)
            Text(order.storeName)
                .font(.app(12))
                .foregroundStyle(AppTheme.accent)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func runningOrderCountdown(_ order: LaundryOrder, now: Date) -> some View {
        Text(countdown(order.estimatedEnd, now: now))
            .font(.app(20, weight: .semibold).monospacedDigit())
            .foregroundStyle(AppTheme.success)
            .fixedSize(horizontal: false, vertical: true)
    }

    private func kindButton(_ kind: LaundryKind, stacked: Bool) -> some View {
        let selected = kind == selectedKind
        return Button {
            selectedKind = kind
        } label: {
            Text(L10n.format("%@ %lld", kindTitle(kind), count(for: kind)))
                .font(.app(14))
                .lineLimit(stacked ? 2 : 1)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity)
                .padding(.vertical, stacked ? 8 : 0)
                .frame(height: stacked ? nil : 48)
                .frame(minHeight: stacked ? DesignTokens.Touch.minTarget : nil)
                .foregroundStyle(selected ? AppTheme.onAccent : AppTheme.textPrimary)
                .background(
                    selected ? AppTheme.accent : AppTheme.surfaceRaised,
                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .stroke(selected ? Color.clear : AppTheme.cardBorder, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }

    /// Android `LaundryHistoryCard`：标题 14sp semibold、分类 12sp、门店 11sp 主色、时间 10sp、金额 10sp success。
    private func historyCard(_ record: LaundryRecord) -> some View {
        SectionCard(variant: .tonal) {
            if UjingLayoutPolicy.stacksHistoryHeader(for: dynamicTypeSize) {
                VStack(alignment: .leading, spacing: 4) {
                    historyTitle(record)
                    historyKindLabel(record)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack {
                    historyTitle(record)
                    Spacer()
                    historyKindLabel(record)
                }
            }
            if !record.location.isEmpty {
                Text(record.location)
                    .font(.app(12))
                    .foregroundStyle(AppTheme.accent)
            }
            Text(Formatters.dateTime.string(from: record.createdAt))
                .font(.app(12))
                .foregroundStyle(AppTheme.textTertiary)
            if let amount = record.amount {
                Text(String(format: "¥%.2f", amount))
                    .font(.app(12))
                    .foregroundStyle(AppTheme.success)
            }
        }
    }

    private func historyTitle(_ record: LaundryRecord) -> some View {
        Text(localizedHistoryTitle(record))
            .font(.app(14, weight: .semibold))
            .fixedSize(horizontal: false, vertical: true)
    }

    /// 历史记录缓存中保存的是稳定中文标识（如「5号 · 滚筒洗衣机」），
    /// 显示时再按当前语言重组，避免切换语言后旧记录仍显示旧语言。
    private func localizedHistoryTitle(_ record: LaundryRecord) -> String {
        let title = record.title
        if title.isEmpty { return L10n.text("U净记录") }
        if title == "洗衣设备" || title == "饮水设备" || title == "U净记录" {
            return L10n.text(title)
        }
        let waterSuffix = "号饮水机"
        if title.hasSuffix(waterSuffix) {
            return L10n.format("%@号饮水机", String(title.dropLast(waterSuffix.count)))
        }
        if let separator = title.range(of: "号 · ") {
            let number = String(title[..<separator.lowerBound])
            let deviceType = String(title[separator.upperBound...])
            return L10n.format("%@号 · %@", number, localizedDeviceType(deviceType, kind: record.kind))
        }
        return title
    }

    /// 历史记录里的设备类型是服务端中文标识，展示时按当前语言映射；未知类型回退到分类名称。
    private func localizedDeviceType(_ raw: String, kind: LaundryKind) -> String {
        let knownTypes = ["滚筒洗衣机", "波轮洗衣机", "洗衣机", "烘干机", "洗鞋机", "饮水机"]
        return knownTypes.contains(raw) ? L10n.text(raw) : kindTitle(kind)
    }

    private func historyKindLabel(_ record: LaundryRecord) -> some View {
        Text(kindTitle(record.kind))
            .font(.app(12))
            .foregroundStyle(record.kind == .water ? AppTheme.accent : AppTheme.textSecondary)
            .fixedSize(horizontal: false, vertical: true)
    }

    private func count(for kind: LaundryKind) -> Int {
        monthlyStats(kind).1
    }

    /// 分类枚举的 rawValue 同时用于解析与持久化，显示时再按当前语言取标题。
    private func kindTitle(_ kind: LaundryKind) -> String {
        switch kind {
        case .wash: return L10n.text("洗衣机")
        case .dry: return L10n.text("烘干机")
        case .water: return L10n.text("饮水机")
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
