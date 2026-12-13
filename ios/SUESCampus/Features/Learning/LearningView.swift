import SwiftUI

/// 学习通页：对应 Android `MainActivity.kt:2454-2821` 的 `LearningPage`。
/// 头部状态卡 + 三段（待交作业/考试/签到），每段是同一张卡：16sp 标题 + 计数 + 行内小圆点。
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
                PageIntroCard(
                    // Android `MainActivity.kt:2454-2540`：已登录显示学习通姓名，否则固定「学习通」。
                    title: store.learningLoggedIn && !store.learningDisplayName.isEmpty
                        ? store.learningDisplayName
                        : "学习通",
                    status: store.learningStatusIsError && !store.learningStatus.isEmpty
                        ? store.learningStatus
                        : (store.learningLoggedIn ? "独立网页会话已连接" : "尚未登录学习通"),
                    statusColor: store.learningLoggedIn && !store.learningStatusIsError
                        ? AppTheme.success : AppTheme.warning,
                    detail: "独立会话，不保存密码；下拉刷新。",
                    footnote: store.learningUpdatedAt.map {
                        "更新于 \(Formatters.dateTime.string(from: $0))"
                    }
                ) {
                    // Android `MainActivity.kt:2454-2540`：只有完全没有快照时才显示整行登录按钮。
                    if store.snapshot.learning.isEmpty && store.learningUpdatedAt == nil {
                        Button {
                            store.navigate(.account)
                        } label: {
                            Text("前往账户页登录")
                                .font(.system(size: 14))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                        }
                        .buttonStyle(.plain)
                        .foregroundStyle(AppTheme.onAccent)
                        .background(AppTheme.accent, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                    }
                }

                ForEach(sections) { section in
                    sectionCard(section)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .refreshable {
            await store.refreshLearning()
        }
    }

    /// 对齐 Android `LearningSection`：一张卡里放段标题、计数和全部行。
    private func sectionCard(_ section: TaskSection) -> some View {
        SectionCard {
            HStack {
                Text(section.title)
                    .font(.system(size: 20, weight: .semibold))
                Spacer()
                if !section.items.isEmpty {
                    Text("\(section.items.count) 项")
                        .font(.system(size: 12))
                        .foregroundStyle(AppTheme.accent)
                }
            }
            if section.items.isEmpty {
                Text(section.emptyText)
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.textTertiary)
            } else {
                ForEach(Array(section.items.enumerated()), id: \.element.id) { index, item in
                    if index > 0 {
                        Divider().overlay(AppTheme.divider)
                    }
                    itemRow(item)
                }
            }
        }
    }

    /// 对齐 Android `LearningSection` 行：7pt 圆点 + 13sp 标题 + 10sp 课程/状态 + 10sp 截止时间与倒计时。
    private func itemRow(_ item: LearningTask) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Circle()
                .fill(dotColor(item))
                .frame(width: 7, height: 7)
                .padding(.top, 4)
            VStack(alignment: .leading, spacing: 2) {
                Text(item.title.isEmpty ? item.kind.rawValue : item.title)
                    .font(.system(size: 13))
                Text(
                    [item.course, item.status]
                        .filter { !$0.isEmpty }
                        .joined(separator: " · ")
                )
                .font(.system(size: 10))
                .foregroundStyle(item.active ? AppTheme.success : AppTheme.textSecondary)
                if let dueAt = item.dueAt {
                    Text("\(deadlinePrefix(item.kind)) \(Formatters.dateTime.string(from: dueAt))")
                        .font(.system(size: 10, weight: .medium))
                        .foregroundStyle(AppTheme.textPrimary)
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
                        .font(.system(size: 10, weight: .medium))
                        .foregroundStyle(dueAt > context.date ? AppTheme.accent : AppTheme.textTertiary)
                    }
                }
            }
            Spacer(minLength: 0)
        }
    }

    private func dotColor(_ item: LearningTask) -> Color {
        if item.active && item.kind == .signIn { return AppTheme.textSecondary }
        if item.active { return AppTheme.accent }
        return AppTheme.textTertiary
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
