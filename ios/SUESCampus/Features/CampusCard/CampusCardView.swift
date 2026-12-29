import SwiftUI

/// 校园卡交易行布局策略：辅助功能字号下把分类汇总与交易明细改为纵向排列，
/// 金额与说明不再被横向挤压，说明允许换行而不截断。
enum CampusCardLayoutPolicy {
    static func stacksTransactionRows(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

/// 校园卡页：对应 Android `MainActivity.kt:2388-2449` 的 `CampusCardPage`。
/// 结构：状态卡（标题/状态/未登录按钮）+ 单张内容卡（余额/卡号/更新时间/本月交易/全部明细）。
/// 登录入口只在账户页，本页不重复渲染登录表单（Android 同）。
struct CampusCardView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var card: CampusCardSnapshot { store.snapshot.card }

    private var categorySummary: [(category: String, count: Int, total: Double)] {
        // 与「本月交易 · 共 N 笔」保持同一口径，否则金额与笔数对不上。
        Dictionary(grouping: monthTransactions, by: { $0.category.isEmpty ? "其他" : $0.category })
            .map { (category, items) in
                (
                    category,
                    items.count,
                    items.compactMap(\.amount).reduce(0, +)
                )
            }
            .sorted { $0.total > $1.total }
    }

    private var monthTransactions: [CardTransaction] {
        let calendar = Calendar.current
        let now = Date()
        return card.transactions.filter { transaction in
            guard let date = Self.parseTime(transaction.time) else { return false }
            return calendar.isDate(date, equalTo: now, toGranularity: .month)
        }
    }

    /// 是否有可展示的缓存：余额、卡号或任一交易记录存在即视为有缓存，
    /// 与 Android 一致——未登录也能继续看上次同步的数据。
    private var hasCachedCard: Bool {
        card.balance > 0 || card.cardNumber?.isEmpty == false || !card.transactions.isEmpty
    }

    private var statusText: String {
        if store.campusLoggedIn { return L10n.text("本月余额与消费记录 · 下拉刷新") }
        if hasCachedCard { return L10n.text("登录已失效，可继续查看上次缓存") }
        return L10n.text("尚未连接完美校园")
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                SectionCard(variant: .standard) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("校园卡")
                            .font(.app(19, weight: .semibold))
                        Text(statusText)
                            .font(.app(12))
                            .foregroundStyle(store.campusLoggedIn ? AppTheme.success : AppTheme.warning)
                        if !store.campusLoggedIn {
                            Button {
                                store.navigate(.account)
                            } label: {
                                Text("前往账户页登录")
                                    .font(.app(14))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                            }
                            .buttonStyle(.plain)
                            .foregroundStyle(AppTheme.accent)
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .stroke(AppTheme.accent.opacity(0.72), lineWidth: 1)
                            )
                            .padding(.top, 8)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                SectionCard(variant: hasCachedCard ? .primary : .outlined) {
                    if hasCachedCard {
                        cardContent
                    } else {
                        EmptyHint(
                            icon: "creditcard",
                            title: L10n.text("暂无校园卡缓存"),
                            detail: L10n.text("连接完美校园并下拉更新成功后，本月消费会保存在本机。")
                        )
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .refreshable { await store.refreshCampusCard() }
    }

    /// 对齐 Android `CardContent`（`MainActivity.kt:2986-3045`）：余额 42sp、标签 12sp、
    /// 卡号 12sp、更新时间 10sp、分区标题 12sp medium、交易行 12/10/12。
    private var cardContent: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("¥\(String(format: "%.2f", card.balance))")
                .font(.app(42))
                .monospacedDigit()
            Text("校园卡余额 · 元")
                .font(.app(12))
                .foregroundStyle(AppTheme.textSecondary)
            if let number = card.cardNumber, !number.isEmpty {
                Text(L10n.format("卡号  %@", maskedCardNumber(number)))
                    .font(.app(12))
            }
            // Android `str_0272` + `formatMonthDayTime`：MM-dd HH:mm。
            Text(L10n.format("更新时间 %@", Formatters.dateTime.string(from: card.fetchedAt)))
                .font(.app(12))
                .foregroundStyle(AppTheme.textTertiary)

            Divider().overlay(AppTheme.divider)

            Text("本月交易")
                .font(.app(12, weight: .medium))
            if monthTransactions.isEmpty {
                Text("没有读取到消费记录")
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                Text(L10n.format("共 %lld 笔", monthTransactions.count))
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textTertiary)
                ForEach(categorySummary, id: \.category) { item in
                    categoryRow(item)
                }
            }

            Divider().overlay(AppTheme.divider)

            Text("全部明细")
                .font(.app(12, weight: .medium))
            if card.transactions.isEmpty {
                Text("没有读取到消费记录")
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                ForEach(card.transactions) { transaction in
                    transactionRow(transaction)
                }
            }
        }
    }

    @ViewBuilder
    private func categoryRow(_ item: (category: String, count: Int, total: Double)) -> some View {
        let title = Text(L10n.format("%@  %lld 笔", L10n.text(item.category), item.count)).font(.app(12))
        let amount = Text(signedAmount(item.total))
            .font(.app(12))
            .foregroundStyle(item.total >= 0 ? AppTheme.success : AppTheme.textPrimary)
            .monospacedDigit()
        if CampusCardLayoutPolicy.stacksTransactionRows(for: dynamicTypeSize) {
            VStack(alignment: .leading, spacing: 2) {
                title.fixedSize(horizontal: false, vertical: true)
                amount.fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        } else {
            HStack {
                title
                Spacer()
                amount
            }
        }
    }

    @ViewBuilder
    private func transactionRow(_ transaction: CardTransaction) -> some View {
        let place = transaction.place.isEmpty ? L10n.text("未知地点") : transaction.place
        let meta = L10n.format(
            "%@ · %@ · %@",
            transaction.time,
            L10n.text(transaction.category.isEmpty ? "其他" : transaction.category),
            transaction.isExpense ? L10n.text("支出") : L10n.text("入账")
        )
        let amountText = transaction.amount.map(signedAmount) ?? L10n.text("金额未识别")
        let amount = Text(amountText)
            .font(.app(12))
            .foregroundStyle(transaction.isExpense ? AppTheme.textPrimary : AppTheme.success)
            .monospacedDigit()
        if CampusCardLayoutPolicy.stacksTransactionRows(for: dynamicTypeSize) {
            VStack(alignment: .leading, spacing: 2) {
                Text(place)
                    .font(.app(12))
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                Text(meta)
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textTertiary)
                    .fixedSize(horizontal: false, vertical: true)
                amount
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, 4)
        } else {
            HStack(alignment: .center, spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(place)
                        .font(.app(12))
                        .lineLimit(1)
                    Text(meta)
                        .font(.app(12))
                        .foregroundStyle(AppTheme.textTertiary)
                }
                Spacer()
                amount
            }
            .padding(.vertical, 4)
        }
    }

    private func signedAmount(_ amount: Double) -> String {
        L10n.format("%@¥%.2f 元", amount >= 0 ? "+" : "−", abs(amount))
    }

    /// 卡号只露末四位，前面固定 4 个星号（Android `卡号  ****1234`）。
    private func maskedCardNumber(_ number: String) -> String {
        let digits = number.filter(\.isNumber)
        guard digits.count > 4 else { return "****" + digits }
        return "****" + digits.suffix(4)
    }

    /// 校园卡时间可能是 `2026-12-01 12:30`、`今天 11:32`、`昨天 18:20` 或 `12-08 06:20`。
    /// 解析失败时不参与「本月」筛选，避免把未知时间的记录算进本月。
    static func parseTime(_ raw: String) -> Date? {
        let trimmed = raw.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return nil }

        let calendar = Calendar.current
        let now = Date()

        // `今天 11:32` / `昨天 18:20`
        for (prefix, dayOffset) in [("今天", 0), ("昨天", -1)] where trimmed.hasPrefix(prefix) {
            let clock = trimmed.dropFirst(prefix.count).trimmingCharacters(in: .whitespaces)
            if let seconds = parseClock(clock),
               let day = calendar.date(byAdding: .day, value: dayOffset, to: calendar.startOfDay(for: now)) {
                return day.addingTimeInterval(seconds)
            }
        }

        // `2026-12-01 12:30`
        if let date = Formatters.fullDateTime.date(from: trimmed) { return date }

        // `12-08 06:20`
        if let date = Formatters.dateTime.date(from: trimmed) { return date }

        // `2026-12-01`
        let dayOnly = DateFormatter()
        dayOnly.locale = Locale(identifier: "zh_CN")
        dayOnly.dateFormat = "yyyy-MM-dd"
        return dayOnly.date(from: trimmed)
    }

    /// 解析 `HH:mm` / `H:mm` 为当天秒数。
    private static func parseClock(_ raw: String) -> TimeInterval? {
        let parts = raw.split(separator: ":")
        guard parts.count == 2,
              let hour = Int(parts[0]),
              let minute = Int(parts[1]),
              (0..<24).contains(hour),
              (0..<60).contains(minute) else { return nil }
        return TimeInterval(hour * 3_600 + minute * 60)
    }
}
