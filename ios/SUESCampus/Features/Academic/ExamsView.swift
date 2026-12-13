import SwiftUI

struct ExamsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showFinished = false

    var body: some View {
        ScrollView {
            VStack(spacing: 10) {
                // 与 Android `AcademicPages.kt:654-669` 一致：先状态切换，再汇总行，不渲染页面大标题。
                Picker("考试状态", selection: $showFinished) {
                    Text("待考 \(pending.count)").tag(false)
                    Text("已完成 \(finished.count)").tag(true)
                }
                .pickerStyle(.segmented)

                Text(
                    showFinished
                        ? "共 \(visible.count) 场已结束"
                        : "共 \(visible.count) 场待考 · 全部 \(allExams.count) 场"
                )
                .font(.system(size: 11))
                .foregroundStyle(AppTheme.textSecondary)
                .frame(maxWidth: .infinity, alignment: .leading)

                ForEach(visible) { exam in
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
                if visible.isEmpty {
                    EmptyHint(text: showFinished ? "暂无已结束的考试" : "暂无待考安排")
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
    }

    private var allExams: [ExamEntry] {
        store.snapshot.exams
    }

    /// 默认只看待考，已结束的折叠起来，避免历史考试把近期安排压在下面。
    private var pending: [ExamEntry] {
        allExams
            .filter { $0.startAt >= Date() }
            .sorted { $0.startAt < $1.startAt }
    }

    /// 与 Android `AcademicPages.kt:614` 一致：已结束也按开始时间升序。
    private var finished: [ExamEntry] {
        allExams
            .filter { $0.startAt < Date() }
            .sorted { $0.startAt < $1.startAt }
    }

    private var visible: [ExamEntry] {
        showFinished ? finished : pending
    }
}
