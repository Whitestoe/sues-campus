import SwiftUI

struct ExamsView: View {
    @EnvironmentObject private var store: AppStore

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageHeader(title: "考试安排", subtitle: "已经开始前 2 小时本地提醒")
                ForEach(store.snapshot.exams.sorted { $0.startAt < $1.startAt }) { exam in
                    SectionCard(
                        title: exam.course,
                        badge: exam.startAt < Date() ? "已结束" : Formatters.relative(exam.startAt),
                        badgeColor: exam.startAt < Date() ? AppTheme.textTertiary : AppTheme.gold
                    ) {
                        HStack {
                            Label(exam.type, systemImage: "doc.text")
                            Spacer()
                            Label(exam.location, systemImage: "mappin.and.ellipse")
                        }
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                        Text(Formatters.dateTime.string(from: exam.startAt))
                            .font(.title3.weight(.semibold))
                    }
                }
                if store.snapshot.exams.isEmpty {
                    EmptyHint(text: "暂无考试安排")
                }
            }
            .padding(16)
        }
        .appScreen()
    }
}
