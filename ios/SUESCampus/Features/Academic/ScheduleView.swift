import SwiftUI

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var scope: CourseScheduleScope = .currentWeek
    @State private var selectedCourse: CourseEntry?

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
        .sheet(item: $selectedCourse) { course in
            ScheduleCourseDetailView(course: course)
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
            if overlapping {
                TimelineView(.periodic(from: .now, by: RotationMotion.interval)) { context in
                    let tick = Int(
                        context.date.timeIntervalSince1970 / RotationMotion.interval
                    )
                    let index = (tick + block.weekday * 7 + block.startPeriod) % entries.count
                    ZStack {
                        courseCell(
                            entry: entries[index],
                            position: "\(index + 1)/\(entries.count)"
                        )
                        .id(entries[index].id)
                        .transition(RotationMotion.transition(reduceMotion: reduceMotion))
                    }
                    .animation(
                        reduceMotion
                            ? nil
                            : .timingCurve(0.2, 0, 0, 1, duration: RotationMotion.duration),
                        value: index
                    )
                }
            } else if let entry = entries.first {
                courseCell(entry: entry, position: nil)
            }
        } else if covered {
            AppTheme.accent.opacity(0.08)
        } else {
            AppTheme.surface.opacity(0.55)
        }
    }

    private func courseCell(entry: CourseEntry, position: String?) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(alignment: .top, spacing: 2) {
                Text(entry.name)
                    .font(.system(size: 10, weight: .semibold))
                    .lineLimit(2)
                Spacer(minLength: 0)
                if let position {
                    Text(position)
                        .font(.system(size: 7, weight: .semibold))
                        .foregroundStyle(AppTheme.warning)
                }
            }
            Text(entry.room)
                .font(.system(size: 8))
                .foregroundStyle(AppTheme.accent)
                .lineLimit(1)
        }
        .foregroundStyle(AppTheme.textPrimary)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .padding(6)
        .background(AppTheme.surface)
        .overlay {
            RoundedRectangle(cornerRadius: 8)
                .fill(AppTheme.accent.opacity(0.12))
        }
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay {
            RoundedRectangle(cornerRadius: 8)
                .stroke(AppTheme.accent.opacity(0.72), lineWidth: 1)
        }
        .contentShape(Rectangle())
        .onTapGesture {
            selectedCourse = entry
        }
        .accessibilityLabel(
            position == nil ? entry.name : "\(entry.name)，重叠课程 \(position ?? "")"
        )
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
            return "重叠课程每 4 秒轮换；点击当前课程查看周次、教室和教师。"
        }
        return "默认仅显示本周；重叠课程每 4 秒轮换。"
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

private struct ScheduleCourseDetailView: View {
    @Environment(\.dismiss) private var dismiss
    let course: CourseEntry

    var body: some View {
        NavigationStack {
            List {
                Section(course.name) {
                    LabeledContent(
                        "课程代码",
                        value: course.courseCode?.ifBlank("未提供") ?? "未提供"
                    )
                    LabeledContent("教师", value: course.teacher.ifBlank("未提供"))
                    LabeledContent("教室", value: course.room.ifBlank("未提供"))
                    LabeledContent("节次", value: "\(course.startPeriod)-\(course.endPeriod)")
                    LabeledContent("周次", value: course.weeks.ifBlank("未提供"))
                    LabeledContent("时间", value: "\(course.startTime)-\(course.endTime)")
                }
            }
            .appScreen(standalone: true)
            .navigationTitle(course.name)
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
