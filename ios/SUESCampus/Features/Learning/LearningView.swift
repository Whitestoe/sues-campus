import SwiftUI

struct LearningView: View {
    @EnvironmentObject private var store: AppStore

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(spacing: 12) {
                    PageHeader(title: "学习通事项", subtitle: "作业、考试和签到 · 独立网页会话")
                    ForEach(sortedItems) { item in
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
                                Spacer()
                            }
                        }
                    }
                    if store.snapshot.learning.isEmpty {
                        EmptyHint(text: "暂无学习通事项")
                    }
                }
                .padding(16)
            }
            .appScreen()
        }
        .refreshable {
            await store.refreshLearning()
        }
    }

    private var sortedItems: [LearningTask] {
        store.snapshot.learning.sorted {
            ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture)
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
