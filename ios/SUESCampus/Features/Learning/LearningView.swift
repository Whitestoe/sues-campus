import SwiftUI

struct LearningView: View {
    @EnvironmentObject private var store: AppStore

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageHeader(title: "学习通事项", subtitle: "作业、考试和签到 · 独立网页会话")
                ForEach(store.snapshot.learning.sorted { ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture) }) { item in
                    SectionCard(
                        title: item.course,
                        badge: item.kind.rawValue,
                        badgeColor: item.active ? AppTheme.accent : AppTheme.textTertiary
                    ) {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(item.title)
                                    .font(.callout.weight(.medium))
                                Text(item.status)
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            Spacer()
                            if let dueAt = item.dueAt {
                                Text(Formatters.relative(dueAt))
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(item.active ? AppTheme.gold : AppTheme.textTertiary)
                            }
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
        .refreshable {
            await store.refreshLearning()
        }
    }
}
