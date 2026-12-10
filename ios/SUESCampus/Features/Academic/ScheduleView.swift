import SwiftUI

/// 课表网格里的微型字号：属于表格排版，不在通用 Typography 令牌里。
private enum TimetableMetrics {
    /// 节次时间、星期日期、课程时间/教室
    static let meta: CGFloat = 8
    /// 节次序号
    static let periodIndex: CGFloat = 10
    /// 冲突课程角标
    static let conflictBadge: CGFloat = 7
}

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @State private var scope: CourseScheduleScope = .currentWeek
    @State private var selectedCourse: CourseEntry?
    @State private var selectedTermId = ""

    private let periods = [
        "08:15", "08:55", "09:55", "10:35", "11:15",
        "13:20", "14:00", "15:00", "15:40", "16:20",
        "18:00", "18:40", "19:35", "20:20", "21:00"
    ]

    private var currentWeek: Int {
        store.snapshot.currentWeek
    }

    private var historyTerms: [AcademicTermSnapshot] {
        store.academicHistory.sorted { $0.startDate > $1.startDate }
    }

    private var activeHistoryTerm: AcademicTermSnapshot? {
        guard !selectedTermId.isEmpty else { return nil }
        return store.academicHistory.first { $0.id == selectedTermId }
    }

    private var isHistoryTerm: Bool {
        activeHistoryTerm != nil
    }

    private var effectiveScope: CourseScheduleScope {
        if isHistoryTerm { return .wholeSemester }
        // 学期开始日不可用且教务没给周次时，本周范围无意义，直接回退整学期。
        if currentWeek <= 0 { return .wholeSemester }
        return scope
    }

    private var semesterCourses: [CourseEntry] {
        activeHistoryTerm?.courses ?? store.snapshot.courses
    }

    private var currentWeekCourses: [CourseEntry] {
        CourseTimetableLayout.coursesForWeek(semesterCourses, week: currentWeek)
    }

    private var visibleCourses: [CourseEntry] {
        effectiveScope == .wholeSemester ? semesterCourses : currentWeekCourses
    }

    private var blocks: [CourseTimetableBlock] {
        CourseTimetableLayout.blocks(for: visibleCourses)
    }

    var body: some View {
        GeometryReader { proxy in
            let base = baseColumnWidth(totalWidth: proxy.size.width)
            VStack(spacing: 0) {
                scheduleHeader
                ScrollView([.horizontal, .vertical]) {
                    if visibleCourses.isEmpty {
                        EmptyHint(
                            text: isHistoryTerm
                                ? "该学期没有课程"
                                : (effectiveScope == .wholeSemester ? "本学期没有课程" : "本周没有课程")
                        )
                            .padding(GeneratedDesignTokens.Space.xl)
                    } else {
                        VStack(spacing: 1) {
                            weekdayHeader(base: base)
                            ForEach(Array(periods.enumerated()), id: \.offset) { index, time in
                                HStack(spacing: 1) {
                                    VStack(spacing: 1) {
                                        Text("\(index + 1)")
                                            .font(.caption2.weight(.semibold))
                                        Text(time)
                                            .font(.system(size: TimetableMetrics.meta))
                                            .foregroundStyle(AppTheme.textTertiary)
                                    }
                                    .frame(width: 46, height: 58)
                                    .background(AppTheme.surface)

                                    ForEach(1...7, id: \.self) { weekday in
                                        cell(weekday: weekday, period: index + 1)
                                            .frame(
                                                width: columnWidth(weekday: weekday, base: base),
                                                height: 58
                                            )
                                    }
                                }
                            }
                        }
                        .padding(GeneratedDesignTokens.Space.sm)
                    }
                }
            }
        }
        .appScreen()
        .sheet(item: $selectedCourse) { course in
            ScheduleCourseDetailView(course: course)
                .presentationDetents([.medium, .large])
        }
    }

    private var scheduleHeader: some View {
        VStack(alignment: .leading, spacing: 8) {
            if !historyTerms.isEmpty {
                Picker("学期", selection: $selectedTermId) {
                    Text("当前学期").tag("")
                    ForEach(historyTerms) { term in
                        Text(term.name).tag(term.id)
                    }
                }
                .pickerStyle(.menu)
            }

            if isHistoryTerm {
                Text("历史学期 · 整学期课程")
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
            } else if currentWeek <= 0 {
                Text("未获取到学期开始日与教学周，已切换为整学期视图")
                    .font(.caption)
                    .foregroundStyle(AppTheme.warning)
            } else {
                Picker("课表范围", selection: $scope) {
                    ForEach(CourseScheduleScope.allCases) { item in
                        Text(item.title).tag(item)
                    }
                }
                .pickerStyle(.segmented)
            }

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

    private func weekdayHeader(base: CGFloat) -> some View {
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
                        .font(.system(size: TimetableMetrics.meta))
                        .foregroundStyle(AppTheme.textTertiary)
                }
                .frame(width: columnWidth(weekday: index + 1, base: base), height: 38)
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
                // 与 Android `CourseTimetableGrid` 一致：冲突课程并排显示，所在列随之加宽（外层支持横向拖动）。
                HStack(spacing: 1) {
                    ForEach(Array(entries.enumerated()), id: \.element.id) { index, entry in
                        courseCell(entry: entry, position: "\(index + 1)/\(entries.count)")
                    }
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

    /// 列宽按屏宽等分（与 Android `weight(1f)` 一致），只有当天存在冲突时才按冲突数加宽；
    /// 加宽后超出屏宽的部分由外层横向滚动承载。
    private func baseColumnWidth(totalWidth: CGFloat) -> CGFloat {
        let available = totalWidth - 46 - 7 - 24
        return max(40, min(78, available / 7))
    }

    private func columnWidth(weekday: Int, base: CGFloat) -> CGFloat {
        let overlap = blocks
            .filter { $0.weekday == weekday }
            .map(\.entries.count)
            .max() ?? 1
        return base * CGFloat(max(1, min(overlap, 3)))
    }

    private func courseColor(_ name: String) -> Color {
        let palette: [Color] = [
            AppTheme.accent,
            AppTheme.success,
            AppTheme.warning,
            AppTheme.gold,
            AppTheme.danger
        ]
        var key = 0
        for scalar in name.trimmingCharacters(in: .whitespaces).unicodeScalars {
            key = (key &* 31 &+ Int(scalar.value)) & 0x7FFF_FFFF
        }
        return palette[key % palette.count]
    }

    private func courseCell(entry: CourseEntry, position: String?) -> some View {
        // 与 Android `CourseVisuals.kt:15-25` 一致：按课名哈希取色，同一门课在课表与详情里颜色相同。
        let tint = courseColor(entry.name)
        return VStack(alignment: .leading, spacing: 1) {
            HStack(alignment: .top, spacing: 2) {
                Text(entry.name)
                    .font(.system(size: TimetableMetrics.periodIndex, weight: .semibold))
                    .lineLimit(1)
                Spacer(minLength: 0)
                if let position {
                    Text(position)
                        .font(.system(size: TimetableMetrics.conflictBadge, weight: .semibold))
                        .foregroundStyle(AppTheme.warning)
                }
            }
            // 与 Android `AcademicPages.kt:1148-1172` 对齐：课名 / 起止时间 / 教室。
            Text("\(entry.startTime)-\(entry.endTime)")
                .font(.system(size: TimetableMetrics.meta))
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            Text(entry.room)
                .font(.system(size: TimetableMetrics.meta))
                .foregroundStyle(tint)
                .lineLimit(1)
        }
        .foregroundStyle(AppTheme.textPrimary)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .padding(6)
        .background(AppTheme.surface)
        .overlay {
            RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.chip)
                .fill(tint.opacity(0.12))
        }
        .clipShape(RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.chip))
        .overlay {
            RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.chip)
                .stroke(tint.opacity(0.72), lineWidth: 1)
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
        if let term = activeHistoryTerm {
            return "\(term.name) · 全学期课程"
        }
        if scope == .wholeSemester {
            return "全学期课程"
        }
        if currentWeek <= 0 {
            return "周次未确定，暂显示全部课程"
        }
        return "第 \(currentWeek) 周课程"
    }

    private var hintText: String {
        if isHistoryTerm {
            return "历史学期只读展示；点击课程查看周次、教室和教师。"
        }
        if currentWeek <= 0 {
            return "教务未返回学期开始日与教学周，暂按整学期显示；重新同步教务后恢复本周视图。"
        }
        if scope == .wholeSemester {
            return "重叠课程并排显示；点击课程查看周次、教室和教师。"
        }
        return "默认仅显示本周；重叠课程并排显示。"
    }

    private var distinctCourseCount: Int {
        Set(visibleCourses.map(\.name)).count
    }

    private var mondayOfCurrentWeek: Date {
        Self.monday(of: Date())
    }

    private var referenceMonday: Date {
        if let term = activeHistoryTerm {
            return Self.monday(of: term.startDate)
        }
        return mondayOfCurrentWeek
    }

    private static func monday(of date: Date) -> Date {
        let calendar = Calendar.current
        let day = calendar.startOfDay(for: date)
        let weekday = calendar.component(.weekday, from: day)
        let offset = weekday == 1 ? -6 : 2 - weekday
        return calendar.date(byAdding: .day, value: offset, to: day) ?? day
    }

    private var currentWeekday: Int {
        guard !isHistoryTerm else { return 0 }
        let weekday = Calendar.current.component(.weekday, from: Date())
        return weekday == 1 ? 7 : weekday - 1
    }

    private func dateLabel(weekday: Int) -> String {
        let date = Calendar.current.date(
            byAdding: .day,
            value: weekday - 1,
            to: referenceMonday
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
                    // 与 Android `AcademicPages.kt:755-827` 课程详情一致：有值才展示。
                    if let credit = course.credit {
                        LabeledContent("学分", value: String(format: "%.1f", credit))
                    }
                    if let totalHours = course.totalHours {
                        LabeledContent("总学时", value: String(format: "%.0f", totalHours))
                    }
                    if let type = course.courseType, !type.isEmpty {
                        LabeledContent("课程类型", value: type)
                    }
                    if let exam = course.examMode, !exam.isEmpty {
                        LabeledContent("考核方式", value: exam)
                    }
                    if let department = course.openDepartment, !department.isEmpty {
                        LabeledContent("开课部门", value: department)
                    }
                    if let format = course.teachingFormat, !format.isEmpty {
                        LabeledContent("教学形式", value: format)
                    }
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
