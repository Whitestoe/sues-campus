import SwiftUI
import UniformTypeIdentifiers

struct HomeView: View {
    @EnvironmentObject private var store: AppStore
    @State private var editing = false
    @State private var showingPicker = false
    @State private var draggingWidget: HomeWidgetKind?

    var body: some View {
        GeometryReader { proxy in
            let columns = adaptiveColumns(for: proxy.size.width)
            ScrollView {
                VStack(spacing: 12) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("即时信息")
                            .font(.title2.weight(.bold))
                        Text("第 \(store.snapshot.currentWeek) 周 · 下拉刷新校园卡和 U净")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    Spacer()
                    Button(editing ? "完成" : "布局") {
                        editing.toggle()
                    }
                    .font(.caption.weight(.semibold))
                    .buttonStyle(.bordered)
                    .tint(AppTheme.accent)
                }

                if store.isDemoData {
                    HStack(spacing: 8) {
                        Image(systemName: "sparkles")
                        Text("当前为演示数据；接入账户后可替换为真实教务、校园卡和 U净数据。")
                            .font(.caption)
                    }
                    .foregroundStyle(AppTheme.gold)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(AppTheme.gold.opacity(0.09), in: RoundedRectangle(cornerRadius: 14))
                }

                ForEach(Array(widgetRows(columns: columns).enumerated()), id: \.offset) { _, row in
                    HStack(spacing: 12) {
                        ForEach(row) { widget in
                            widgetCell(widget)
                                .frame(maxWidth: .infinity)
                        }
                    }
                }

                if store.homeWidgets.isEmpty {
                    EmptyHint(text: "首页还没有组件")
                }

                if editing {
                    Text("长按组件拖动排序；点击右上角 X 删除")
                        .font(.caption2)
                        .foregroundStyle(AppTheme.textTertiary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Button {
                        showingPicker = true
                    } label: {
                        Label("添加组件", systemImage: "plus")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(AppTheme.accent)
                }
            }
                .padding(16)
                .padding(.bottom, 24)
            }
            .refreshable {
                if store.campusLoggedIn {
                    await store.refreshCampusCard()
                }
                if store.ujingLoggedIn {
                    await store.refreshUjing()
                }
            }
        }
        .appScreen()
        .sheet(isPresented: $showingPicker) {
            WidgetPickerView()
                .environmentObject(store)
                .presentationDetents([.medium, .large])
        }
    }

    private func adaptiveColumns(for width: CGFloat) -> Int {
        if width >= 900 { return 4 }
        if width >= 700 { return 3 }
        return 2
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
    private func widgetCell(_ widget: HomeWidgetKind) -> some View {
        let cell = ZStack(alignment: .topTrailing) {
            WidgetContentView(widget: widget)
                .frame(height: 176)
                .contentShape(Rectangle())
                .onTapGesture {
                    guard !editing else { return }
                    store.navigate(targetPage(for: widget))
                }

            if editing {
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
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(.white)
                    }
                }
                .buttonStyle(.plain)
                .padding(5)
                .accessibilityLabel("删除\(widget.title)组件")
            }
        }

        if editing {
            cell
                .onDrag {
                    draggingWidget = widget
                    return NSItemProvider(object: widget.rawValue as NSString)
                }
                .onDrop(
                    of: [UTType.text],
                    delegate: HomeWidgetDropDelegate(
                        target: widget,
                        source: { draggingWidget },
                        move: { source, target in
                            store.moveWidget(from: source, to: target)
                        },
                        finish: {
                            draggingWidget = nil
                        }
                    )
                )
        } else {
            cell
        }
    }

    private func targetPage(for widget: HomeWidgetKind) -> AppPage {
        switch widget {
        case .nextClassCompact, .nextClassWide: .schedule
        case .campusCardCompact, .campusCardWide: .account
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
    let move: (HomeWidgetKind, HomeWidgetKind) -> Void
    let finish: () -> Void

    func dropEntered(info: DropInfo) {
        guard let source = source(), source != target else { return }
        move(source, target)
    }

    func performDrop(info: DropInfo) -> Bool {
        finish()
        return true
    }

    func dropExited(info: DropInfo) {
        if source() == nil {
            finish()
        }
    }
}

private struct WidgetContentView: View {
    @EnvironmentObject private var store: AppStore
    let widget: HomeWidgetKind

    var body: some View {
        switch widget {
        case .nextClassCompact:
            SectionCard(title: widget.title, badge: "下一件") {
                if let (course, start) = store.nextCourse {
                    MetricText(value: Formatters.relative(start), caption: course.name)
                    Text("\(course.room) · \(course.startTime)–\(course.endTime)")
                        .font(.caption)
                        .foregroundStyle(AppTheme.accent)
                        .lineLimit(1)
                } else {
                    EmptyHint(text: "近期没有课程安排")
                }
            }
        case .nextClassWide:
            SectionCard(title: widget.title, badge: "15 分钟前提醒") {
                if let (course, start) = store.nextCourse {
                    HStack(spacing: 12) {
                        MetricText(value: Formatters.relative(start), caption: course.name)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        VStack(alignment: .leading, spacing: 5) {
                            Label(course.startTime, systemImage: "clock")
                            Label(course.room, systemImage: "mappin.and.ellipse")
                            Text(course.teacher)
                        }
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                } else {
                    EmptyHint(text: "近期没有课程安排")
                }
            }
        case .campusCardCompact:
            SectionCard(title: widget.title, badge: store.snapshot.card.needsLogin ? "需登录" : "本月") {
                MetricText(
                    value: store.snapshot.card.needsLogin ? "—" : money(store.snapshot.card.balance),
                    caption: "余额 · 元"
                )
                if let latest = store.snapshot.card.transactions.first {
                    Text("\(latest.place)  \(signed(latest.amount))")
                        .font(.caption)
                        .foregroundStyle(latest.isExpense ? AppTheme.gold : AppTheme.success)
                        .lineLimit(1)
                }
            }
        case .campusCardWide:
            SectionCard(title: widget.title, badge: "近期交易") {
                HStack {
                    MetricText(value: money(store.snapshot.card.balance), caption: "余额 · 元", color: AppTheme.textPrimary)
                    Spacer()
                    VStack(alignment: .trailing, spacing: 5) {
                        ForEach(store.snapshot.card.transactions.prefix(2)) { item in
                            Text("\(item.place)  \(signed(item.amount))")
                                .font(.caption)
                                .foregroundStyle(item.isExpense ? AppTheme.gold : AppTheme.success)
                                .lineLimit(1)
                        }
                    }
                }
            }
        case .learningCompact:
            SectionCard(title: widget.title, badge: "\(store.activeLearning.count) 待办") {
                if let first = store.activeLearning.first {
                    MetricText(value: Formatters.relative(first.dueAt), caption: first.title)
                    Text("\(first.course) · \(first.status)")
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                } else {
                    EmptyHint(text: "暂无待交作业或签到")
                }
            }
        case .learningWide:
            SectionCard(title: widget.title, badge: "\(store.activeLearning.count) 项") {
                if let first = store.activeLearning.first {
                    HStack(spacing: 12) {
                        MetricText(value: Formatters.relative(first.dueAt), caption: first.title)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        VStack(alignment: .leading, spacing: 5) {
                            Text("\(first.course) · \(first.kind.rawValue)")
                            if let second = store.activeLearning.dropFirst().first {
                                Text("随后：\(second.title)")
                            }
                        }
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                } else {
                    EmptyHint(text: "暂无待交作业或签到")
                }
            }
        case .examCompact:
            SectionCard(title: widget.title, badge: "\(store.snapshot.exams.filter { $0.startAt > Date() }.count) 场") {
                if let exam = store.nextExam {
                    MetricText(value: Formatters.relative(exam.startAt), caption: exam.course)
                    Text("\(exam.type) · \(exam.location)")
                        .font(.caption)
                        .foregroundStyle(AppTheme.accent)
                        .lineLimit(1)
                } else {
                    EmptyHint(text: "暂无待考考试")
                }
            }
        case .examWide:
            SectionCard(title: widget.title, badge: store.nextExam?.type) {
                if let exam = store.nextExam {
                    HStack {
                        MetricText(value: Formatters.relative(exam.startAt), caption: exam.course)
                        Spacer()
                        VStack(alignment: .trailing, spacing: 5) {
                            Text(Formatters.dateTime.string(from: exam.startAt))
                            Text(exam.location)
                        }
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                    }
                } else {
                    EmptyHint(text: "暂无待考考试")
                }
            }
        case .gradesCompact:
            SectionCard(title: widget.title, badge: "本学期") {
                MetricText(value: String(format: "%.3f", store.snapshot.gpa), caption: "GPA")
                Text("\(store.snapshot.evaluatedScores.count) 门 · \(String(format: "%.1f", store.snapshot.evaluatedCredits)) 学分")
                    .font(.caption)
                    .foregroundStyle(AppTheme.accent)
            }
        case .gradesWide:
            SectionCard(title: widget.title, badge: "本学期") {
                HStack {
                    MetricText(value: String(format: "%.3f", store.snapshot.gpa), caption: "GPA")
                    Spacer()
                    VStack(alignment: .trailing, spacing: 5) {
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
            }
        case .ujingCompact:
            SectionCard(title: widget.title, badge: store.snapshot.runningLaundry == nil ? "本月" : "运行中") {
                if let order = store.snapshot.runningLaundry {
                    MetricText(
                        value: countdown(order.estimatedEnd),
                        caption: "\(order.kind.rawValue)剩余",
                        color: AppTheme.success
                    )
                    Text("\(order.storeName) · \(order.deviceNo)")
                        .font(.caption)
                        .foregroundStyle(AppTheme.accent)
                        .lineLimit(1)
                } else {
                    MetricText(value: money(store.thisMonthLaundrySpend), caption: "本月花费 · 元")
                    Text("\(store.snapshot.laundry.count) 条近 30 天记录")
                        .font(.caption)
                        .foregroundStyle(AppTheme.accent)
                }
            }
        case .ujingWide:
            SectionCard(title: widget.title, badge: store.snapshot.runningLaundry == nil ? "近 30 天" : "运行中") {
                HStack {
                    if let order = store.snapshot.runningLaundry {
                        MetricText(
                            value: countdown(order.estimatedEnd),
                            caption: "\(order.kind.rawValue)剩余",
                            color: AppTheme.success
                        )
                    } else {
                        MetricText(value: money(store.thisMonthLaundrySpend), caption: "本月花费 · 元")
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 5) {
                        if let order = store.snapshot.runningLaundry {
                            Text("\(order.storeName) · \(order.deviceNo)")
                        } else {
                            ForEach(LaundryKind.allCases, id: \.self) { kind in
                                Text("\(kind.rawValue) \(store.snapshot.laundry.filter { $0.kind == kind }.count) 次")
                            }
                        }
                    }
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                }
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

private struct WidgetPickerView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List(HomeWidgetKind.allCases) { widget in
                Button {
                    store.addWidget(widget)
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(widget.title)
                                .foregroundStyle(AppTheme.textPrimary)
                            Text(widget.span == .compact ? "小组件 · 1×1" : "大组件 · 2×1")
                                .font(.caption2)
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer()
                        Image(systemName: store.homeWidgets.contains(widget) ? "checkmark.circle.fill" : "plus.circle")
                            .foregroundStyle(store.homeWidgets.contains(widget) ? AppTheme.success : AppTheme.accent)
                    }
                }
                .disabled(store.homeWidgets.contains(widget))
            }
            .scrollContentBackground(.hidden)
            .background(AppTheme.backgroundGradient)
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
