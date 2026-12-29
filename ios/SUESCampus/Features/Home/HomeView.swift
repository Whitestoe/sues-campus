import SwiftUI
import UIKit
import UniformTypeIdentifiers

/// 首页组件列数策略：xxxLarge 及辅助功能字号下改为单列，让紧凑组件占满整行，
/// 避免两列并排把标题/主数值压窄裁切。
enum HomeWidgetLayoutPolicy {
    static func columnCount(baseColumns: Int, dynamicTypeSize: DynamicTypeSize) -> Int {
        if dynamicTypeSize == .xxxLarge || dynamicTypeSize.isAccessibilitySize {
            return 1
        }
        return max(1, baseColumns)
    }

    /// 辅助功能字号下首页编辑栏的两个按钮纵向堆叠，标题不被挤成多行。
    static func stacksEditingActions(for dynamicTypeSize: DynamicTypeSize) -> Bool {
        dynamicTypeSize.isAccessibilitySize
    }
}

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
            let baseColumns = GeneratedDesignTokens.Layout.homeColumns(contentWidth: contentWidth)
            let columns = HomeWidgetLayoutPolicy.columnCount(
                baseColumns: baseColumns,
                dynamicTypeSize: dynamicTypeSize
            )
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
                    HStack(alignment: .top, spacing: GeneratedDesignTokens.Space.gridGap) {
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
                    Text("拖到这里移到末尾")
                        .font(.caption2)
                        .foregroundStyle(AppTheme.textTertiary)
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, minHeight: 58)
                        .padding(.horizontal, 12)
                        .background {
                            RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.lg)
                                .strokeBorder(
                                    AppTheme.accent.opacity(0.34),
                                    style: StrokeStyle(lineWidth: 1, dash: [5, 5])
                                )
                        }
                        .contentShape(Rectangle())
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
                    SectionCard(title: L10n.text("首页还没有模块"), variant: .outlined) {
                        Text(
                            store.homeEditing
                                ? L10n.text("点击屏幕下方的“添加模块”开始配置。")
                                : L10n.text("点击右上角“布局”，再添加需要的模块。")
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
                Group {
                    if HomeWidgetLayoutPolicy.stacksEditingActions(for: dynamicTypeSize) {
                        VStack(spacing: 10) {
                            editingBarButtons
                        }
                    } else {
                        HStack(spacing: 10) {
                            editingBarButtons
                        }
                    }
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
                let current = Date()
                now = current
                let nextTick = HomeClock.nextMinuteBoundary(after: current)
                do {
                    try await Task.sleep(
                        for: .seconds(max(0.05, nextTick.timeIntervalSince(current)))
                    )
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

    @ViewBuilder
    private var editingBarButtons: some View {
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
    private func widgetSizedContent(widget: HomeWidgetKind, height: CGFloat) -> some View {
        // 紧凑卡允许内容把卡片撑高（minHeight），元信息换行时不再裁切；
        // 整行卡内部是 GeometryReader，需要明确的 proposal，继续用固定高度保持原有宽版布局。
        if widget.span == .wide {
            WidgetContentView(widget: widget, now: now)
                .frame(height: height)
        } else {
            WidgetContentView(widget: widget, now: now)
                .environment(\.cardMinHeight, height)
                .frame(minHeight: height, alignment: .top)
        }
    }

    @ViewBuilder
    private func widgetCell(_ widget: HomeWidgetKind, height: CGFloat) -> some View {
        let isDragging = draggingWidget == widget
        let cell = ZStack(alignment: .topTrailing) {
            widgetSizedContent(widget: widget, height: height)
                .homeWidgetCategory(widget.category)
                .contentShape(Rectangle())
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isButton)
                .accessibilityHint(L10n.text("打开对应页面"))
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
                .accessibilityLabel(L10n.format("删除%@组件", widget.title))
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
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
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
            day = L10n.text("今天")
        } else if let tomorrow = calendar.date(byAdding: .day, value: 1, to: now),
                  calendar.isDate(start, inSameDayAs: tomorrow) {
            day = L10n.text("明天")
        } else {
            day = start.formatted(
                .dateTime.month().day().locale(Locale.current)
            )
        }
        return L10n.format("%@ · %@ - %@", day, course.startTime, course.endTime)
    }

    /// Android `HomeWidgetSelectors`：下一节课右列第一行「学期 · 第 N 周」。
    private var termWeekLine: String {
        let week = store.snapshot.currentWeek
        let semester = store.snapshot.semester
        guard !semester.isEmpty else {
            return week > 0 ? L10n.format("第 %lld 周", week) : ""
        }
        return week > 0 ? L10n.format("%@ · 第 %lld 周", semester, week) : semester
    }

    /// Android 下一节课卡片：`明天 · 13:20 - 14:40 · 6~7节`。
    private func courseWhenLine(_ course: CourseEntry, start: Date) -> String {
        let anchor = courseAnchor(course, start: start)
        guard course.startPeriod > 0, course.endPeriod >= course.startPeriod else { return anchor }
        return L10n.format("%@ · %lld~%lld节", anchor, course.startPeriod, course.endPeriod)
    }

    var body: some View {
        switch widget {
        case .nextClassCompact:            let next = store.snapshot.nextCourse(after: now)
            SectionCard(
                title: widget.title,
                badge: next.map {
                    Formatters.remainingBadge($0.1, now: now, pastLabel: L10n.text("上课中"))
                } ?? L10n.text("近期"),
                badgeColor: AppTheme.warning,
                variant: .standard
            ) {
                if let (course, start) = next {
                    let countdown = Formatters.countdownParts(
                        start,
                        now: now,
                        pastLabel: L10n.text("上课中")
                    )
                    MetricText(
                        value: countdown.value,
                        caption: countdown.unit.isEmpty
                            ? L10n.text("上课中")
                            : L10n.format("%@后开课", countdown.unit)
                    )
                    Text(course.name)
                        .font(.callout.weight(.semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                    WidgetChip(text: courseAnchor(course, start: start))
                    if !course.room.isEmpty {
                        Text(L10n.format("教室 %@", course.room))
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(2)
                    }
                } else {
                    EmptyHint(text: L10n.text("近期没有课程安排"))
                }
            }
        case .nextClassWide:
            let next = store.snapshot.nextCourse(after: now)
            SectionCard(
                title: widget.title,
                badge: next.map {
                    Formatters.remainingBadge($0.1, now: now, pastLabel: L10n.text("上课中"))
                } ?? L10n.text("近期"),
                badgeColor: AppTheme.warning,
                variant: .standard
            ) {
                if let (course, start) = next {
                    let countdown = Formatters.countdownParts(
                        start,
                        now: now,
                        pastLabel: L10n.text("上课中")
                    )
                    WidgetWideLayout(
                        primary: {
                            VStack(alignment: .leading, spacing: 4) {
                                MetricText(
                                    value: countdown.value,
                                    caption: countdown.unit.isEmpty
                                        ? L10n.text("上课中")
                                        : L10n.format("%@后开课", countdown.unit),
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
                                    Text(L10n.format("教室 %@", course.room))
                                }
                                if !course.teacher.isEmpty {
                                    Text(L10n.format("教师 %@", course.teacher))
                                }
                            }
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    )
                } else {
                    EmptyHint(text: L10n.text("近期没有课程安排"))
                }
            }
        case .campusCardCompact:
            SectionCard(
                title: widget.title,
                badge: store.snapshot.card.needsLogin ? L10n.text("需登录") : L10n.text("本月"),
                badgeColor: store.snapshot.card.needsLogin ? AppTheme.warning : AppTheme.accent,
                variant: .primary
            ) {
                let card = store.snapshot.card
                MetricText(
                    value: card.needsLogin ? "—" : money(card.balance),
                    caption: card.needsLogin ? L10n.text("余额 · 元（登录后更新）") : L10n.text("余额 · 元")
                )
                Text(L10n.format("本月 %lld 笔交易", card.transactions.count))
                    .font(.body)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                Text(card.needsLogin ? L10n.text("登录后同步余额和交易") : L10n.text("校园卡数据已同步"))
                    .font(.caption)
                    .foregroundStyle(card.needsLogin ? AppTheme.warning : AppTheme.success)
            }
        case .campusCardWide:
            SectionCard(
                title: widget.title,
                badge: store.snapshot.card.needsLogin ? L10n.text("需登录") : L10n.text("本月"),
                badgeColor: store.snapshot.card.needsLogin ? AppTheme.warning : AppTheme.accent,
                variant: .primary
            ) {
                let card = store.snapshot.card
                WidgetWideLayout(
                    primary: {
                        MetricText(
                            value: card.needsLogin ? "—" : money(card.balance),
                            caption: card.needsLogin ? L10n.text("余额 · 元（登录后更新）") : L10n.text("余额 · 元"),
                            wide: true
                        )
                        Text(L10n.format("本月 %lld 笔", card.transactions.count))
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
                                    Text(L10n.format("%@ %@", item.time, item.place))
                                        .font(.caption)
                                        .foregroundStyle(AppTheme.textPrimary)
                                        .lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
                                    Text(
                                        L10n.format(
                                            "%@ %@",
                                            item.isExpense ? L10n.text("支出") : L10n.text("收入"),
                                            item.amount.map { signed($0) } ?? L10n.text("金额未识别")
                                        )
                                    )
                                    .font(.caption)
                                    .foregroundStyle(item.isExpense ? AppTheme.warning : AppTheme.success)
                                    .lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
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
                pastLabel: candidates.first.map { learningPastLabel($0.kind) } ?? L10n.text("已结束")
            )
            SectionCard(title: widget.title, badge: L10n.format("%lld 项", counts.total), variant: .standard) {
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
                                Text(first.title).lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
                                Text(L10n.format("作业 %lld · 签到 %lld", counts.homework, counts.signIns))
                                Text(L10n.format("考试 %lld", counts.exams))
                                if let second = candidates.dropFirst().first {
                                    Text(L10n.format("随后：%@", second.title)).lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
                                }
                            }
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                        }
                    )
                } else {
                    EmptyHint(text: L10n.text("暂无待交作业或签到"))
                }
            }
        case .examCompact:
            let upcoming = store.snapshot.exams
                .filter { $0.startAt > now }
                .sorted { $0.startAt < $1.startAt }
            SectionCard(
                title: widget.title,
                badge: L10n.format("%lld 场待考", upcoming.count),
                badgeColor: AppTheme.warning,
                variant: .standard
            ) {
                if let exam = upcoming.first {
                    let countdown = Formatters.countdownParts(
                        exam.startAt,
                        now: now,
                        pastLabel: L10n.text("考试已开始")
                    )
                    MetricText(
                        value: countdown.value,
                        caption: countdown.unit.isEmpty
                            ? countdown.value
                            : L10n.format("%@后开考", countdown.unit)
                    )
                    Text(exam.course.isEmpty ? L10n.text("考试") : exam.course)
                        .font(.callout.weight(.semibold))
                        .lineLimit(2)
                    WidgetChip(text: Formatters.dateTime.string(from: exam.startAt))
                    if !exam.location.isEmpty {
                        Text(L10n.format("地点 %@", exam.location))
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(2)
                    }
                } else {
                    EmptyHint(text: L10n.text("暂无待考考试\n同步教务后显示最近安排"))
                }
            }
        case .examWide:
            let upcoming = store.snapshot.exams
                .filter { $0.startAt > now }
                .sorted { $0.startAt < $1.startAt }
            SectionCard(
                title: widget.title,
                badge: L10n.format("%lld 场待考", upcoming.count),
                badgeColor: AppTheme.warning,
                variant: .standard
            ) {
                if let exam = upcoming.first {
                    let countdown = Formatters.countdownParts(
                        exam.startAt,
                        now: now,
                        pastLabel: L10n.text("考试已开始")
                    )
                    WidgetWideLayout(
                        primary: {
                            MetricText(
                                value: countdown.value,
                                caption: countdown.unit.isEmpty
                                    ? countdown.value
                                    : L10n.format("%@后开考", countdown.unit),
                                wide: true
                            )
                            Text(exam.course.isEmpty ? L10n.text("考试") : exam.course)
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
                                    Text(L10n.format("下一场：%@", upcoming[1].course))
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
                    EmptyHint(text: L10n.text("暂无待考考试，同步教务考试后显示最近安排"))
                }
            }
        case .gradesCompact:
            SectionCard(title: widget.title, badge: L10n.text("本学期"), variant: .tonal) {
                MetricText(value: gpaText, caption: "GPA")
                Text(L10n.format("%lld 门课程", store.snapshot.evaluatedScores.count))
                    .font(.body)
                    .foregroundStyle(AppTheme.textPrimary)
                Text(L10n.format("%@ 学分", creditText))
                    .font(.caption)
                    .foregroundStyle(accent)
            }
        case .gradesWide:
            SectionCard(title: widget.title, badge: L10n.text("本学期"), variant: .tonal) {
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
                                Text(L10n.format("最高 %@ · %@", best.grade, best.course))
                            }
                            if let lowest = store.snapshot.evaluatedScores.min(by: { $0.gradePoint < $1.gradePoint }) {
                                Text(L10n.format("最低 %@ · %@", lowest.grade, lowest.course))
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
                badge: running != nil ? L10n.text("运行中") : (loggedIn ? L10n.text("本月") : L10n.text("未登录")),
                badgeColor: running != nil ? AppTheme.success : AppTheme.accent,
                variant: .standard
            ) {
                if let running {
                    RunningLaundryMetric(running: running, now: now)
                } else {
                    MetricText(
                        value: latest.map { L10n.text($0.kind.rawValue) } ?? (loggedIn ? L10n.text("无记录") : L10n.text("未登录")),
                        caption: latest.map { $0.title.isEmpty ? L10n.text("最近一次使用") : $0.title }
                            ?? (loggedIn ? L10n.text("最近一次使用") : L10n.text("登录后查看 U净")),
                        color: AppTheme.textPrimary
                    )
                }
                if let running {
                    let place = [running.storeName, running.deviceNo]
                        .filter { !$0.isEmpty }
                        .joined(separator: " · ")
                    Text(place.isEmpty ? L10n.format("%@订单", L10n.text(running.kind.rawValue)) : place)
                        .font(.caption)
                        .foregroundStyle(accent)
                        .lineLimit(2)
                    ProgressView(
                        value: Double(running.remainSeconds),
                        total: Double(max(1, running.workMinutes * 60))
                    )
                    .tint(AppTheme.success)
                } else {
                    Text(loggedIn ? L10n.format("最近 30 天 %lld 条记录", store.snapshot.laundry.count) : L10n.text("登录后同步 U净记录"))
                        .font(.caption)
                        .foregroundStyle(loggedIn ? accent : AppTheme.warning)
                        .lineLimit(2)
                }
                Text(
                    latest.map {
                        L10n.format("%@ · %@", L10n.text($0.kind.rawValue), Formatters.dateTime.string(from: $0.createdAt))
                    } ?? L10n.text("暂无 U净记录")
                )
                .font(.caption)
                .foregroundStyle(AppTheme.textTertiary)
                .lineLimit(2)
            }
        case .ujingWide:
            let running = store.snapshot.runningLaundry.flatMap { $0.running ? $0 : nil }
            let loggedIn = store.ujingLoggedIn
            let latest = store.snapshot.laundry.max(by: { $0.createdAt < $1.createdAt })
            SectionCard(
                title: widget.title,
                badge: running != nil ? L10n.text("运行中") : (loggedIn ? L10n.text("本月") : L10n.text("未登录")),
                badgeColor: running != nil ? AppTheme.success : AppTheme.accent,
                variant: .standard
            ) {
                WidgetWideLayout(
                    primary: {
                        if let running {
                            RunningLaundryMetric(running: running, now: now, wide: true)
                        } else {
                            MetricText(
                                value: money(store.thisMonthLaundrySpend),
                                caption: loggedIn ? L10n.text("本月花费") : L10n.text("登录后查看"),
                                wide: true
                            )
                        }
                        if let running {
                            let place = [running.storeName, running.deviceNo]
                                .filter { !$0.isEmpty }
                                .joined(separator: " · ")
                            Text(place.isEmpty ? L10n.format("%@订单", L10n.text(running.kind.rawValue)) : place)
                                .font(.caption)
                                .foregroundStyle(accent)
                                .lineLimit(2)
                        } else {
                            Text(L10n.format("最近 30 天 %lld 条记录", store.snapshot.laundry.count))
                                .font(.caption)
                                .foregroundStyle(accent)
                        }
                    },
                    secondary: {
                        VStack(alignment: .leading, spacing: 5) {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                let records = store.snapshot.laundry.filter { $0.kind == kind }
                                let total = records.compactMap(\.amount).reduce(0, +)
                                Text(L10n.format("%@ %lld 次 · %@", L10n.text(kind.rawValue), records.count, money(total)))
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            Text(
                                latest.map { L10n.format("最近：%@ · %@", L10n.text($0.kind.rawValue), $0.title) }
                                    ?? L10n.text("暂无 U净记录")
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
        guard let value else { return L10n.text("金额未识别") }
        return L10n.format("%+.2f 元", value)
    }

}

/// 运行中的 U净订单是首页唯一显示到秒的模块。
/// 把秒级时钟限制在这个指标内部，而不是驱动整个首页重算。
private struct RunningLaundryMetric: View {
    let running: LaundryOrder
    let now: Date
    var wide = false

    var body: some View {
        TimelineView(.periodic(from: now, by: 1)) { context in
            MetricText(
                value: HomeClock.countdownText(to: running.estimatedEnd, from: context.date),
                caption: L10n.format("预计剩余 · %@", L10n.text(running.kind.rawValue)),
                color: AppTheme.success,
                wide: wide
            )
        }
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
                title: L10n.text("学习通"),
                badge: selected.map { learningBadgeLabel($0.kind) }
                    ?? (candidates.isEmpty ? L10n.text("0 项") : L10n.format("%lld 项", candidates.count)),
                badgeColor: AppTheme.warning,
                variant: .standard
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
                            : L10n.format("%@后截止", countdown.unit)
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
                            text: L10n.format("%@ %@", learningDeadlinePrefix(selected.kind), Formatters.dateTime.string(from: due)),
                            color: AppTheme.warning
                        )
                    }
                } else {
                    EmptyHint(text: L10n.text("暂无即将到期事项"))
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

/// 首页分钟级时钟的纯函数：避免整个首页为了分钟级展示每秒重算。
enum HomeClock {
    /// 下一个整分钟边界。以 `calendar` 的分钟起点为基准，避免 sleep 漂移累积。
    static func nextMinuteBoundary(after date: Date, calendar: Calendar = .current) -> Date {
        let minuteStart = calendar.dateInterval(of: .minute, for: date)?.start ?? date
        return minuteStart.addingTimeInterval(60)
    }

    /// U净运行中订单的 `H:MM:SS` / `MM:SS` 倒计时，统一使用 `now` 以便测试。
    static func countdownText(to date: Date, from now: Date) -> String {
        let seconds = max(0, Int(date.timeIntervalSince(now)))
        let hours = seconds / 3_600
        let minutes = seconds % 3_600 / 60
        if hours > 0 {
            return String(format: "%d:%02d:%02d", hours, minutes, seconds % 60)
        }
        return String(format: "%02d:%02d", minutes, seconds % 60)
    }
}

private func learningPastLabel(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: L10n.text("已截止")
    case .signIn: L10n.text("签到已结束")
    case .exam: L10n.text("考试已开始")
    }
}

/// Android `LearningCompactWidget` 右上角徽标 = 当前轮换事项的类型名。
private func learningBadgeLabel(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: L10n.text("作业")
    case .signIn: L10n.text("签到")
    case .exam: L10n.text("考试")
    }
}

/// Android `LearningCompactWidget` 的倒计时徽标：「1天1小时后截止」。
private func learningCountdownLabel(_ task: LearningTask, now: Date) -> String {
    guard let dueAt = task.dueAt else { return L10n.text("截止时间待确认") }
    let seconds = Int(dueAt.timeIntervalSince(now))
    if seconds <= 0 { return learningPastLabel(task.kind) }
    let days = seconds / 86_400
    let hours = seconds % 86_400 / 3_600
    let minutes = seconds % 3_600 / 60
    let suffix = task.kind == .homework ? L10n.text("截止") : L10n.text("到期")
    if days > 0 { return L10n.format("%lld天%lld小时后%@", days, hours, suffix) }
    if hours > 0 { return L10n.format("%lld小时%lld分后%@", hours, minutes, suffix) }
    return L10n.format("%lld分钟后%@", minutes, suffix)
}

private func learningDeadlinePrefix(_ kind: LearningKind) -> String {
    switch kind {
    case .homework: L10n.text("截止")
    case .signIn: L10n.text("结束")
    case .exam: L10n.text("开始")
    }
}

private func learningDeadlineLabel(_ task: LearningTask) -> String {
    guard let dueAt = task.dueAt else { return L10n.text("截止时间待确认") }
    let prefix: String
    switch task.kind {
    case .homework: prefix = L10n.text("截止")
    case .signIn: prefix = L10n.text("结束")
    case .exam: prefix = L10n.text("开始")
    }
    return L10n.format("%@ %@", prefix, Formatters.dateTime.string(from: dueAt))
}

private struct WidgetPickerView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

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
                            columns: Array(
                                repeating: GridItem(.flexible(), spacing: 10),
                                count: HomeWidgetLayoutPolicy.columnCount(
                                    baseColumns: 2,
                                    dynamicTypeSize: dynamicTypeSize
                                )
                            ),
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
                    Text(widget.span == .wide ? L10n.text("整行组件") : L10n.text("半屏组件"))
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
        .accessibilityLabel(L10n.format("%@，%@", widget.title, widget.span == .wide ? L10n.text("整行组件") : L10n.text("半屏组件")))
    }
}
