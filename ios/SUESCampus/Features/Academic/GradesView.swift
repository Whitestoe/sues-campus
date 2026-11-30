import SwiftUI

struct GradesView: View {
    @EnvironmentObject private var store: AppStore
    @State private var expandedSemester: String?

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                PageHeader(
                    title: "本学期成绩",
                    subtitle: "GPA \(String(format: "%.3f", store.snapshot.gpa)) · \(String(format: "%.1f", store.snapshot.evaluatedCredits)) 学分"
                )
                ForEach(Array(scoreGroups.keys.sorted(by: >)), id: \.self) { semester in
                    SectionCard(
                        title: semester,
                        badge: semester == store.snapshot.scores.first?.semester ? "本学期" : nil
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
                                Text(score.grade)
                                    .font(.title3.weight(.bold))
                                    .foregroundStyle(score.evaluated ? AppTheme.accent : AppTheme.gold)
                            }
                            if score.id != scoreGroups[semester]?.last?.id {
                                Divider().overlay(AppTheme.divider)
                            }
                        }
                    }
                }
                if store.snapshot.scores.isEmpty {
                    EmptyHint(text: "暂无成绩")
                }
            }
            .padding(16)
        }
        .appScreen()
    }

    private var scoreGroups: [String: [ScoreEntry]] {
        Dictionary(grouping: store.snapshot.scores, by: \.semester)
    }
}
