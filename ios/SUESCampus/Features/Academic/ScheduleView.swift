import SwiftUI

/// 课表网格常量：结构上仍与 Android `TimetableGrid`（AcademicPages.kt:1026-1187）同构
/// （节次列 34、表头 34、15 节、圆角 8、1dp 描边）。字号基线从 Android 的 6–9sp
/// 提高到 11–12pt（标题/表头 12pt、元信息/徽标 11pt），行高随之提高到 80，
/// 保证常规字号下单节课程块里两行课名、两行时间与两行教室都能完整换行显示而
/// 不互相覆盖；辅助功能字号改走纵向列表
/// （见 `ScheduleLayoutPolicy`）。
private enum TimetableMetrics {
    static let periodWidth: CGFloat = 34
    static let headerHeight: CGFloat = 34
    static let rowHeight: CGFloat = 80
    static let periodRowCount = 15
    static let name: CGFloat = 12
    static let meta: CGFloat = 11
    static let periodIndex: CGFloat = 12
    static let header: CGFloat = 12
    static let conflictBadge: CGFloat = 11
    static let corner: CGFloat = 8
    static let blockGap: CGFloat = 2
    static let blockPadding: CGFloat = 2
    // 46pt 减去块间距后课程块仍为 44pt 可点击宽度；375pt 屏由横向 ScrollView 承担溢出。
    static let minDayColumnWidth: CGFloat = 46
    static let horizontalPadding: CGFloat = 16
    static let listCorner: CGFloat = 12
}

private struct TimetableDayLayout {
    let lanes: Int
    let width: CGFloat
    let laneIndex: [String: Int]
}

private struct TimetableWeekdayGroup: Identifiable {
    let weekday: Int
    let blocks: [CourseTimetableBlock]
    var id: Int { weekday }
}

/// 课表呈现策略：纯函数，便于单测覆盖辅助功能字号与宽度回退。
enum ScheduleLayoutPolicy {
    /// 可用宽度低于该值时 7 天网格每列不足 44pt，改用纵向列表。
    static let minimumGridWidth: CGFloat = 300
    /// 常规字号下的网格基准行高。
    static var baseRowHeight: CGFloat { TimetableMetrics.rowHeight }

    static func usesAccessibleList(
        dynamicTypeSize: DynamicTypeSize,
        availableWidth: CGFloat
    ) -> Bool {
        // xxxLarge 已经是标准字号的最大档，固定列宽的网格会明显拥挤；从此档起直接用列表。
        dynamicTypeSize == .xxxLarge || dynamicTypeSize.isAccessibilitySize ||
            availableWidth < minimumGridWidth
    }

    /// 非辅助功能字号下，网格行高跟随正文缩放曲线温和增高；辅助功能字号改走列表。
    static func gridRowHeight(for dynamicTypeSize: DynamicTypeSize) -> CGFloat {
        guard !dynamicTypeSize.isAccessibilitySize else { return baseRowHeight }
        return max(
            baseRowHeight,
            Font.scaledValue(baseRowHeight, style: .body, for: dynamicTypeSize)
        )
    }
}

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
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
            let usesList = ScheduleLayoutPolicy.usesAccessibleList(
                dynamicTypeSize: dynamicTypeSize,
                availableWidth: proxy.size.width
            )
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    headerCard(usesList: usesList)
                    if visibleCourses.isEmpty {
                        EmptyHint(
                            text: isHistoryTerm
                                ? L10n.text("该学期没有课程")
                                : (effectiveScope == .wholeSemester ? L10n.text("本学期没有课程") : L10n.text("本周没有课程")),
                            icon: "calendar"
                        )
                    } else if usesList {
                        accessibleList
                    } else {
                        ScrollView(.horizontal, showsIndicators: false) {
                            grid(
                                base: baseColumnWidth(totalWidth: proxy.size.width),
                                rowHeight: ScheduleLayoutPolicy.gridRowHeight(for: dynamicTypeSize)
                            )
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

    // 与 Android `AcademicPages.kt:283-339` 的首卡结构一致：学期名 18pt、周次/门数 12pt、学期 chips、范围切换、11pt 提示。
    private func headerCard(usesList: Bool) -> some View {
        SectionCard(variant: .standard) {
            Text(termTitle)
                .font(.app(18, style: .pageTitle, weight: .semibold))
            Text(summaryLine)
                .font(.app(12, style: .footnote))
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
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
            Text(hintText(usesList: usesList))
                .font(.app(11, style: .caption))
                .foregroundStyle(AppTheme.textTertiary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var termTitle: String {
        if let term = activeHistoryTerm { return term.name }
        return store.snapshot.semester.isEmpty ? L10n.text("当前学期") : store.snapshot.semester
    }

    private var summaryLine: String {
        var parts: [String] = []
        if isHistoryTerm {
            parts.append(L10n.text("全学期"))
        } else if currentWeek > 0 {
            parts.append(L10n.format("第 %lld 周", currentWeek))
        } else {
            parts.append(L10n.text("周次未确定"))
        }
        // Android `AcademicPages.kt:296-303`：周次 · N 门课程 · 同步时间。
        parts.append(L10n.format("%lld 门课程", distinctCourseCount))
        if let updatedAt = store.academicUpdatedAt {
            parts.append(Formatters.dateTime.string(from: updatedAt))
        }
        return parts.joined(separator: " · ")
    }

    /// 与 Android `TimetableGrid` 一致：表头 + 15 行；列宽按屏宽等分，只有当天有并行课时才加宽。
    private func baseColumnWidth(totalWidth: CGFloat) -> CGFloat {
        let available = totalWidth - TimetableMetrics.horizontalPadding * 2 - TimetableMetrics.periodWidth
        // 最小 46pt：扣除 blockGap 后每个课程块至少 44pt 宽，满足最小触控目标。
        return max(TimetableMetrics.minDayColumnWidth, available / 7)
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

    private func grid(base: CGFloat, rowHeight: CGFloat) -> some View {
        let layouts = dayLayouts(base: base)
        let dayWidths = (1...7).map { layouts[$0]?.width ?? base }
        let totalWidth = TimetableMetrics.periodWidth + dayWidths.reduce(0, +)
        let totalHeight = TimetableMetrics.headerHeight
            + rowHeight * CGFloat(TimetableMetrics.periodRowCount)

        return ZStack(alignment: .topLeading) {
            VStack(spacing: 0) {
                headerRow(dayWidths: dayWidths)
                ForEach(1...TimetableMetrics.periodRowCount, id: \.self) { period in
                    HStack(spacing: 0) {
                        periodCell(period, rowHeight: rowHeight)
                        ForEach(1...7, id: \.self) { weekday in
                            Color.clear
                                .frame(
                                    width: dayWidths[weekday - 1],
                                    height: rowHeight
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
                        dayOffset: dayOffset(weekday: block.weekday, dayWidths: dayWidths),
                        rowHeight: rowHeight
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
                .font(.app(TimetableMetrics.header, style: .caption))
                .foregroundStyle(AppTheme.textTertiary)
                .frame(width: TimetableMetrics.periodWidth, height: TimetableMetrics.headerHeight)
                .background(AppTheme.widgetSurface)
                .overlay(cellBorder)
            ForEach(1...7, id: \.self) { weekday in
                Text(Self.weekdayName(weekday))
                    .font(.app(TimetableMetrics.header, style: .caption, weight: .semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .frame(width: dayWidths[weekday - 1], height: TimetableMetrics.headerHeight)
                    .background(AppTheme.widgetSurface)
                    .overlay(cellBorder)
            }
        }
    }

    private func periodCell(_ period: Int, rowHeight: CGFloat) -> some View {
        Text("\(period)")
            .font(.app(TimetableMetrics.periodIndex, style: .caption, weight: .semibold))
            .foregroundStyle(AppTheme.textSecondary)
            .frame(width: TimetableMetrics.periodWidth, height: rowHeight)
            .background(AppTheme.surface)
            .overlay(cellBorder)
    }

    private func courseBlock(
        _ block: CourseTimetableBlock,
        layout: TimetableDayLayout,
        dayOffset: CGFloat,
        rowHeight: CGFloat
    ) -> some View {
        let entry = block.entries[0]
        let tint = courseColor(entry.name)
        let laneWidth = layout.width / CGFloat(layout.lanes)
        let lane = CGFloat(layout.laneIndex[block.id] ?? 0)
        let slotHeight = rowHeight * CGFloat(block.endPeriod - block.startPeriod + 1)
            - TimetableMetrics.blockGap

        return Button {
            selectedCourse = entry
        } label: {
            VStack(alignment: .leading, spacing: 0) {
                Text(entry.name)
                    .font(.app(TimetableMetrics.name, style: .footnote, weight: .medium))
                    .foregroundStyle(AppTheme.textPrimary)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                if !entry.startTime.isEmpty || !entry.endTime.isEmpty {
                    // 与 Android `TimetableGrid.kt` 课程块一致：起止时间上下两行，不是一行区间。
                    Text("\(entry.startTime)\n\(entry.endTime)")
                        .font(.app(TimetableMetrics.meta, style: .caption))
                        .foregroundStyle(AppTheme.textTertiary)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
                if !entry.room.isEmpty {
                    Text(entry.room)
                        .font(.app(TimetableMetrics.meta, style: .caption))
                        .foregroundStyle(AppTheme.textSecondary)
                        .multilineTextAlignment(.leading)
                        .lineLimit(1)
                        .fixedSize(horizontal: false, vertical: true)
                }
                if block.entries.count > 1 {
                    Text(L10n.format("等 %lld 条", block.entries.count))
                        .font(.app(TimetableMetrics.conflictBadge, style: .caption))
                        .foregroundStyle(AppTheme.warning)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
            }
            .padding(TimetableMetrics.blockPadding)
            .frame(width: laneWidth - TimetableMetrics.blockGap, alignment: .topLeading)
            // 网格块必须落在自己的节次槽内，避免长课名把下方课程压住；超大字号已切换列表。
            .frame(height: slotHeight, alignment: .topLeading)
            .clipped()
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
        }
        .buttonStyle(.plain)
        .accessibilityLabel(courseAccessibilityLabel(block))
        .accessibilityHint("查看课程详情")
        .offset(
            x: dayOffset + lane * laneWidth + TimetableMetrics.blockGap / 2,
            y: TimetableMetrics.headerHeight
                + CGFloat(block.startPeriod - 1) * rowHeight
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
        [L10n.text("周一"), L10n.text("周二"), L10n.text("周三"), L10n.text("周四"), L10n.text("周五"), L10n.text("周六"), L10n.text("周日")][max(0, min(6, weekday - 1))]
    }

    // MARK: - 辅助功能字号 / 极窄宽度：按星期分组的纵向列表

    private var weekdayBlockGroups: [TimetableWeekdayGroup] {
        let grouped = Dictionary(grouping: blocks, by: \.weekday)
        return grouped.keys.sorted().map { weekday in
            let dayBlocks = (grouped[weekday] ?? []).sorted {
                if $0.startPeriod != $1.startPeriod {
                    return $0.startPeriod < $1.startPeriod
                }
                return $0.endPeriod < $1.endPeriod
            }
            return TimetableWeekdayGroup(weekday: weekday, blocks: dayBlocks)
        }
    }

    private var accessibleList: some View {
        VStack(alignment: .leading, spacing: 16) {
            ForEach(weekdayBlockGroups) { group in
                VStack(alignment: .leading, spacing: 8) {
                    Text(Self.weekdayName(group.weekday))
                        .font(.app(15, style: .sectionTitle, weight: .semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                        .accessibilityAddTraits(.isHeader)
                    ForEach(group.blocks) { block in
                        accessibleCourseRow(block)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func accessibleCourseRow(_ block: CourseTimetableBlock) -> some View {
        let entry = block.entries[0]
        let tint = courseColor(entry.name)
        let extra = extraInfoLine(for: entry)
        return Button {
            selectedCourse = entry
        } label: {
            HStack(alignment: .top, spacing: 10) {
                RoundedRectangle(cornerRadius: 2, style: .continuous)
                    .fill(tint)
                    .frame(width: 4)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text(entry.name)
                        .font(.app(15, style: .sectionTitle, weight: .semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(periodAndTimeLine(for: block, entry: entry))
                        .font(.app(13, style: .body))
                        .foregroundStyle(AppTheme.textSecondary)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                    if !entry.room.isEmpty {
                        Text(L10n.format("教室 %@", entry.room))
                            .font(.app(13, style: .body))
                            .foregroundStyle(AppTheme.textSecondary)
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if !extra.isEmpty {
                        Text(extra)
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.textTertiary)
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if block.entries.count > 1 {
                        Text(L10n.format("同一时段共 %lld 门课", block.entries.count))
                            .font(.app(12, style: .footnote))
                            .foregroundStyle(AppTheme.warning)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(12)
            .frame(maxWidth: .infinity, minHeight: DesignTokens.Touch.minTarget, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: TimetableMetrics.listCorner, style: .continuous)
                    .fill(AppTheme.surface)
            )
            .background(
                RoundedRectangle(cornerRadius: TimetableMetrics.listCorner, style: .continuous)
                    .fill(tint.opacity(0.16))
            )
            .overlay(
                RoundedRectangle(cornerRadius: TimetableMetrics.listCorner, style: .continuous)
                    .stroke(tint.opacity(0.72), lineWidth: 1)
            )
            .contentShape(
                RoundedRectangle(cornerRadius: TimetableMetrics.listCorner, style: .continuous)
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(courseAccessibilityLabel(block))
        .accessibilityHint("查看课程详情")
    }

    private func periodText(for block: CourseTimetableBlock) -> String {
        if block.startPeriod == block.endPeriod {
            return L10n.format("第 %lld 节", block.startPeriod)
        }
        return L10n.format("第 %lld-%lld 节", block.startPeriod, block.endPeriod)
    }

    private func timeText(for entry: CourseEntry) -> String? {
        switch (entry.startTime.isEmpty, entry.endTime.isEmpty) {
        case (false, false):
            return "\(entry.startTime)-\(entry.endTime)"
        case (false, true):
            return entry.startTime
        case (true, false):
            return entry.endTime
        case (true, true):
            return nil
        }
    }

    private func periodAndTimeLine(for block: CourseTimetableBlock, entry: CourseEntry) -> String {
        [periodText(for: block), timeText(for: entry)]
            .compactMap { $0 }
            .joined(separator: " · ")
    }

    /// 教师 / 周次一行；都为空时返回空串，不渲染空行。
    private func extraInfoLine(for entry: CourseEntry) -> String {
        [entry.teacher, entry.weeks]
            .filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .joined(separator: " · ")
    }

    /// VoiceOver 完整朗读：课程名、星期、节次、时间、教室、教师、周次与冲突数。
    private func courseAccessibilityLabel(_ block: CourseTimetableBlock) -> String {
        let entry = block.entries[0]
        var parts = [
            entry.name,
            L10n.format("%@，%@", Self.weekdayName(block.weekday), periodText(for: block)),
        ]
        if let time = timeText(for: entry) {
            parts.append(time)
        }
        if !entry.room.isEmpty {
            parts.append(L10n.format("教室 %@", entry.room))
        }
        if !entry.teacher.isEmpty {
            parts.append(L10n.format("教师 %@", entry.teacher))
        }
        if !entry.weeks.isEmpty {
            parts.append(entry.weeks)
        }
        if block.entries.count > 1 {
            parts.append(L10n.format("同一时段共 %lld 门课", block.entries.count))
        }
        return parts.joined(separator: L10n.text("，"))
    }

    private func hintText(usesList: Bool) -> String {
        if usesList {
            let showsWholeSemester = isHistoryTerm || currentWeek <= 0 || effectiveScope == .wholeSemester
            if showsWholeSemester {
                return L10n.text("已按星期分组显示全部课程，点按课程可查看完整信息与详情。")
            }
            return L10n.text("已按星期分组显示本周课程，点按课程可查看完整信息与详情。")
        }
        if isHistoryTerm {
            return L10n.text("历史学期按全学期显示；同一时段的多门课并排展示，横向拖动可查看整周。")
        }
        if currentWeek <= 0 {
            return L10n.text("当前周次尚未确定，暂显示全部课程。")
        }
        if scope == .wholeSemester {
            return L10n.text("已显示本学期全部课程；同一时段的多门课并排展示，点开可翻阅全部。")
        }
        return L10n.text("默认只显示本周；同一时段的多门课并排展示，点开可翻阅全部。")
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
                        L10n.text("课程代码"),
                        value: course.courseCode?.ifBlank(L10n.text("未提供")) ?? L10n.text("未提供")
                    )
                    LabeledContent(L10n.text("教师"), value: course.teacher.ifBlank(L10n.text("未提供")))
                    LabeledContent(L10n.text("教室"), value: course.room.ifBlank(L10n.text("未提供")))
                    LabeledContent(L10n.text("节次"), value: "\(course.startPeriod)-\(course.endPeriod)")
                    LabeledContent(L10n.text("周次"), value: course.weeks.ifBlank(L10n.text("未提供")))
                    LabeledContent(L10n.text("时间"), value: "\(course.startTime)-\(course.endTime)")
                    // 与 Android `AcademicPages.kt:755-827` 课程详情一致：有值才展示。
                    if let credit = course.credit {
                        LabeledContent(L10n.text("学分"), value: String(format: "%.1f", credit))
                    }
                    if let totalHours = course.totalHours {
                        LabeledContent(L10n.text("总学时"), value: String(format: "%.0f", totalHours))
                    }
                    if let type = course.courseType, !type.isEmpty {
                        LabeledContent(L10n.text("课程类型"), value: type)
                    }
                    if let exam = course.examMode, !exam.isEmpty {
                        LabeledContent(L10n.text("考核方式"), value: exam)
                    }
                    if let department = course.openDepartment, !department.isEmpty {
                        LabeledContent(L10n.text("开课部门"), value: department)
                    }
                    if let format = course.teachingFormat, !format.isEmpty {
                        LabeledContent(L10n.text("教学形式"), value: format)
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
