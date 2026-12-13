import SwiftUI

/// 校园卡页：对应 Android `MainActivity.kt:2388-2449` 的 `CampusCardPage`。
/// 结构：状态卡（标题/状态/未登录按钮）+ 单张内容卡（余额/卡号/更新时间/本月交易/全部明细）。
/// 登录入口只在账户页，本页不重复渲染登录表单（Android 同）。
struct CampusCardView: View {
    @EnvironmentObject private var store: AppStore

    private var card: CampusCardSnapshot { store.snapshot.card }

    private var categorySummary: [(category: String, count: Int, total: Double)] {
        Dictionary(grouping: card.transactions, by: { $0.category.isEmpty ? "其他" : $0.category })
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
        if store.campusLoggedIn { return "本月余额与消费记录 · 下拉刷新" }
        if hasCachedCard { return "登录已失效，可继续查看上次缓存" }
        return "尚未连接完美校园"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                SectionCard {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("校园卡")
                            .font(.system(size: 19, weight: .semibold))
                        Text(statusText)
                            .font(.system(size: 11))
                            .foregroundStyle(store.campusLoggedIn ? AppTheme.success : AppTheme.warning)
                        if !store.campusLoggedIn {
                            Button {
                                store.navigate(.account)
                            } label: {
                                Text("前往账户页登录")
                                    .font(.system(size: 14))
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

                SectionCard {
                    if hasCachedCard {
                        cardContent
                    } else {
                        Text("暂无校园卡缓存")
                            .font(.system(size: 16, weight: .semibold))
                        Text("连接完美校园并下拉更新成功后，本月消费会保存在本机。")
                            .font(.system(size: 11))
                            .foregroundStyle(AppTheme.textSecondary)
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
            Text(String(format: "%.2f", card.balance))
                .font(.system(size: 42))
                .monospacedDigit()
            Text("校园卡余额 · 元")
                .font(.system(size: 12))
                .foregroundStyle(AppTheme.textSecondary)
            if let number = card.cardNumber, !number.isEmpty {
                Text("卡号  \(maskedCardNumber(number))")
                    .font(.system(size: 12))
            }
            Text("更新时间  \(Formatters.fullDateTime.string(from: card.fetchedAt))")
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textTertiary)

            Divider().overlay(AppTheme.divider)

            Text("本月交易")
                .font(.system(size: 12, weight: .medium))
            if monthTransactions.isEmpty {
                Text("没有读取到消费记录")
                    .font(.system(size: 12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                Text("共 \(monthTransactions.count) 笔")
                    .font(.system(size: 10))
                    .foregroundStyle(AppTheme.textTertiary)
                ForEach(categorySummary, id: \.category) { item in
                    HStack {
                        Text("\(item.category)  \(item.count) 笔")
                            .font(.system(size: 12))
                        Spacer()
                        Text(signedAmount(item.total))
                            .font(.system(size: 12))
                            .foregroundStyle(item.total >= 0 ? AppTheme.success : AppTheme.textPrimary)
                            .monospacedDigit()
                    }
                }
            }

            Divider().overlay(AppTheme.divider)

            Text("全部明细")
                .font(.system(size: 12, weight: .medium))
            if card.transactions.isEmpty {
                Text("没有读取到消费记录")
                    .font(.system(size: 12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                ForEach(card.transactions) { transaction in
                    HStack(alignment: .center, spacing: 10) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(transaction.place.isEmpty ? "未知地点" : transaction.place)
                                .font(.system(size: 12))
                                .lineLimit(1)
                            Text(
                                "\(transaction.time) · \(transaction.category.isEmpty ? "其他" : transaction.category) · \(transaction.isExpense ? "支出" : "入账")"
                            )
                            .font(.system(size: 10))
                            .foregroundStyle(AppTheme.textTertiary)
                        }
                        Spacer()
                        Text(transaction.amount.map(signedAmount) ?? "金额未识别")
                            .font(.system(size: 12))
                            .foregroundStyle(transaction.isExpense ? AppTheme.textPrimary : AppTheme.success)
                            .monospacedDigit()
                    }
                    .padding(.vertical, 4)
                }
            }
        }
    }

    private func signedAmount(_ amount: Double) -> String {
        String(format: "%@¥%.2f 元", amount >= 0 ? "+" : "−", abs(amount))
    }

    /// 卡号只露末四位，其余用 * 占位（与「不常驻展示完整卡号」的约定一致）。
    private func maskedCardNumber(_ number: String) -> String {
        let digits = number.filter(\.isNumber)
        guard digits.count > 4 else { return String(repeating: "*", count: max(0, digits.count - 4)) + digits }
        return String(repeating: "*", count: digits.count - 4) + digits.suffix(4)
    }

    /// 校园卡时间形如 `2026-12-01 12:30`；解析失败时不参与「本月」筛选。
    static func parseTime(_ raw: String) -> Date? {
        let trimmed = raw.trimmingCharacters(in: .whitespaces)
        if let date = Formatters.day.date(from: trimmed) { return date }
        return Formatters.day.date(from: String(trimmed.prefix(10)) + " 00:00")
    }
}
