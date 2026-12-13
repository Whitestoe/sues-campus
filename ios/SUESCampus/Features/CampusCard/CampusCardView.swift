import SwiftUI

/// 校园卡页：对应 Android `Page.CAMPUS_CARD`（MainActivity 独立页）。
/// 余额 + 分类统计 + 全部交易明细；登录入口复用完美校园短信登录。
struct CampusCardView: View {
    @EnvironmentObject private var store: AppStore
    @State private var phone = ""
    @State private var code = ""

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

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageIntroCard(
                    title: "校园卡",
                    status: store.campusLoggedIn ? "已登录，可刷新余额与交易" : "未登录，登录后读取余额",
                    statusColor: store.campusLoggedIn ? AppTheme.success : AppTheme.warning,
                    detail: "只读取余额与交易明细"
                ) {
                    if !store.campusLoggedIn {
                        Button("前往账户页登录") {
                            store.navigate(.account)
                        }
                        .appProminentButton()
                        .tint(AppTheme.accent)
                    }
                }

                SectionCard(
                    title: "余额",
                    badge: store.campusLoggedIn ? Formatters.fullDateTime.string(from: card.fetchedAt) : nil
                ) {
                    if store.campusLoggedIn {
                        HStack(alignment: .firstTextBaseline, spacing: 8) {
                            Text(String(format: "¥%.2f", card.balance))
                                .font(.system(size: GeneratedDesignTokens.Typography.widgetPrimaryCompact, weight: .bold))
                                .monospacedDigit()
                            Text("元")
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                            Spacer()
                            Button {
                                Task { await store.refreshCampusCard() }
                            } label: {
                                if store.campusBusy {
                                    ProgressView().controlSize(.small)
                                } else {
                                    Text("刷新")
                                }
                            }
                            .buttonStyle(.bordered)
                            .tint(AppTheme.accent)
                            .disabled(store.campusBusy)
                        }
                        if let number = card.cardNumber, !number.isEmpty {
                            // 与 Android 校园卡卡号一致：只显示末四位，避免完整卡号常驻界面。
                            Text("卡号 \(maskedCardNumber(number))")
                                .font(.caption)
                                .foregroundStyle(AppTheme.textTertiary)
                        }
                        Text("本月 \(monthTransactions.count) 笔 · 更新于 \(Formatters.fullDateTime.string(from: card.fetchedAt))")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textTertiary)
                        Button("退出完美校园", role: .destructive) {
                            store.logoutPerfectCampus()
                        }
                        .font(.caption)
                    } else {
                        campusLogin
                    }
                    if !store.campusStatus.isEmpty {
                        Text(store.campusStatus)
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }

                if store.campusLoggedIn {
                    SectionCard(title: "分类统计", badge: "\(card.transactions.count) 笔") {
                        if categorySummary.isEmpty {
                            Text("同步后显示消费分类")
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                        } else {
                            ForEach(categorySummary, id: \.category) { item in
                                HStack {
                                    Text(item.category)
                                        .font(.caption.weight(.medium))
                                    Spacer()
                                    Text("\(item.count) 笔")
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textSecondary)
                                    Text(String(format: "¥%.2f", item.total))
                                        .font(.caption.weight(.semibold))
                                        .monospacedDigit()
                                }
                            }
                        }
                    }

                    SectionCard(title: "交易明细", badge: card.transactions.isEmpty ? nil : "共 \(card.transactions.count) 笔") {
                        if card.transactions.isEmpty {
                            Text("暂无交易记录")
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                        } else {
                            ForEach(card.transactions) { transaction in
                                transactionRow(transaction)
                                if transaction.id != card.transactions.last?.id {
                                    Divider().overlay(AppTheme.divider)
                                }
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, GeneratedDesignTokens.Widget.screenPadding)
            .padding(.vertical, 12)
        }
        .background(AppTheme.background.ignoresSafeArea())
    }

    private var campusLogin: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("完美校园只允许一个有效会话，本 App 登录可能使官方 App 下线。")
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
            TextField("完美校园手机号", text: $phone)
                .keyboardType(.phonePad)
                .textFieldStyle(.roundedBorder)
            HStack {
                TextField("短信验证码", text: $code)
                    .keyboardType(.numberPad)
                    .textFieldStyle(.roundedBorder)
                Button("发送") {
                    Task { await store.sendPerfectCampusCode(phone: phone) }
                }
                .buttonStyle(.bordered)
                .tint(AppTheme.accent)
            }
            Button("登录完美校园") {
                Task { await store.loginPerfectCampus(phone: phone, code: code) }
            }
            .appProminentButton()
            .tint(AppTheme.accent)
            .disabled(phone.isEmpty || code.isEmpty || store.campusBusy)
        }
    }

    private func transactionRow(_ transaction: CardTransaction) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            VStack(alignment: .leading, spacing: 3) {
                Text(transaction.place.isEmpty ? "未知地点" : transaction.place)
                    .font(.footnote)
                    .lineLimit(1)
                Text(transaction.time)
                    .font(.caption2)
                    .foregroundStyle(AppTheme.textTertiary)
            }
            Spacer()
            if let amount = transaction.amount {
                Text(
                    (transaction.isExpense ? "−" : "+")
                        + String(format: "¥%.2f", abs(amount))
                )
                .font(.footnote.weight(.semibold))
                .foregroundStyle(transaction.isExpense ? AppTheme.textPrimary : AppTheme.success)
                .monospacedDigit()
            }
        }
        .padding(.vertical, 4)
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
