import SwiftUI

struct LearningView: View {
    @EnvironmentObject private var store: AppStore

    private struct TaskSection: Identifiable {
        let kind: LearningKind
        let title: String
        let emptyText: String
        let items: [LearningTask]
        var id: LearningKind { kind }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                PageHeader(title: "学习通事项", subtitle: "作业、考试和签到 · 独立网页会话")
                // 与 Android `LearningPage` 的状态卡对齐：显示登录态、说明和入口。
                SectionCard(
                    title: "学习通",
                    badge: store.learningLoggedIn ? "已连接" : "未登录",
                    badgeColor: store.learningLoggedIn ? AppTheme.success : AppTheme.warning
                ) {
                    Text(store.learningLoggedIn ? "独立网页会话已连接" : "尚未登录学习通")
                        .font(.caption)
                        .foregroundStyle(store.learningLoggedIn ? AppTheme.success : AppTheme.warning)
                    Text(
                        store.learningStatus.isEmpty
                            ? "独立会话，不保存密码；下拉刷新。"
                            : "\(store.learningStatus)\(store.learningUpdatedAt.map { " · 抓取于 \(Formatters.dateTime.string(from: $0))" } ?? "")"
                    )
                    .font(.caption2)
                    .foregroundStyle(AppTheme.textSecondary)
                    if !store.learningLoggedIn {
                        Button("前往账户页登录") {
                            store.navigate(.account)
                        }
                        .appProminentButton()
                        .tint(AppTheme.accent)
                    }
                }
                if store.snapshot.learning.isEmpty {
                    EmptyHint(text: "暂无学习通事项")
                } else {
                    ForEach(sections) { section in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(section.title)
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(AppTheme.textSecondary)
                                Spacer()
                                Text("\(section.items.count)")
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(AppTheme.textTertiary)
                            }
                            .padding(.horizontal, 2)

                            if section.items.isEmpty {
                                Text(section.emptyText)
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textTertiary)
                                    .padding(.vertical, 2)
                            } else {
                                ForEach(section.items) { item in
                                    itemCard(item)
                                }
                            }
                        }
                    }
                }
            }
            .padding(GeneratedDesignTokens.Space.md)
        }
        .appScreen()
        .refreshable {
            await store.refreshLearning()
        }
    }

    /// 与 Android `LearningPage` 一致：作业/考试/签到三段，前两类按截止时间升序、同学期再按课程名，
    /// 签到把进行中置顶。`kind` 的顺序即页面顺序。
    private var sections: [TaskSection] {
        let items = store.snapshot.learning
        let homework = items.filter { $0.kind == .homework }
            .sorted(by: pendingSort)
        let exams = items.filter { $0.kind == .exam }
            .sorted(by: pendingSort)
        let signIns = items.filter { $0.kind == .signIn }
            .sorted(by: signInSort)
        return [
            TaskSection(kind: .homework, title: "待交作业", emptyText: "暂无需要处理的作业", items: homework),
            TaskSection(kind: .exam, title: "考试", emptyText: "暂无待考或待查看考试", items: exams),
            TaskSection(kind: .signIn, title: "签到", emptyText: "暂无进行中或近期签到", items: signIns)
        ]
    }

    private func pendingSort(_ lhs: LearningTask, _ rhs: LearningTask) -> Bool {
        let left = lhs.dueAt ?? .distantFuture
        let right = rhs.dueAt ?? .distantFuture
        if left != right { return left < right }
        return lhs.course < rhs.course
    }

    private func signInSort(_ lhs: LearningTask, _ rhs: LearningTask) -> Bool {
        if lhs.active != rhs.active { return lhs.active }
        return pendingSort(lhs, rhs)
    }

    private func itemCard(_ item: LearningTask) -> some View {
        SectionCard(
            title: item.course,
            badge: item.kind.rawValue,
            badgeColor: item.active ? AppTheme.accent : AppTheme.textTertiary
        ) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(item.title)
                        .font(.callout.weight(.medium))
                    Text(item.status)
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    if let dueAt = item.dueAt {
                        Text("\(deadlinePrefix(item.kind)) \(Formatters.dateTime.string(from: dueAt))")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(AppTheme.textPrimary)
                        // 与 Android `LearningPage` 的 30 秒刷新对齐，倒计时按分钟级变化即可。
                        TimelineView(.periodic(from: .now, by: 30)) { context in
                            let countdown = Formatters.countdownParts(
                                dueAt,
                                now: context.date,
                                pastLabel: pastLabel(item.kind)
                            )
                            Text(
                                countdown.unit.isEmpty
                                    ? countdown.value
                                    : "剩余 \(countdown.value)\(countdown.unit)"
                            )
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(
                                    dueAt > context.date
                                        ? AppTheme.accent
                                        : AppTheme.textTertiary
                                )
                        }
                    }
                }
                Spacer()
            }
        }
    }

    private func deadlinePrefix(_ kind: LearningKind) -> String {
        switch kind {
        case .homework: "截止"
        case .signIn: "结束"
        case .exam: "开始"
        }
    }

    private func pastLabel(_ kind: LearningKind) -> String {
        switch kind {
        case .homework: "已截止"
        case .signIn: "签到已结束"
        case .exam: "考试已开始"
        }
    }
}
