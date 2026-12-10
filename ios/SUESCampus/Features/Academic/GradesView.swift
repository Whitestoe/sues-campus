import SwiftUI

struct GradesView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.colorScheme) private var colorScheme
    @State private var selectedTermId = ""

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                PageHeader(title: "成绩", subtitle: subtitleText)

                // 与 Android 成绩页学生信息卡一致：姓名 + 学号 · 专业 · 班级。
                if let student = store.snapshot.student, !student.name.isEmpty {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(student.name)
                            .font(.headline)
                        Text(
                            [student.studentNo, student.major, student.adminClass]
                                .filter { !$0.isEmpty }
                                .joined(separator: " · ")
                        )
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(GeneratedDesignTokens.Space.sm)
                    .background(
                        RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.md, style: .continuous)
                            .fill(colorScheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.04))
                    )
                }

                if termOptions.count > 1 {
                    Picker("学期", selection: $selectedTermId) {
                        Text("全部学期").tag("")
                        ForEach(termOptions, id: \.self) { term in
                            Text(term).tag(term)
                        }
                    }
                    .pickerStyle(.menu)
                }

                ForEach(visibleSemesters, id: \.self) { semester in
                    SectionCard(
                        title: semester,
                        badge: semester == store.snapshot.semester ? "本学期" : nil
                    ) {
                        ForEach(scoreGroups[semester, default: []]) { score in
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(score.course)
                                        .font(.callout.weight(.medium))
                                    Text("\(String(format: "%.1f", score.credit)) 学分 · 绩点 \(String(format: "%.1f", score.gradePoint))")
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                                Spacer()
                                Text(score.grade.isEmpty ? "未出分" : score.grade)
                                    .font(.title3.weight(.bold))
                                    .foregroundStyle(score.evaluated ? AppTheme.accent : AppTheme.warning)
                            }
                            if score.id != scoreGroups[semester]?.last?.id {
                                Divider().overlay(AppTheme.divider)
                            }
                        }
                        if let gpa = semesterGPA[semester] {
                            Divider().overlay(AppTheme.divider)
                            HStack {
                                Text("学期 GPA")
                                Spacer()
                                Text(String(format: "%.2f", gpa))
                            }
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    }
                }
                if store.snapshot.scores.isEmpty {
                    EmptyHint(text: "暂无成绩")
                } else if visibleSemesters.isEmpty {
                    EmptyHint(text: "该学期暂无成绩")
                }
            }
            .padding(GeneratedDesignTokens.Space.md)
        }
        .appScreen()
        .onAppear {
            // 与 Android `AcademicPages.kt:443-459` 一致：默认只看当前学期，
            // 想合并查看历史时再手动切到「全部学期」。
            if selectedTermId.isEmpty, semesters.contains(store.snapshot.semester) {
                selectedTermId = store.snapshot.semester
            }
        }
    }

    /// 学期按新到旧排列；GPA 徽标只挂在“当前学期”上，不再用数组第一条猜。
    private var semesters: [String] {
        scoreGroups.keys.sorted(by: >)
    }

    private var termOptions: [String] {
        Array(Set(semesters + store.academicHistory.map(\.name))).sorted(by: >)
    }

    private var visibleSemesters: [String] {
        guard !selectedTermId.isEmpty else { return semesters }
        return semesters.filter { $0 == selectedTermId }
    }

    private var subtitleText: String {
        if !selectedTermId.isEmpty {
            guard let gpa = semesterGPA[selectedTermId] else {
                return selectedTermId
            }
            let credits = (scoreGroups[selectedTermId] ?? [])
                .filter(\.evaluated)
                .reduce(0) { $0 + $1.credit }
            return "\(selectedTermId) · GPA \(String(format: "%.2f", gpa)) · \(String(format: "%.1f", credits)) 学分"
        }
        return "累计 GPA \(String(format: "%.2f", store.snapshot.gpa)) · \(String(format: "%.1f", store.snapshot.evaluatedCredits)) 学分"
    }

    private var scoreGroups: [String: [ScoreEntry]] {
        Dictionary(grouping: store.snapshot.scores, by: \.semester)
    }

    private var semesterGPA: [String: Double] {
        var result: [String: Double] = [:]
        for (semester, scores) in scoreGroups {
            let evaluated = scores.filter(\.evaluated)
            let credits = evaluated.reduce(0) { $0 + $1.credit }
            guard credits > 0 else { continue }
            let weighted = evaluated.reduce(0) { $0 + $1.gradePoint * $1.credit }
            result[semester] = weighted / credits
        }
        return result
    }
}
