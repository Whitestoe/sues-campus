import SwiftUI

/// 考试筛选行布局策略：辅助功能字号下两个胶囊筛选项纵向排列，
/// 避免横向并排时标题在胶囊底内被挤成多行。
enum ExamsFilterLayoutPolicy {
    static func stacksFilterRow(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

struct ExamsView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var showFinished = false
    @State private var showSync = false

    var body: some View {
        ScrollView {
            VStack(spacing: 10) {
                // 与 Android `AcademicPages.kt:654-669` 一致：先状态切换，再汇总行，不渲染页面大标题。
                if !allExams.isEmpty {
                    if ExamsFilterLayoutPolicy.stacksFilterRow(for: dynamicTypeSize) {
                        VStack(alignment: .leading, spacing: 8) {
                            filterChip(title: L10n.format("待考 %lld", pending.count), selected: !showFinished) {
                                showFinished = false
                            }
                            filterChip(title: L10n.format("已完成 %lld", finished.count), selected: showFinished) {
                                showFinished = true
                            }
                        }
                    } else {
                        HStack(spacing: 8) {
                            filterChip(title: L10n.format("待考 %lld", pending.count), selected: !showFinished) {
                                showFinished = false
                            }
                            filterChip(title: L10n.format("已完成 %lld", finished.count), selected: showFinished) {
                                showFinished = true
                            }
                            Spacer()
                        }
                    }
                    Text(
                        showFinished
                            ? L10n.format("共 %lld 场已结束", visible.count)
                            : L10n.format("共 %lld 场待考 · 全部 %lld 场", visible.count, allExams.count)
                    )
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)

                    if visible.isEmpty {
                        // Android `AcademicPages.kt:675-718` 的三套空态文案。
                        emptyCard(
                            title: showFinished ? L10n.text("暂无已完成考试") : L10n.text("待考考试已全部结束"),
                            detail: showFinished
                                ? L10n.text("切回「待考」可以查看后续安排。")
                                : L10n.text("可切换到「已完成」查看历史考试。")
                        )
                    }
                    ForEach(visible) { exam in
                        examCard(exam)
                    }
                } else {
                    emptyCard(
                        title: L10n.text("暂无待考安排"),
                        detail: L10n.text("下拉页面可重新读取教务信息（包含课表、成绩与考试）。")
                    )
                }
            }
            .padding(.horizontal, 14)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .refreshable {
            showSync = true
        }
        .sheet(isPresented: $showSync) {
            AcademicSyncView(autoStart: true)
        }
    }

    /// Android `ExamFilterRow`：11sp 胶囊、选中主色底、未选 SurfaceVariant 底。
    private func filterChip(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.app(12, weight: selected ? .semibold : .regular))
                .foregroundStyle(selected ? AppTheme.onAccent : AppTheme.textSecondary)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .frame(minHeight: DesignTokens.Touch.minTarget)
                .contentShape(Rectangle())
                .background(
                    selected ? AppTheme.accent : AppTheme.surfaceRaised,
                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                )
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    /// 对齐 Android `AcademicPages.kt:692-718`：课程 16sp semibold、类型 10sp、时间 12sp 主色、地点 10sp。
    private func examCard(_ exam: ExamEntry) -> some View {
        // 同一帧内只取一次 now，避免展示状态与分组过滤跨开考时刻不一致。
        let now = Date()
        return SectionCard(variant: .standard) {
            Text(exam.course.isEmpty ? L10n.text("未命名考试") : exam.course)
                .font(.app(16, weight: .semibold))
            Text(exam.type.isEmpty ? (exam.startAt < now ? L10n.text("已结束") : L10n.text("待考")) : exam.type)
                .font(.app(12))
                .foregroundStyle(AppTheme.textSecondary)
            Text(Formatters.dateTime.string(from: exam.startAt))
                .font(.app(12))
                .foregroundStyle(AppTheme.accent)
            Text(exam.location)
                .font(.app(12))
                .foregroundStyle(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// 空态：描边容器 + 图标/标题/说明的统一 EmptyHint，不再用大卡片里一行灰字。
    private func emptyCard(title: String, detail: String) -> some View {
        SectionCard(variant: .outlined) {
            EmptyHint(icon: "calendar", title: title, detail: detail)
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
