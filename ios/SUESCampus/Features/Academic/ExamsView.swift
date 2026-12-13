import SwiftUI

struct ExamsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var showFinished = false

    var body: some View {
        ScrollView {
            VStack(spacing: 10) {
                // 与 Android `AcademicPages.kt:654-669` 一致：先状态切换，再汇总行，不渲染页面大标题。
                if !allExams.isEmpty {
                    HStack(spacing: 8) {
                        filterChip(title: "待考 \(pending.count)", selected: !showFinished) {
                            showFinished = false
                        }
                        filterChip(title: "已完成 \(finished.count)", selected: showFinished) {
                            showFinished = true
                        }
                        Spacer()
                    }
                    Text(
                        showFinished
                            ? "共 \(visible.count) 场已结束"
                            : "共 \(visible.count) 场待考 · 全部 \(allExams.count) 场"
                    )
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)

                    if visible.isEmpty {
                        // Android `AcademicPages.kt:675-718` 的三套空态文案。
                        emptyCard(
                            title: showFinished ? "暂无已完成考试" : "待考考试已全部结束",
                            detail: showFinished
                                ? "切回「待考」可以查看后续安排。"
                                : "可切换到「已完成」查看历史考试。"
                        )
                    }
                    ForEach(visible) { exam in
                        examCard(exam)
                    }
                } else {
                    emptyCard(title: "暂无待考安排", detail: "下拉页面可单独刷新考试安排。")
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
    }

    /// Android `ExamFilterRow`：11sp 胶囊、选中主色底、未选 SurfaceVariant 底。
    private func filterChip(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 11, weight: selected ? .semibold : .regular))
                .foregroundStyle(selected ? AppTheme.onAccent : AppTheme.textSecondary)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(
                    selected ? AppTheme.accent : AppTheme.surfaceRaised,
                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                )
        }
        .buttonStyle(.plain)
    }

    /// 对齐 Android `AcademicPages.kt:692-718`：课程 16sp semibold、类型 10sp、时间 12sp 主色、地点 10sp。
    private func examCard(_ exam: ExamEntry) -> some View {
        // 同一帧内只取一次 now，避免展示状态与分组过滤跨开考时刻不一致。
        let now = Date()
        return SectionCard {
            Text(exam.course.isEmpty ? "未命名考试" : exam.course)
                .font(.system(size: 16, weight: .semibold))
            Text(exam.type.isEmpty ? (exam.startAt < now ? "已结束" : "待考") : exam.type)
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textSecondary)
            Text(Formatters.dateTime.string(from: exam.startAt))
                .font(.system(size: 12))
                .foregroundStyle(AppTheme.accent)
            Text(exam.location)
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// 对齐 Android `CardBlock`：18sp 标题 + 12sp 说明；无数据时单独成卡。
    private func emptyCard(title: String, detail: String) -> some View {
        SectionCard {
            Text(title)
                .font(.system(size: 18, weight: .semibold))
            Text(detail)
                .font(.system(size: 12))
                .foregroundStyle(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var allExams: [ExamEntry] {
        store.snapshot.exams
    }

    /// 默认只看待考，已结束的折叠起来，避免历史考试把近期安排压在下面。
    private var pending: [ExamEntry] {
        let now = Date()
        return allExams
            .filter { $0.startAt >= now }
            .sorted { $0.startAt < $1.startAt }
    }

    /// 与 Android `AcademicPages.kt:614` 一致：已结束也按开始时间升序。
    private var finished: [ExamEntry] {
        let now = Date()
        return allExams
            .filter { $0.startAt < now }
            .sorted { $0.startAt < $1.startAt }
    }

    private var visible: [ExamEntry] {
        showFinished ? finished : pending
    }
}
