import SwiftUI

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @State private var scope: CourseScheduleScope = .currentWeek
    @State private var selectedBlock: CourseTimetableBlock?

    private let periods = [
        "08:15", "08:55", "09:55", "10:35", "11:15",
        "13:20", "14:00", "15:00", "15:40", "16:20",
        "18:00", "18:40"
    ]

    private var currentWeek: Int {
        store.snapshot.currentWeek
    }

    private var semesterCourses: [CourseEntry] {
        store.snapshot.courses
    }

    private var currentWeekCourses: [CourseEntry] {
        CourseTimetableLayout.coursesForWeek(semesterCourses, week: currentWeek)
    }

    private var visibleCourses: [CourseEntry] {
        scope == .wholeSemester ? semesterCourses : currentWeekCourses
    }

    private var blocks: [CourseTimetableBlock] {
        CourseTimetableLayout.blocks(for: visibleCourses)
    }

    var body: some View {
        VStack(spacing: 0) {
            scheduleHeader
            ScrollView([.horizontal, .vertical]) {
                if visibleCourses.isEmpty {
                    EmptyHint(text: scope == .wholeSemester ? "本学期没有课程" : "本周没有课程")
                        .padding(24)
                } else {
                    VStack(spacing: 1) {
                        weekdayHeader
                        ForEach(Array(periods.enumerated()), id: \.offset) { index, time in
                            HStack(spacing: 1) {
                                VStack(spacing: 1) {
                                    Text("\(index + 1)")
                                        .font(.caption2.weight(.semibold))
                                    Text(time)
                                        .font(.system(size: 8))
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                                .frame(width: 46, height: 58)
                                .background(AppTheme.surface)

                                ForEach(1...7, id: \.self) { weekday in
                                    cell(weekday: weekday, period: index + 1)
                                        .frame(width: 78, height: 58)
                                }
                            }
                        }
                    }
                    .padding(12)
                }
            }
        }
        .appScreen()
        .navigationTitle("课程表")
        .sheet(item: $selectedBlock) { block in
            ScheduleBlockDetailView(block: block)
                .environmentObject(store)
                .presentationDetents([.medium, .large])
        }
    }

    private var scheduleHeader: some View {
        VStack(alignment: .leading, spacing: 8) {
            Picker("课表范围", selection: $scope) {
                ForEach(CourseScheduleScope.allCases) { item in
                    Text(item.title).tag(item)
                }
            }
            .pickerStyle(.segmented)

            HStack {
                Text(summaryText)
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                Spacer()
                if !visibleCourses.isEmpty {
                    Text("\(distinctCourseCount) 门")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(AppTheme.accent)
                }
            }

            Text(hintText)
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(AppTheme.backgroundTop.opacity(0.94))
        .overlay(alignment: .bottom) {
            Rectangle().fill(AppTheme.divider).frame(height: 1)
        }
    }

    private var weekdayHeader: some View {
        HStack(spacing: 1) {
            Text("节次")
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)
                .frame(width: 46, height: 38)
                .background(AppTheme.surface)
            ForEach(
                Array(["一", "二", "三", "四", "五", "六", "日"].enumerated()),
                id: \.offset
            ) { index, day in
                VStack(spacing: 1) {
                    Text("周\(day)")
                        .font(.caption2.weight(.semibold))
                    Text(dateLabel(weekday: index + 1))
                        .font(.system(size: 8))
                        .foregroundStyle(AppTheme.textTertiary)
                }
                .frame(width: 78, height: 38)
                .background(
                    index + 1 == currentWeekday
                        ? AppTheme.accent.opacity(0.15)
                        : AppTheme.surface
                )
            }
        }
    }

    @ViewBuilder
    private func cell(weekday: Int, period: Int) -> some View {
        let starting = blocks.first {
            $0.weekday == weekday && $0.startPeriod == period
        }
        let covered = blocks.contains {
            $0.weekday == weekday && period > $0.startPeriod && period <= $0.endPeriod
        }

        if let block = starting {
            let entries = block.entries
            let overlapping = entries.count > 1
            VStack(alignment: .leading, spacing: 2) {
                Text(overlapping ? "\(entries.count) 门重叠" : entries.first?.name ?? "课程")
                    .font(.system(size: 10, weight: .semibold))
                    .lineLimit(2)
                if overlapping {
                    Text(entries.map(\.name).joined(separator: " / "))
                        .font(.system(size: 7))
                        .foregroundStyle(AppTheme.warning)
                        .lineLimit(1)
                } else if let first = entries.first {
                    Text(first.room)
                        .font(.system(size: 8))
                        .foregroundStyle(AppTheme.accent)
                        .lineLimit(1)
                }
            }
            .foregroundStyle(AppTheme.textPrimary)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(6)
            .background(
                (overlapping ? AppTheme.warning : AppTheme.accent).opacity(0.16)
            )
            .contentShape(Rectangle())
            .onTapGesture {
                selectedBlock = block
            }
            .accessibilityLabel(
                overlapping
                    ? "同一时段 \(entries.count) 门课程，点击查看"
                    : entries.first?.name ?? "课程"
            )
        } else if covered {
            AppTheme.accent.opacity(0.08)
        } else {
            AppTheme.surface.opacity(0.55)
        }
    }

    private var summaryText: String {
        if scope == .wholeSemester {
            return "全学期课程"
        }
        if currentWeek <= 0 {
            return "周次未确定，暂显示全部课程"
        }
        return "第 \(currentWeek) 周课程"
    }

    private var hintText: String {
        if scope == .wholeSemester {
            return "重叠时段已合并为一格；点击查看全部课程、周次和教室。"
        }
        return "默认仅显示本周；同一时段冲突会合并显示。"
    }

    private var distinctCourseCount: Int {
        Set(visibleCourses.map(\.name)).count
    }

    private var mondayOfCurrentWeek: Date {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let weekday = calendar.component(.weekday, from: today)
        let offset = weekday == 1 ? -6 : 2 - weekday
        return calendar.date(byAdding: .day, value: offset, to: today) ?? today
    }

    private var currentWeekday: Int {
        let weekday = Calendar.current.component(.weekday, from: Date())
        return weekday == 1 ? 7 : weekday - 1
    }

    private func dateLabel(weekday: Int) -> String {
        let date = Calendar.current.date(
            byAdding: .day,
            value: weekday - 1,
            to: mondayOfCurrentWeek
        ) ?? Date()
        let formatter = DateFormatter()
        formatter.dateFormat = "M/d"
        return formatter.string(from: date)
    }
}

private struct ScheduleBlockDetailView: View {
    @Environment(\.dismiss) private var dismiss
    let block: CourseTimetableBlock

    private var entries: [CourseEntry] {
        block.entries.sorted {
            if $0.startPeriod != $1.startPeriod {
                return $0.startPeriod < $1.startPeriod
            }
            return $0.name < $1.name
        }
    }

    var body: some View {
        NavigationStack {
            List {
                if entries.count > 1 {
                    Section {
                        Text("这些课程在课表图中共用同一时间范围；周次可能不同。")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                ForEach(entries) { entry in
                    Section {
                        LabeledContent("教师", value: entry.teacher.ifBlank("未提供"))
                        LabeledContent("教室", value: entry.room.ifBlank("未提供"))
                        LabeledContent("节次", value: "\(entry.startPeriod)-\(entry.endPeriod)")
                        LabeledContent("周次", value: entry.weeks.ifBlank("未提供"))
                        LabeledContent("时间", value: "\(entry.startTime)-\(entry.endTime)")
                    } header: {
                        Text(entry.name)
                    }
                }
            }
            .appScreen(standalone: true)
            .navigationTitle(entries.count > 1 ? "同一时段课程" : entries.first?.name ?? "课程")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
        }
    }
}

private extension String {
    func ifBlank(_ fallback: String) -> String {
        trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? fallback : self
    }
}
