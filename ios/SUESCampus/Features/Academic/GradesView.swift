import SwiftUI

/// 成绩页摘要行布局策略：辅助功能字号下把学生信息、学期统计与成绩卡头
/// 改为纵向排列，不再把右侧的 GPA/学分标签挤在姓名或学期名旁边。
enum GradesLayoutPolicy {
    static func stacksSummaryRows(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

/// 成绩页与 Android `GradesPage`（AcademicPages.kt:427-604）对齐：
/// 首卡是学生信息 + 累计 GPA + 学期 chips，下面只展示所选学期的成绩卡，
/// 不再额外渲染页面大标题（顶栏已显示「成绩」）。
struct GradesView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var selectedTerm = ""
    @State private var showSync = false

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                if store.snapshot.scores.isEmpty && store.academicHistory.isEmpty {
                    // Android `AcademicPages.kt:449-470`：完全无成绩缓存时只显示整卡提示。
                    SectionCard(variant: .outlined) {
                        EmptyHint(
                            icon: "chart.bar",
                            title: L10n.text("还没有成绩缓存"),
                            detail: L10n.text("下拉页面可重新读取教务信息（包含课表、成绩与考试）。")
                        )
                    }
                } else {
                    studentCard
                    scoresCard
                }
            }
            .padding(.horizontal, 16)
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
        .onAppear {
            if selectedTerm.isEmpty { selectedTerm = defaultTerm }
        }
    }

    private var studentCard: some View {
        let stacks = GradesLayoutPolicy.stacksSummaryRows(for: dynamicTypeSize)
        return SectionCard(variant: .tonal) {
            if stacks {
                VStack(alignment: .leading, spacing: 4) {
                    studentIdentity
                    cumulativeGPALabel
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack(alignment: .firstTextBaseline) {
                    studentIdentity
                    Spacer()
                    cumulativeGPALabel
                }
            }

            if stacks {
                VStack(alignment: .leading, spacing: 4) {
                    termKindLabel
                    activeGPALabel
                    activeCreditsLabel
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack(spacing: 20) {
                    termKindLabel
                    activeGPALabel
                    activeCreditsLabel
                }
            }

            if termNames.count > 1 {
                TermChipRow(
                    terms: termNames.map { name in
                        TermChipRow.Term(
                            id: name,
                            name: name,
                            isCurrent: name == currentSemesterName
                        )
                    },
                    activeId: selectedTerm
                ) { id in
                    selectedTerm = id
                }
            }
        }
    }

    private var studentIdentity: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(store.snapshot.student?.name ?? L10n.text("同学"))
                .font(.app(24, weight: .semibold))
                .fixedSize(horizontal: false, vertical: true)
            if let student = store.snapshot.student {
                Text(
                    [student.studentNo, student.major, student.adminClass]
                        .filter { !$0.isEmpty }
                        .joined(separator: " · ")
                )
                .font(.app(12))
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private var cumulativeGPALabel: some View {
        Text(L10n.format("累计 GPA %@", Formatters.gpa(store.snapshot.gpa)))
            .font(.app(12))
            .foregroundStyle(AppTheme.accent)
            .fixedSize(horizontal: false, vertical: true)
    }

    /// Android `str_0629/0630`：当前学期显示「本学期」，历史学期显示「所选学期」。
    private var termKindLabel: some View {
        Text(activeTermName == currentSemesterName ? L10n.text("本学期") : L10n.text("所选学期"))
            .font(.app(12))
            .foregroundStyle(AppTheme.textSecondary)
    }

    private var activeGPALabel: some View {
        Text("GPA \(Formatters.gpa(activeGPA))")
            .font(.app(12))
            .foregroundStyle(AppTheme.success)
    }

    private var activeCreditsLabel: some View {
        Text(L10n.format("已评学分 %@", Formatters.credit(activeCredits)))
            .font(.app(12))
            .foregroundStyle(AppTheme.textSecondary)
    }

    private var scoresCard: some View {
        // 对齐 Android `AcademicPages.kt:543-571`：学期名 14sp semibold + 「x.xxx GPA」11sp 主色，
        // 无强调条；行内课程 12sp、学分绩点 9sp 三级色、分数 13sp semibold；空学期也给一张卡。
        let stacks = GradesLayoutPolicy.stacksSummaryRows(for: dynamicTypeSize)
        return SectionCard(variant: .standard) {
            if stacks {
                VStack(alignment: .leading, spacing: 4) {
                    scoresTermTitle
                    scoresGPALabel
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                HStack {
                    scoresTermTitle
                    Spacer()
                    scoresGPALabel
                }
            }
            if activeScores.isEmpty {
                Text(L10n.format("%@ 暂无成绩", activeTermName))
                    .font(.app(12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                ForEach(activeScores) { score in
                    if score.id != activeScores.first?.id {
                        Divider().overlay(AppTheme.divider)
                    }
                    if stacks {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(score.course)
                                .font(.app(12))
                                .lineLimit(3)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(L10n.format("%@ 学分 · 绩点 %@", Formatters.credit(score.credit), Formatters.gpa(score.gradePoint)))
                                .font(.app(12))
                                .foregroundStyle(AppTheme.textTertiary)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(score.grade.isEmpty ? L10n.text("未出分") : score.grade)
                                .font(.app(13, weight: .semibold))
                                .foregroundStyle(score.evaluated ? AppTheme.textPrimary : AppTheme.warning)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 5)
                    } else {
                        HStack(alignment: .center) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(score.course)
                                    .font(.app(12))
                                    .lineLimit(2)
                                Text(L10n.format("%@ 学分 · 绩点 %@", Formatters.credit(score.credit), Formatters.gpa(score.gradePoint)))
                                    .font(.app(12))
                                    .foregroundStyle(AppTheme.textTertiary)
                            }
                            Spacer()
                            Text(score.grade.isEmpty ? L10n.text("未出分") : score.grade)
                                .font(.app(13, weight: .semibold))
                                .foregroundStyle(score.evaluated ? AppTheme.textPrimary : AppTheme.warning)
                                .fixedSize(horizontal: true, vertical: true)
                        }
                        .padding(.vertical, 5)
                    }
                }
            }
        }
    }

    private var scoresTermTitle: some View {
        Text(activeTermName.isEmpty ? L10n.text("成绩") : activeTermName)
            .font(.app(14, weight: .semibold))
            .fixedSize(horizontal: false, vertical: true)
    }

    private var scoresGPALabel: some View {
        Text("\(Formatters.gpa(activeGPA)) GPA")
            .font(.app(12))
            .foregroundStyle(AppTheme.accent)
            .fixedSize(horizontal: false, vertical: true)
    }

    private var currentSemesterName: String {
        store.snapshot.semester
    }

    private var scoreGroups: [String: [ScoreEntry]] {
        Dictionary(grouping: store.snapshot.scores, by: \.semester)
    }

    private var termNames: [String] {
        Array(Set(scoreGroups.keys).union(store.academicHistory.map(\.name)))
            .sorted(by: >)
    }

    private var defaultTerm: String {
        if termNames.contains(currentSemesterName) { return currentSemesterName }
        return termNames.first ?? ""
    }

    private var activeTermName: String {
        selectedTerm.isEmpty ? defaultTerm : selectedTerm
    }

    private var activeScores: [ScoreEntry] {
        scoreGroups[activeTermName, default: []]
    }

    private var activeGPA: Double {
        let evaluated = activeScores.filter(\.evaluated)
        let credits = evaluated.reduce(0) { $0 + $1.credit }
        guard credits > 0 else { return 0 }
        return evaluated.reduce(0) { $0 + $1.gradePoint * $1.credit } / credits
    }

    private var activeCredits: Double {
        activeScores.filter(\.evaluated).reduce(0) { $0 + $1.credit }
    }
}
