import SwiftUI
import UIKit
import UniformTypeIdentifiers

struct HomeView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var showingPicker = false
    @State private var draggingWidget: HomeWidgetKind?
    @State private var dropTarget: HomeWidgetKind?
    @State private var now = Date()

    var body: some View {
        GeometryReader { proxy in
            // 与 Android HomeScreen 对齐：页边距固定 16，栅格间距 12，列数走共享断点
            let pagePadding = GeneratedDesignTokens.Widget.screenPadding
            let contentWidth = max(0, proxy.size.width - pagePadding * 2)
            let columns = GeneratedDesignTokens.Layout.homeColumns(contentWidth: contentWidth)
            let cardHeight = widgetCardHeight(contentWidth: contentWidth, columns: columns)
            // 与 Android LazyVerticalGrid 对齐：compact 卡固定占 1 列宽，
            // 末行不足一列时留空，而不是被 HStack 拉伸成整行（否则会看起来像“大空隙”）。
            let cellWidth = max(
                0,
                (contentWidth - GeneratedDesignTokens.Space.gridGap * CGFloat(columns - 1))
                    / CGFloat(columns)
            )
            ScrollView {
                VStack(spacing: GeneratedDesignTokens.Space.gridGap) {
                if store.isDemoData {
                    // Android HomeScreen：演示提示是一行 12sp 文本，不是独立卡片
                    Text("当前为演示数据；接入账户后可替换为真实教务、校园卡和 U净数据。")
                        .font(.app(GeneratedDesignTokens.Typography.widgetBadge))
                        .foregroundStyle(AppTheme.gold)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.top, 4)
                }

                ForEach(Array(widgetRows(columns: columns).enumerated()), id: \.offset) { _, row in
                    HStack(spacing: GeneratedDesignTokens.Space.gridGap) {
                        ForEach(row) { widget in
                            if widget.span == .wide {
                                widgetCell(widget, height: cardHeight)
                                    .frame(maxWidth: .infinity)
                            } else {
                                widgetCell(widget, height: cardHeight)
                                    .frame(width: cellWidth)
                            }
                        }
                    }
                    .zIndex(draggingWidget.map { row.contains($0) } == true ? 1 : 0)
                }

                if store.homeEditing {
                    RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.lg)
                        .strokeBorder(
                            AppTheme.accent.opacity(0.34),
                            style: StrokeStyle(lineWidth: 1, dash: [5, 5])
                        )
                        .frame(height: 58)
                        .overlay {
                            Text("拖到这里移到末尾")
                                .font(.caption2)
                                .foregroundStyle(AppTheme.textTertiary)
                        }
                        .onDrop(
                            of: [UTType.text],
                            delegate: HomeWidgetEndDropDelegate(
                                source: { draggingWidget },
                                moveToEnd: { widget in
                                    guard let last = store.homeWidgets.last,
                                          last != widget else { return }
                                    withAnimation(reduceMotion ? nil : .snappy(
                                        duration: DesignTokens.Motion.standard
                                    )) {
                                        store.moveWidgetToEnd(widget)
                                    }
                                    impact(.light)
                                },
                                finish: {
                                    withAnimation(reduceMotion ? nil : .snappy(
                                        duration: DesignTokens.Motion.standard
                                    )) {
                                        clearDragState()
                                    }
                                },
                                commit: { impact(.medium) }
                            )
                        )
                }

                if store.homeWidgets.isEmpty {
                    // 与 Android `HomeScreen.kt:340-362` 的卡片空态对齐。
                    SectionCard(title: "首页还没有模块") {
                        Text(
                            store.homeEditing
                                ? "点击屏幕下方的“添加模块”开始配置。"
                                : "点击右上角“布局”，再添加需要的模块。"
                        )
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                }

            }
            .padding(.horizontal, pagePadding)
            .padding(.top, 8)
            // Android：非编辑态内容底部 16，编辑态多留 96 给投放区/工具栏
            .padding(.bottom, store.homeEditing ? 96 : 16)
            }
            .refreshable {
                await store.refreshCampusCard()
                await store.refreshUjing()
            }
        }
        .appScreen()
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if store.homeEditing {
                HStack(spacing: 10) {
                    Button {
                        showingPicker = true
                    } label: {
                        Label("添加组件", systemImage: "plus")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .tint(AppTheme.accent)

                    Button {
                        withAnimation(
                            reduceMotion
                                ? nil
                                : .timingCurve(
                                    0.2, 0, 0, 1,
                                    duration: DesignTokens.Motion.standard
                                )
                        ) {
                            store.homeEditing = false
                        }
                    } label: {
                        Text("完成布局")
                            .frame(maxWidth: .infinity)
                    }
                    .appProminentButton()
                    .tint(AppTheme.accent)
                }
                .controlSize(.large)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(.ultraThinMaterial)
                .overlay(alignment: .top) {
                    Rectangle().fill(AppTheme.divider).frame(height: 1)
                }
            }
        }
        .task {
            while !Task.isCancelled {
                now = Date()
                do {
                    try await Task.sleep(nanoseconds: 1_000_000_000)
                } catch {
                    return
                }
            }
        }
        .sheet(isPresented: $showingPicker) {
            WidgetPickerView()
                .environmentObject(store)
                .environmentObject(AppearanceStore.shared)
                .presentationDetents([.medium, .large])
        }
        // 注意：不要在这里重置 homeEditing——宽屏布局切换会销毁并重建本视图，
        // 那会把刚进入的编辑态立刻关掉。离开首页时由 RootView 统一清理。
        .onChange(of: store.homeEditing) { _, editing in
            guard !editing else { return }
            clearDragState()
        }
        .onDisappear {
            clearDragState()
        }
    }

    private func clearDragState() {
        draggingWidget = nil
        dropTarget = nil
    }

    private func impact(_ style: UIImpactFeedbackGenerator.FeedbackStyle) {
        let generator = UIImpactFeedbackGenerator(style: style)
        generator.prepare()
        generator.impactOccurred()
    }

    /// 按最窄单元格和系统字号计算统一高度，避免窄屏或大字体裁切截止时间。
    /// 基准高度来自 shared/design-tokens.json（Android HomeWidgetTokens 同一份）。
    private func widgetCardHeight(contentWidth: CGFloat, columns: Int) -> CGFloat {
        let gap = GeneratedDesignTokens.Space.gridGap
        let cellWidth = max(
            0,
            (contentWidth - gap * CGFloat(columns - 1)) / CGFloat(columns)
        )
        let base: CGFloat
        if cellWidth < GeneratedDesignTokens.Widget.heightCompactMax {
            base = GeneratedDesignTokens.Widget.heightCompact
        } else if cellWidth < GeneratedDesignTokens.Widget.heightMediumMax {
            base = GeneratedDesignTokens.Widget.heightMedium
        } else {
            base = GeneratedDesignTokens.Widget.heightDefault
        }
        // Android `heightForContentWidth`：baseHeight + (fontScale - 1) * 120.dp。
        // iOS 用系统正文字号换算等价 fontScale，保证大字体下卡片跟着长高而不是裁切文字。
        let bodySize = UIFontMetrics(forTextStyle: .body).scaledValue(for: 17)
        let fontScale = max(1, bodySize / 17)
        let extra = (fontScale - 1) * 120
        return base + extra
    }

    private func widgetRows(columns: Int) -> [[HomeWidgetKind]] {
        var rows: [[HomeWidgetKind]] = []
        var pending: [HomeWidgetKind] = []
        for widget in store.homeWidgets {
            if widget.span == .wide {
                if !pending.isEmpty {
                    rows.append(pending)
                    pending = []
                }
                rows.append([widget])
            } else {
                pending.append(widget)
                if pending.count == columns {
                    rows.append(pending)
                    pending = []
                }
            }
        }
        if !pending.isEmpty { rows.append(pending) }
        return rows
    }

    @ViewBuilder
    private func widgetCell(_ widget: HomeWidgetKind, height: CGFloat) -> some View {
        let isDragging = draggingWidget == widget
        let cell = ZStack(alignment: .topTrailing) {
            WidgetContentView(widget: widget, now: now)
                .homeWidgetCategory(widget.category)
                .frame(height: height)
                .contentShape(Rectangle())
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isButton)
                .accessibilityHint("打开对应页面")
                .onTapGesture {
                    guard !store.homeEditing else { return }
                    store.navigate(targetPage(for: widget))
                }

            if store.homeEditing {
                Button {
                    store.removeWidget(widget)
                } label: {
                    ZStack {
                        Circle()
                            .fill(.black.opacity(0.42))
                            .frame(width: 34, height: 34)
                        Circle()
                            .fill(AppTheme.danger)
                            .frame(width: 24, height: 24)
                        Image(systemName: "xmark")
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(.white)
                    }
                }
                .buttonStyle(.plain)
                .padding(5)
                .accessibilityLabel("删除\(widget.title)组件")
            }
        }
        .overlay {
            if store.homeEditing && dropTarget == widget {
                RoundedRectangle(cornerRadius: DesignTokens.Radius.card)
                    .stroke(
                        AppTheme.accent,
                        style: StrokeStyle(lineWidth: 2, dash: [6, 4])
                    )
                    .allowsHitTesting(false)
            }
        }
        .scaleEffect(isDragging && !reduceMotion ? 1.035 : 1)
        .shadow(
            color: .black.opacity(isDragging ? (reduceMotion ? 0.16 : 0.24) : 0),
            radius: isDragging ? 14 : 0,
            x: 0,
            y: isDragging ? 8 : 0
        )
        .animation(
            reduceMotion ? nil : .snappy(duration: DesignTokens.Motion.standard),
            value: isDragging
        )
        .zIndex(isDragging ? 1 : 0)

        if store.homeEditing {
            cell
                .onDrag {
                    dropTarget = nil
                    impact(.medium)
                    withAnimation(reduceMotion ? nil : .snappy(
                        duration: DesignTokens.Motion.standard
                    )) {
                        draggingWidget = widget
                    }
                    return NSItemProvider(object: widget.rawValue as NSString)
                }
                .onDrop(
                    of: [UTType.text],
                    delegate: HomeWidgetDropDelegate(
                        target: widget,
                        source: { draggingWidget },
                        setTarget: { dropTarget = $0 },
                        move: { source, target in
                            guard source != target,
                                  store.homeWidgets.contains(source),
                                  store.homeWidgets.contains(target) else { return }
                            withAnimation(reduceMotion ? nil : .snappy(
                                duration: DesignTokens.Motion.standard
                            )) {
                                store.moveWidget(from: source, to: target)
                            }
                            impact(.light)
                        },
                        finish: {
                            withAnimation(reduceMotion ? nil : .snappy(
                                duration: DesignTokens.Motion.standard
                            )) {
                                clearDragState()
                            }
                        },
                        commit: { impact(.medium) }
                    )
                )
        } else {
            cell
        }
    }

    private func targetPage(for widget: HomeWidgetKind) -> AppPage {
        switch widget {
        case .nextClassCompact, .nextClassWide: .schedule
        case .campusCardCompact, .campusCardWide: .campusCard
        case .learningCompact, .learningWide: .learning
        case .examCompact, .examWide: .exams
        case .gradesCompact, .gradesWide: .grades
        case .ujingCompact, .ujingWide: .ujing
        }
    }
}

private struct HomeWidgetDropDelegate: DropDelegate {
    let target: HomeWidgetKind
    let source: () -> HomeWidgetKind?
    let setTarget: (HomeWidgetKind?) -> Void
    let move: (HomeWidgetKind, HomeWidgetKind) -> Void
    let finish: () -> Void
    let commit: () -> Void

    func dropEntered(info: DropInfo) {
        guard let source = source(), source != target else { return }
        setTarget(target)
        move(source, target)
    }

    func performDrop(info: DropInfo) -> Bool {
        setTarget(nil)
        finish()
        commit()
        return true
    }

    func dropExited(info: DropInfo) {
        setTarget(nil)
        if source() == nil {
            finish()
        }
    }
}

private struct HomeWidgetEndDropDelegate: DropDelegate {
    let source: () -> HomeWidgetKind?
    let moveToEnd: (HomeWidgetKind) -> Void
    let finish: () -> Void
    let commit: () -> Void

    func dropEntered(info: DropInfo) {
        guard let source = source() else { return }
        moveToEnd(source)
    }

    func performDrop(info: DropInfo) -> Bool {
        finish()
        commit()
        return true
    }
}

struct WidgetContentView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    let widget: HomeWidgetKind
    let now: Date

    private var accent: Color {
        AppTheme.accent(for: widget.category)
    }

    private var gpaText: String {
        store.snapshot.evaluatedScores.isEmpty
            ? "—"
            : String(format: "%.3f", store.snapshot.gpa)
    }

    private var creditText: String {
        String(format: "%.1f", store.snapshot.evaluatedCredits)
    }

    /// 对齐 Android `HomeWidgetSelectors.courseTimeLabel` 的时间锚点：
    /// 「今天 · 08:15–09:00」，相对日期 + 起止时间。
    private func courseAnchor(_ course: CourseEntry, start: Date) -> String {
        let calendar = Calendar.current
        let day: String
        if calendar.isDate(start, inSameDayAs: now) {
            day = "今天"
        } else if let tomorrow = calendar.date(byAdding: .day, value: 1, to: now),
                  calendar.isDate(start, inSameDayAs: tomorrow) {
            day = "明天"
        } else {
            day = start.formatted(
                .dateTime.month().day().locale(Locale(identifier: "zh_CN"))
            )
        }
        return "\(day) · \(course.startTime) - \(course.endTime)"
    }

    /// Android `HomeWidgetSelectors`：下一节课右列第一行「学期 · 第 N 周」。
    private var termWeekLine: String {
        let week = store.snapshot.currentWeek
        let semester = store.snapshot.semester
        guard !semester.isEmpty else { return week > 0 ? "第 \(week) 周" : "" }
        return week > 0 ? "\(semester) · 第 \(week) 周" : semester
    }

    /// Android 下一节课卡片：`明天 · 13:20 - 14:40 · 6~7节`。
    private func courseWhenLine(_ course: CourseEntry, start: Date) -> String {
        let anchor = courseAnchor(course, start: start)
        guard course.startPeriod > 0, course.endPeriod >= course.startPeriod else { return anchor }
        return "\(anchor) · \(course.startPeriod)~\(course.endPeriod)节"
    }

    var body: some View {
        switch widget {
        case .nextClassCompact:            let next = store.snapshot.nextCourse(after: now)
            SectionCard(
                title: widget.title,
                badge: next.map {
                    Formatters.remainingBadge($0.1, now: now, pastLabel: "上课中")
                } ?? "近期",
                badgeColor: AppTheme.warning
            ) {
                if let (course, start) = next {
                    let countdown = Formatters.countdownParts(
                        start,
                        now: now,
                        pastLabel: "上课中"
                    )
                    MetricText(
                        value: countdown.value,
                        caption: countdown.unit.isEmpty
                            ? "上课中"
                            : "\(countdown.unit)后开课"
                    )
                    Text(course.name)
                        .font(.callout.weight(.semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                    WidgetChip(text: courseAnchor(course, start: start))
                    if !course.room.isEmpty {
                        Text("教室 \(course.room)")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(2)
                    }
                } else {
                    EmptyHint(text: "近期没有课程安排")
                }
            }
        case .nextClassWide:
            let next = store.snapshot.nextCourse(after: now)
            SectionCard(
                title: widget.title,
                badge: next.map {
                    Formatters.remainingBadge($0.1, now: now, pastLabel: "上课中")
                } ?? "近期",
                badgeColor: AppTheme.warning
            ) {
                if let (course, start) = next {
                    let countdown = Formatters.countdownParts(
                        start,
                        now: now,
                        pastLabel: "上课中"
                    )
                    WidgetWideLayout(
                        primary: {
                            VStack(alignment: .leading, spacing: 4) {
                                MetricText(
                                    value: countdown.value,
                                    caption: countdown.unit.isEmpty
                                        ? "上课中"
                                        : "\(countdown.unit)后开课",
                                    wide: true
                                )
                                Text(course.name)
                                    .font(.callout.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                    .lineLimit(2)
                            }
                        },
                        secondary: {
                            VStack(alignment: .leading, spacing: 5) {
                                if !termWeekLine.isEmpty {
                                    Text(termWeekLine)
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                                WidgetChip(text: courseWhenLine(course, start: start))
                                if !course.room.isEmpty {
                                    Text("教室 \(course.room)")
                                }
                                if !course.teacher.isEmpty {
                                    Text("教师 \(course.teacher)")
                                }
                            }
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    )
                } else {
                    EmptyHint(text: "近期没有课程安排")
                }
            }
        case .campusCardCompact:
            SectionCard(
                title: widget.title,
                badge: store.snapshot.card.needsLogin ? "需登录" : "本月",
                badgeColor: store.snapshot.card.needsLogin ? AppTheme.warning : AppTheme.accent
            ) {
                let card = store.snapshot.card
                MetricText(
                    value: card.needsLogin ? "—" : money(card.balance),
                    caption: card.needsLogin ? "余额 · 元（登录后更新）" : "余额 · 元"
                )
                Text("本月 \(card.transactions.count) 笔交易")
                    .font(.body)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                Text(card.needsLogin ? "登录后同步余额和交易" : "校园卡数据已同步")
                    .font(.caption)
                    .foregroundStyle(card.needsLogin ? AppTheme.warning : AppTheme.success)
            }
        case .campusCardWide:
            SectionCard(
                title: widget.title,
                badge: store.snapshot.card.needsLogin ? "需登录" : "本月",
                badgeColor: store.snapshot.card.needsLogin ? AppTheme.warning : AppTheme.accent
            ) {
                let card = store.snapshot.card
                WidgetWideLayout(
                    primary: {
                        MetricText(
                            value: card.needsLogin ? "—" : money(card.balance),
                            caption: card.needsLogin ? "余额 · 元（登录后更新）" : "余额 · 元",
                            wide: true
                        )
                        Text("本月 \(card.transactions.count) 笔")
                            .font(.caption)
                            .foregroundStyle(AppTheme.accent)
                    },
                    secondary: {
                        VStack(alignment: .leading, spacing: 5) {
                            if card.transactions.isEmpty {
                                Text("暂无最近交易")
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textTertiary)
                            } else {
                                ForEach(card.transactions.prefix(2)) { item in
                                    Text("\(item.time) \(item.place)")
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textPrimary)
                                        .lineLimit(1)
                                    Text(
                                        "\(item.isExpense ? "支出" : "收入") "
                                            + (item.amount.map { "\(signed($0)) 元" } ?? "金额未识别")
                                    )
                                    .font(.caption)
                                    .foregroundStyle(item.isExpense ? AppTheme.warning : AppTheme.success)
                                    .lineLimit(1)
                                }
                            }
                        }
                    }
                )
            }
        case .learningCompact:
            LearningCompactHomeWidget(now: now)
        case .learningWide:
            let candidates = store.learningCandidates(now: now)
            let counts = store.learningCounts(now: now)
            let countdown = Formatters.countdownParts(
                candidates.first?.dueAt,
                now: now,
                pastLabel: candidates.first.map { learningPastLabel($0.kind) } ?? "已结束"
            )
            SectionCard(title: widget.title, badge: "\(counts.total) 项") {
                if let first = candidates.first {
                    WidgetWideLayout(
                        primary: {
                            MetricText(
                                value: countdown.value,
                                caption: countdown.unit,
                                wide: true
                            )
                        },
                        secondary: {
                            VStack(alignment: .leading, spacing: 5) {
                                Text(first.title).lineLimit(1)
                                Text("作业 \(counts.homework) · 签到 \(counts.signIns)")
                                Text("考试 \(counts.exams)")
                                if let second = candidates.dropFirst().first {
                                    Text("随后：\(second.title)").lineLimit(1)
                                }
                            }
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    )
                } else {
                    EmptyHint(text: "暂无待交作业或签到")
                }
            }
        case .examCompact:
            let upcoming = store.snapshot.exams
                .filter { $0.startAt > now }
                .sorted { $0.startAt < $1.startAt }
            SectionCard(
                title: widget.title,
                badge: "\(upcoming.count) 场待考",
                badgeColor: AppTheme.warning
            ) {
                if let exam = upcoming.first {
                    let countdown = Formatters.countdownParts(
                        exam.startAt,
                        now: now,
                        pastLabel: "考试已开始"
                    )
                    MetricText(
                        value: countdown.value,
                        caption: countdown.unit.isEmpty
                            ? countdown.value
                            : "\(countdown.unit)后开考"
                    )
                    Text(exam.course.isEmpty ? "考试" : exam.course)
                        .font(.callout.weight(.semibold))
                        .lineLimit(2)
                    WidgetChip(text: Formatters.dateTime.string(from: exam.startAt))
                    if !exam.location.isEmpty {
                        Text("地点 \(exam.location)")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(2)
                    }
                } else {
                    EmptyHint(text: "暂无待考考试\n同步教务后显示最近安排")
                }
            }
        case .examWide:
            let upcoming = store.snapshot.exams
                .filter { $0.startAt > now }
                .sorted { $0.startAt < $1.startAt }
            SectionCard(
                title: widget.title,
                badge: "\(upcoming.count) 场待考",
                badgeColor: AppTheme.warning
            ) {
                if let exam = upcoming.first {
                    let countdown = Formatters.countdownParts(
                        exam.startAt,
                        now: now,
                        pastLabel: "考试已开始"
                    )
                    WidgetWideLayout(
                        primary: {
                            MetricText(
                                value: countdown.value,
                                caption: countdown.unit.isEmpty
                                    ? countdown.value
                                    : "\(countdown.unit)后开考",
                                wide: true
                            )
                            Text(exam.course.isEmpty ? "考试" : exam.course)
                                .font(.callout.weight(.semibold))
                                .lineLimit(2)
                        },
                        secondary: {
                            VStack(alignment: .leading, spacing: 5) {
                                Text(Formatters.dateTime.string(from: exam.startAt))
                                    .foregroundStyle(AppTheme.accent)
                                let place = [exam.location, exam.type]
                                    .filter { !$0.isEmpty }
                                    .joined(separator: " · ")
                                if !place.isEmpty {
                                    Text(place)
                                }
                                if upcoming.count > 1 {
                                    Text("下一场：\(upcoming[1].course)")
                                        .foregroundStyle(AppTheme.textTertiary)
                                    Text(Formatters.dateTime.string(from: upcoming[1].startAt))
                                        .foregroundStyle(AppTheme.textTertiary)
                                }
                            }
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    )
                } else {
                    EmptyHint(text: "暂无待考考试，同步教务考试后显示最近安排")
                }
            }
        case .gradesCompact:
            SectionCard(title: widget.title, badge: "本学期") {
                MetricText(value: gpaText, caption: "GPA")
                Text("\(store.snapshot.evaluatedScores.count) 门课程")
                    .font(.body)
                    .foregroundStyle(AppTheme.textPrimary)
                Text("\(creditText) 学分")
                    .font(.caption)
                    .foregroundStyle(accent)
            }
        case .gradesWide:
            SectionCard(title: widget.title, badge: "本学期") {
                WidgetWideLayout(
                    primary: {
                        MetricText(
                            value: gpaText,
                            caption: "GPA",
                            wide: true
                        )
                    },
                    secondary: {
                        VStack(alignment: .leading, spacing: 5) {
                            if let best = store.snapshot.evaluatedScores.max(by: { $0.gradePoint < $1.gradePoint }) {
                                Text("最高 \(best.grade) · \(best.course)")
                            }
                            if let lowest = store.snapshot.evaluatedScores.min(by: { $0.gradePoint < $1.gradePoint }) {
                                Text("最低 \(lowest.grade) · \(lowest.course)")
                            }
                        }
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                )
            }
        case .ujingCompact:
            let running = store.snapshot.runningLaundry.flatMap { $0.running ? $0 : nil }
            let latest = store.snapshot.laundry.max(by: { $0.createdAt < $1.createdAt })
            let loggedIn = store.ujingLoggedIn
            SectionCard(
                title: widget.title,
                badge: running != nil ? "运行中" : (loggedIn ? "本月" : "未登录"),
                badgeColor: running != nil ? AppTheme.success : AppTheme.accent
            ) {
                MetricText(
                    value: running.map { countdown($0.estimatedEnd) }
                        ?? latest?.kind.rawValue
                        ?? (loggedIn ? "无记录" : "未登录"),
                    caption: running.map { "预计剩余 · \($0.kind.rawValue)" }
                        ?? (latest.map { $0.title.isEmpty ? "最近一次使用" : $0.title }
                            ?? (loggedIn ? "最近一次使用" : "登录后查看 U净")),
                    color: running != nil ? AppTheme.success : AppTheme.textPrimary
                )
                if let running {
                    let place = [running.storeName, running.deviceNo]
                        .filter { !$0.isEmpty }
                        .joined(separator: " · ")
                    Text(place.isEmpty ? "\(running.kind.rawValue)订单" : place)
                        .font(.caption)
                        .foregroundStyle(accent)
                        .lineLimit(2)
                    ProgressView(
                        value: Double(running.remainSeconds),
                        total: Double(max(1, running.workMinutes * 60))
                    )
                    .tint(AppTheme.success)
                } else {
                    Text(loggedIn ? "最近 30 天 \(store.snapshot.laundry.count) 条记录" : "登录后同步 U净记录")
                        .font(.caption)
                        .foregroundStyle(loggedIn ? accent : AppTheme.warning)
                        .lineLimit(2)
                }
                Text(
                    latest.map {
                        "\($0.kind.rawValue) · \(Formatters.dateTime.string(from: $0.createdAt))"
                    } ?? "暂无 U净记录"
                )
                .font(.caption)
                .foregroundStyle(AppTheme.textTertiary)
                .lineLimit(1)
            }
        case .ujingWide:
            let running = store.snapshot.runningLaundry.flatMap { $0.running ? $0 : nil }
            let loggedIn = store.ujingLoggedIn
            let latest = store.snapshot.laundry.max(by: { $0.createdAt < $1.createdAt })
            SectionCard(
                title: widget.title,
                badge: running != nil ? "运行中" : (loggedIn ? "本月" : "未登录"),
                badgeColor: running != nil ? AppTheme.success : AppTheme.accent
            ) {
                WidgetWideLayout(
                    primary: {
                        if let running {
                            MetricText(
                                value: countdown(running.estimatedEnd),
                                caption: "预计剩余 · \(running.kind.rawValue)",
                                color: AppTheme.success,
                                wide: true
                            )
                        } else {
                            MetricText(
                                value: money(store.thisMonthLaundrySpend),
                                caption: loggedIn ? "本月花费" : "登录后查看",
                                wide: true
                            )
                        }
                        if let running {
                            let place = [running.storeName, running.deviceNo]
                                .filter { !$0.isEmpty }
                                .joined(separator: " · ")
                            Text(place.isEmpty ? "\(running.kind.rawValue)订单" : place)
                                .font(.caption)
                                .foregroundStyle(accent)
                                .lineLimit(2)
                        } else {
                            Text("最近 30 天 \(store.snapshot.laundry.count) 条记录")
                                .font(.caption)
                                .foregroundStyle(accent)
                        }
                    },
                    secondary: {
                        VStack(alignment: .leading, spacing: 5) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                let records = store.snapshot.laundry.filter { $0.kind == kind }
                                let total = records.compactMap(\.amount).reduce(0, +)
                                Text("\(kind.rawValue) \(records.count) 次 · \(money(total))")
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            Text(
                                latest.map { "最近：\($0.kind.rawValue) · \($0.title)" }
                                    ?? "暂无 U净记录"
                            )
                            .foregroundStyle(AppTheme.textTertiary)
                        }
                        .font(.caption)
                    }
                )
            }
        }
    }

    private func money(_ value: Double) -> String {
        String(format: "¥%.2f", value)
    }

    private func signed(_ value: Double?) -> String {
        guard let value else { return "金额未识别" }
        return String(format: "%+.2f 元", value)
    }

    private func countdown(_ date: Date) -> String {
        let seconds = max(0, Int(date.timeIntervalSinceNow))
        let hours = seconds / 3_600
        let minutes = seconds % 3_600 / 60
        return hours > 0 ? String(format: "%d:%02d:%02d", hours, minutes, seconds % 60) : String(format: "%02d:%02d", minutes, seconds % 60)
    }
}

private struct LearningCompactHomeWidget: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let now: Date
    @State private var rotation = 0

    var body: some View {
        // Android `LearningCompactWidget`：首页小卡只展示最近截止的作业，不展示签到/考试。
        let allCandidates = store.learningCandidates(now: now)
        let homeworkOnly = allCandidates.filter { $0.kind == .homework }
        let candidates = homeworkOnly.isEmpty ? allCandidates : homeworkOnly
        let selected = candidates.isEmpty
            ? nil
            : candidates[rotation % candidates.count]

        ZStack {
            SectionCard(
                title: "学习通",
                badge: selected.map { learningBadgeLabel($0.kind) }
                    ?? (candidates.isEmpty ? "0 项" : "\(candidates.count) 项"),
                badgeColor: AppTheme.warning
            ) {
                if let selected {
                    let countdown = Formatters.countdownParts(
                        selected.dueAt,
                        now: now,
                        pastLabel: learningPastLabel(selected.kind)
                    )
                    MetricText(
                        value: countdown.value,
                        caption: countdown.unit.isEmpty
                            ? learningPastLabel(selected.kind)
                            : "\(countdown.unit)后截止"
                    )
                    Text(selected.title)
                        .font(.app(16, weight: .semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                    Text(selected.course)
                        .font(.app(12))
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(2)
                    if let due = selected.dueAt {
                        WidgetChip(
                            text: "\(learningDeadlinePrefix(selected.kind)) \(Formatters.dateTime.string(from: due))",
                            color: AppTheme.warning
                        )
                    }
                } else {
                    EmptyHint(text: "暂无即将到期事项")
                }
            }
            .id(selected?.id)
            .transition(RotationMotion.transition(reduceMotion: reduceMotion))
        }
        .animation(
            reduceMotion
                ? nil
                : .timingCurve(0.2, 0, 0, 1, duration: RotationMotion.duration),
            value: rotation
        )
        .task(id: candidates.map(\.id)) {
            rotation = 0
            guard candidates.count > 1 else { return }
            while !Task.isCancelled {
                do {
                    try await Task.sleep(
                        nanoseconds: RotationMotion.intervalNanoseconds
                    )
                } catch {
                    return
                }
                rotation = (rotation + 1) % candidates.count
            }
        }
    }
}

private func learningPastLabel(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: "已截止"
    case .signIn: "签到已结束"
    case .exam: "考试已开始"
    }
}

/// Android `LearningCompactWidget` 右上角徽标 = 当前轮换事项的类型名。
private func learningBadgeLabel(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: "作业"
    case .signIn: "签到"
    case .exam: "考试"
    }
}

/// Android `LearningCompactWidget` 的倒计时徽标：「1天1小时后截止」。
private func learningCountdownLabel(_ task: LearningTask, now: Date) -> String {
    guard let dueAt = task.dueAt else { return "截止时间待确认" }
    let seconds = Int(dueAt.timeIntervalSince(now))
    if seconds <= 0 { return learningPastLabel(task.kind) }
    let days = seconds / 86_400
    let hours = seconds % 86_400 / 3_600
    let minutes = seconds % 3_600 / 60
    let suffix = task.kind == .homework ? "截止" : "到期"
    if days > 0 { return "\(days)天\(hours)小时后\(suffix)" }
    if hours > 0 { return "\(hours)小时\(minutes)分后\(suffix)" }
    return "\(minutes)分钟后\(suffix)"
}

private func learningDeadlinePrefix(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: "截止"
    case .signIn: "结束"
    case .exam: "开始"
    }
}

private func learningDeadlineLabel(_ task: LearningTask) -> String {
    guard let dueAt = task.dueAt else { return "截止时间待确认" }
    let prefix: String
    switch task.kind {
    case .homework: prefix = "截止"
    case .signIn: prefix = "结束"
    case .exam: prefix = "开始"
    }
    return "\(prefix) \(Formatters.dateTime.string(from: dueAt))"
}

private struct WidgetPickerView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("点击预览添加；半屏与整行组件使用不同布局。")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)

                    ForEach(HomeWidgetCategory.allCases) { category in
                        let widgets = HomeWidgetKind.allCases.filter {
                            $0.category == category
                        }
                        let compactWidgets = widgets.filter { $0.span == .compact }
                        let wideWidgets = widgets.filter { $0.span == .wide }
                        Text(category.title)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)

                        LazyVGrid(
                            columns: [
                                GridItem(.flexible(), spacing: 10),
                                GridItem(.flexible(), spacing: 10)
                            ],
                            spacing: 10
                        ) {
                            ForEach(compactWidgets) { widget in
                                WidgetPickerCard(
                                    widget: widget,
                                    added: store.homeWidgets.contains(widget)
                                ) {
                                    withAnimation(
                                        reduceMotion
                                            ? nil
                                            : .timingCurve(
                                                0.2, 0, 0, 1,
                                                duration: DesignTokens.Motion.appear
                                            )
                                    ) {
                                        store.addWidget(widget)
                                    }
                                }
                                .environmentObject(store)
                                .environmentObject(appearance)
                            }
                        }

                        ForEach(wideWidgets) { widget in
                            WidgetPickerCard(
                                widget: widget,
                                added: store.homeWidgets.contains(widget)
                            ) {
                                withAnimation(
                                    reduceMotion
                                        ? nil
                                        : .timingCurve(
                                            0.2, 0, 0, 1,
                                            duration: DesignTokens.Motion.appear
                                        )
                                ) {
                                    store.addWidget(widget)
                                }
                            }
                            .environmentObject(store)
                            .environmentObject(appearance)
                        }
                    }
                }
                .padding(GeneratedDesignTokens.Space.md)
            }
            .appScreen(standalone: true)
            .navigationTitle("添加首页组件")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
        }
    }
}

private struct WidgetPickerCard: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.colorScheme) private var colorScheme
    @ScaledMetric(relativeTo: .body) private var widePreviewHeight: CGFloat = 196
    @ScaledMetric(relativeTo: .body) private var compactPreviewHeight: CGFloat = 212
    let widget: HomeWidgetKind
    let added: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 7) {
                WidgetContentView(widget: widget, now: Date())
                    .homeWidgetCategory(widget.category)
                    .frame(height: widget.span == .wide ? widePreviewHeight : compactPreviewHeight)
                    .allowsHitTesting(false)

                HStack {
                    Text(widget.span == .wide ? "整行组件" : "半屏组件")
                        .font(.caption2)
                        .foregroundStyle(AppTheme.textSecondary)
                    Spacer()
                    Image(systemName: added ? "checkmark.circle.fill" : "plus.circle.fill")
                        .foregroundStyle(added ? AppTheme.success : AppTheme.accent)
                }
            }
            .padding(GeneratedDesignTokens.Space.xs)
            .background {
                let mode = appearance.settings.appearanceMode.themeMode(
                    systemDark: colorScheme == .dark
                )
                let palette = AppPalette.resolve(appearance.settings, mode: mode)
                let spec = surfaceSpec(
                    .entryTile,
                    appearance: appearance,
                    palette: palette,
                    mode: mode
                )
                RoundedRectangle(cornerRadius: spec.cornerRadius)
                    .fill(
                        LinearGradient(
                            colors: spec.colors,
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
                    .opacity(spec.surfaceOpacity)
            }
            .overlay {
                RoundedRectangle(cornerRadius: DesignTokens.Radius.entryTile)
                    .stroke(added ? AppTheme.success : AppTheme.divider, lineWidth: 1)
            }
        }
        .buttonStyle(.plain)
        .disabled(added)
        .opacity(added ? 0.62 : 1)
        .accessibilityLabel("\(widget.title)，\(widget.span == .wide ? "整行组件" : "半屏组件")")
    }
}
