import SwiftUI

struct ExamsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showFinished = false
    @State private var selectedTermId = ""

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                PageHeader(
                    title: "考试安排",
                    subtitle: activeHistoryTerm.map { "\($0.name) · 历史考试" }
                        ?? "开始前 2 小时本地提醒"
                )

                if !historyTerms.isEmpty {
                    Picker("学期", selection: $selectedTermId) {
                        Text("当前学期").tag("")
                        ForEach(historyTerms) { term in
                            Text(term.name).tag(term.id)
                        }
                    }
                    .pickerStyle(.menu)
                }

                if !pending.isEmpty {
                    // 与 Android `AcademicPages.kt:662-669` 的「共 N 场待考」汇总行对齐。
                    Text("共 \(pending.count) 场待考")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 2)
                }

                Picker("考试状态", selection: $showFinished) {
                    Text("待考 \(pending.count)").tag(false)
                    Text("已完成 \(finished.count)").tag(true)
                }
                .pickerStyle(.segmented)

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
            .padding(16)
        }
        .appScreen()
    }

    private var historyTerms: [AcademicTermSnapshot] {
        store.academicHistory.sorted { $0.startDate > $1.startDate }
    }

    private var activeHistoryTerm: AcademicTermSnapshot? {
        guard !selectedTermId.isEmpty else { return nil }
        return store.academicHistory.first { $0.id == selectedTermId }
    }

    private var allExams: [ExamEntry] {
        activeHistoryTerm?.exams ?? store.snapshot.exams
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
