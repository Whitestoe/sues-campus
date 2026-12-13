import SwiftUI

/// 课表网格常量与 Android `TimetableGrid`（AcademicPages.kt:1026-1187）逐项对齐：
/// 节次列 34、表头 34、行高 50、课程块课名 7sp / 时间·教室 6sp、圆角 8、1dp 描边。
private enum TimetableMetrics {
    static let periodWidth: CGFloat = 34
    static let headerHeight: CGFloat = 34
    static let rowHeight: CGFloat = 50
    static let periodRowCount = 15
    static let name: CGFloat = 7
    static let meta: CGFloat = 6
    static let periodIndex: CGFloat = 9
    static let header: CGFloat = 9
    static let conflictBadge: CGFloat = 6
    static let corner: CGFloat = 8
    static let blockGap: CGFloat = 3
    static let horizontalPadding: CGFloat = 16
}

private struct TimetableDayLayout {
    let lanes: Int
    let width: CGFloat
    let laneIndex: [String: Int]
}

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @State private var scope: CourseScheduleScope = .currentWeek
    @State private var selectedCourse: CourseEntry?
    @State private var selectedTermId = ""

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

    private var termChips: [TermChipRow.Term] {
        // 历史列表里排除了当前学期（sync 时 currentId 被跳过），
        // 必须显式补一个「当前学期」入口，否则选到历史学期后无法回来。
        let terms = historyTerms
        var chips: [TermChipRow.Term] = []
        let currentName = store.snapshot.semester
        if !currentName.isEmpty {
            chips.append(TermChipRow.Term(id: "", name: currentName, isCurrent: true))
        }
        chips += terms.map { term in
            TermChipRow.Term(
                id: term.id,
                name: term.name,
                isCurrent: false
            )
        }
        return chips
    }

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    headerCard
                    if visibleCourses.isEmpty {
                        EmptyHint(
                            text: isHistoryTerm
                                ? "该学期没有课程"
                                : (effectiveScope == .wholeSemester ? "本学期没有课程" : "本周没有课程")
                        )
                    } else {
                        ScrollView(.horizontal, showsIndicators: false) {
                            grid(base: baseColumnWidth(totalWidth: proxy.size.width))
                        }
                    }
                }
                .padding(.horizontal, TimetableMetrics.horizontalPadding)
                .padding(.top, 4)
                .padding(.bottom, 24)
            }
        }
        .appScreen()
        .sheet(item: $selectedCourse) { course in
            ScheduleCourseDetailView(course: course)
                .presentationDetents([.medium, .large])
        }
    }

    // 与 Android `AcademicPages.kt:283-339` 的首卡一致：学期名 18sp、周次/门数 10sp、学期 chips、范围切换、9sp 提示。
    private var headerCard: some View {
        SectionCard {
            Text(termTitle)
                .font(.system(size: 18, weight: .semibold))
            Text(summaryLine)
                .font(.system(size: 10))
                .foregroundStyle(AppTheme.textSecondary)
            if termChips.count > 1 {
                TermChipRow(terms: termChips, activeId: selectedTermId) { id in
                    selectedTermId = id
                }
            }
            if !isHistoryTerm, currentWeek > 0 {
                Picker("课表范围", selection: $scope) {
                    ForEach(CourseScheduleScope.allCases) { item in
                        Text(item.title).tag(item)
                    }
                }
                .pickerStyle(.segmented)
            }
            Text(hintText)
                .font(.system(size: 9))
                .foregroundStyle(AppTheme.textTertiary)
        }
    }

    private var termTitle: String {
        if let term = activeHistoryTerm { return term.name }
        return store.snapshot.semester.isEmpty ? "当前学期" : store.snapshot.semester
    }

    private var summaryLine: String {
        var parts: [String] = []
        if isHistoryTerm {
            parts.append("全学期")
        } else if currentWeek > 0 {
            parts.append("第 \(currentWeek) 周")
        } else {
            parts.append("周次未确定")
        }
        // Android `AcademicPages.kt:296-303`：周次 · N 门课程 · 同步时间。
        parts.append("\(distinctCourseCount) 门课程")
        if let updatedAt = store.academicUpdatedAt {
            parts.append(Formatters.dateTime.string(from: updatedAt))
        }
        return parts.joined(separator: " · ")
    }

    /// 与 Android `TimetableGrid` 一致：表头 + 15 行；列宽按屏宽等分，只有当天有并行课时才加宽。
    private func baseColumnWidth(totalWidth: CGFloat) -> CGFloat {
        let available = totalWidth - TimetableMetrics.horizontalPadding * 2 - TimetableMetrics.periodWidth
        return max(30, available / 7)
    }

    private func dayLayouts(base: CGFloat) -> [Int: TimetableDayLayout] {
        var result: [Int: TimetableDayLayout] = [:]
        for weekday in 1...7 {
            let dayBlocks = blocks
                .filter { $0.weekday == weekday }
                .sorted { $0.startPeriod < $1.startPeriod }
            var laneEnds: [Int] = []
            var laneIndex: [String: Int] = [:]
            for block in dayBlocks {
                if let lane = laneEnds.firstIndex(where: { $0 < block.startPeriod }) {
                    laneEnds[lane] = block.endPeriod
                    laneIndex[block.id] = lane
                } else {
                    laneIndex[block.id] = laneEnds.count
                    laneEnds.append(block.endPeriod)
                }
            }
            let lanes = max(1, laneEnds.count)
            result[weekday] = TimetableDayLayout(
                lanes: lanes,
                width: base * CGFloat(lanes),
                laneIndex: laneIndex
            )
        }
        return result
    }

    private func grid(base: CGFloat) -> some View {
        let layouts = dayLayouts(base: base)
        let dayWidths = (1...7).map { layouts[$0]?.width ?? base }
        let totalWidth = TimetableMetrics.periodWidth + dayWidths.reduce(0, +)
        let totalHeight = TimetableMetrics.headerHeight
            + TimetableMetrics.rowHeight * CGFloat(TimetableMetrics.periodRowCount)

        return ZStack(alignment: .topLeading) {
            VStack(spacing: 0) {
                headerRow(dayWidths: dayWidths)
                ForEach(1...TimetableMetrics.periodRowCount, id: \.self) { period in
                    HStack(spacing: 0) {
                        periodCell(period)
                        ForEach(1...7, id: \.self) { weekday in
                            Color.clear
                                .frame(
                                    width: dayWidths[weekday - 1],
                                    height: TimetableMetrics.rowHeight
                                )
                                .overlay(cellBorder)
                        }
                    }
                }
            }
            ForEach(blocks) { block in
                if let layout = layouts[block.weekday] {
                    courseBlock(
                        block,
                        layout: layout,
                        dayOffset: dayOffset(weekday: block.weekday, dayWidths: dayWidths)
                    )
                }
            }
        }
        .frame(width: totalWidth, height: totalHeight, alignment: .topLeading)
    }

    private func dayOffset(weekday: Int, dayWidths: [CGFloat]) -> CGFloat {
        TimetableMetrics.periodWidth + dayWidths.prefix(max(0, weekday - 1)).reduce(0, +)
    }

    private var cellBorder: some View {
        Rectangle()
            .stroke(AppTheme.divider.opacity(0.85), lineWidth: 0.5)
    }

    private func headerRow(dayWidths: [CGFloat]) -> some View {
        HStack(spacing: 0) {
            Text("节次")
                .font(.system(size: TimetableMetrics.header))
                .foregroundStyle(AppTheme.textTertiary)
                .frame(width: TimetableMetrics.periodWidth, height: TimetableMetrics.headerHeight)
                .background(AppTheme.widgetSurface)
                .overlay(cellBorder)
            ForEach(1...7, id: \.self) { weekday in
                Text(Self.weekdayName(weekday))
                    .font(.system(size: TimetableMetrics.header, weight: .semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .frame(width: dayWidths[weekday - 1], height: TimetableMetrics.headerHeight)
                    .background(AppTheme.widgetSurface)
                    .overlay(cellBorder)
            }
        }
    }

    private func periodCell(_ period: Int) -> some View {
        Text("\(period)")
            .font(.system(size: TimetableMetrics.periodIndex, weight: .semibold))
            .foregroundStyle(AppTheme.textSecondary)
            .frame(width: TimetableMetrics.periodWidth, height: TimetableMetrics.rowHeight)
            .background(AppTheme.surface)
            .overlay(cellBorder)
    }

    private func courseBlock(
        _ block: CourseTimetableBlock,
        layout: TimetableDayLayout,
        dayOffset: CGFloat
    ) -> some View {
        let entry = block.entries[0]
        let tint = courseColor(entry.name)
        let laneWidth = layout.width / CGFloat(layout.lanes)
        let lane = CGFloat(layout.laneIndex[block.id] ?? 0)
        let height = TimetableMetrics.rowHeight * CGFloat(block.endPeriod - block.startPeriod + 1)
            - TimetableMetrics.blockGap

        return VStack(alignment: .leading, spacing: 0) {
            Text(entry.name)
                .font(.system(size: TimetableMetrics.name, weight: .medium))
                .lineLimit(2)
                .foregroundStyle(AppTheme.textPrimary)
            if !entry.startTime.isEmpty || !entry.endTime.isEmpty {
                // Android `TimetableGrid.kt` 课程块：起止时间上下两行，不是一行区间。
                Text("\(entry.startTime)\n\(entry.endTime)")
                    .font(.system(size: TimetableMetrics.meta))
                    .lineLimit(2)
                    .foregroundStyle(AppTheme.textTertiary)
            }
            Text(entry.room)
                .font(.system(size: TimetableMetrics.meta))
                .lineLimit(1)
                .foregroundStyle(AppTheme.textSecondary)
            if block.entries.count > 1 {
                Text("等 \(block.entries.count) 条")
                    .font(.system(size: TimetableMetrics.conflictBadge))
                    .foregroundStyle(AppTheme.warning)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
        .padding(2)
        .frame(width: laneWidth - TimetableMetrics.blockGap, height: height, alignment: .topLeading)
        .background(
            RoundedRectangle(cornerRadius: TimetableMetrics.corner, style: .continuous)
                .fill(AppTheme.surface)
        )
        .background(
            RoundedRectangle(cornerRadius: TimetableMetrics.corner, style: .continuous)
                .fill(tint.opacity(0.18))
        )
        .overlay(
            RoundedRectangle(cornerRadius: TimetableMetrics.corner, style: .continuous)
                .stroke(tint.opacity(0.88), lineWidth: 1)
        )
        .contentShape(RoundedRectangle(cornerRadius: TimetableMetrics.corner, style: .continuous))
        .onTapGesture { selectedCourse = entry }
        .accessibilityLabel(
            block.entries.count > 1
                ? "\(entry.name)，同一时段共 \(block.entries.count) 门课"
                : entry.name
        )
        .offset(
            x: dayOffset + lane * laneWidth + TimetableMetrics.blockGap / 2,
            y: TimetableMetrics.headerHeight
                + CGFloat(block.startPeriod - 1) * TimetableMetrics.rowHeight
                + TimetableMetrics.blockGap / 2
        )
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

    private static func weekdayName(_ weekday: Int) -> String {
        ["周一", "周二", "周三", "周四", "周五", "周六", "周日"][max(0, min(6, weekday - 1))]
    }

    private var hintText: String {
        if isHistoryTerm {
            return "历史学期按全学期显示；同一时段的多门课并排展示，横向拖动可查看整周。"
        }
        if currentWeek <= 0 {
            return "当前周次尚未确定，暂显示全部课程。"
        }
        if scope == .wholeSemester {
            return "已显示本学期全部课程；同一时段的多门课并排展示，点开可翻阅全部。"
        }
        return "默认只显示本周；同一时段的多门课并排展示，点开可翻阅全部。"
    }

    private var distinctCourseCount: Int {
        Set(visibleCourses.map(\.name)).count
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
