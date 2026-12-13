import SwiftUI

/// 成绩页与 Android `GradesPage`（AcademicPages.kt:427-604）对齐：
/// 首卡是学生信息 + 累计 GPA + 学期 chips，下面只展示所选学期的成绩卡，
/// 不再额外渲染页面大标题（顶栏已显示「成绩」）。
struct GradesView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedTerm = ""

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                studentCard
                if activeScores.isEmpty {
                    EmptyHint(text: selectedTerm.isEmpty ? "暂无成绩" : "该学期暂无成绩")
                } else {
                    scoresCard
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .appScreen()
        .onAppear {
            if selectedTerm.isEmpty { selectedTerm = defaultTerm }
        }
    }

    private var studentCard: some View {
        SectionCard {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(store.snapshot.student?.name ?? "同学")
                        .font(.system(size: 18, weight: .semibold))
                    if let student = store.snapshot.student {
                        Text(
                            [student.studentNo, student.major, student.adminClass]
                                .filter { !$0.isEmpty }
                                .joined(separator: " · ")
                        )
                        .font(.system(size: 10))
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                Spacer()
                Text(String(format: "累计 GPA %.2f", store.snapshot.gpa))
                    .font(.system(size: 12))
                    .foregroundStyle(AppTheme.accent)
            }

            HStack(spacing: 20) {
                Text(activeTermName == currentSemesterName ? "本学期" : activeTermName)
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.textSecondary)
                Text(String(format: "GPA %.2f", activeGPA))
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.success)
                Text(String(format: "%.1f 学分", activeCredits))
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.textSecondary)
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

    private var scoresCard: some View {
        // 对齐 Android `AcademicPages.kt:543-571`：学期名 14sp semibold + 「x.xx GPA」11sp 主色，
        // 无强调条；行内课程 12sp、学分绩点 9sp 三级色、分数 13sp semibold。
        SectionCard {
            HStack {
                Text(activeTermName.isEmpty ? "成绩" : activeTermName)
                    .font(.system(size: 14, weight: .semibold))
                Spacer()
                Text(String(format: "%.2f GPA", activeGPA))
                    .font(.system(size: 11))
                    .foregroundStyle(AppTheme.accent)
            }
            if activeScores.isEmpty {
                Text("该学期暂无成绩")
                    .font(.system(size: 12))
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                ForEach(activeScores) { score in
                    if score.id != activeScores.first?.id {
                        Divider().overlay(AppTheme.divider)
                    }
                    HStack(alignment: .center) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(score.course)
                                .font(.system(size: 12))
                                .lineLimit(2)
                            Text(
                                String(
                                    format: "%.1f 学分 · 绩点 %.1f",
                                    score.credit,
                                    score.gradePoint
                                )
                            )
                            .font(.system(size: 9))
                            .foregroundStyle(AppTheme.textTertiary)
                        }
                        Spacer()
                        Text(score.grade.isEmpty ? "未出分" : score.grade)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(score.evaluated ? AppTheme.textPrimary : AppTheme.warning)
                    }
                    .padding(.vertical, 5)
                }
            }
        }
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
