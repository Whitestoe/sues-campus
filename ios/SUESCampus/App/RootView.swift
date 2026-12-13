import SwiftUI

struct RootView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        GeometryReader { proxy in
            let expanded = proxy.size.width >= GeneratedDesignTokens.Layout.sidebarBreakpoint
            let sidebarWidth = GeneratedDesignTokens.Layout.sidebarWidth(
                screenWidth: proxy.size.width
            )
            // Android 手机端抽屉约屏宽 60%（真机 1260px 宽时抽屉 760px），
            // 常驻侧栏仍用 128-152pt 四档，避免手机抽屉过窄导致中文被裁切。
            let drawerWidth = expanded
                ? sidebarWidth
                : min(proxy.size.width * 0.6, 300)
            let editingHome = store.page == .home && store.homeEditing
            ZStack(alignment: .leading) {
                AppearanceBackgroundView()

                if expanded && !editingHome {
                    HStack(spacing: 0) {
                        SidebarView()
                            // 与 Android SuesDesignTokens.Space.sidebarWidth 同源，
                            // 宽度随屏宽 128/136/144/152pt 四档变化
                            .frame(width: sidebarWidth)
                        VStack(spacing: 0) {
                            topBar(showMenu: false)
                            pageContent
                        }
                    }
                } else {
                    VStack(spacing: 0) {
                        topBar(showMenu: !editingHome)
                        pageContent
                    }

                    if store.sidebarOpen && !editingHome {
                        Color.clear
                            .contentShape(Rectangle())
                            .ignoresSafeArea()
                            .onTapGesture {
                            withAnimation(reduceMotion ? nil : .snappy) {
                                store.sidebarOpen = false
                            }
                            }
                            .transition(.opacity)

                        SidebarView()
                            // 抽屉宽度与常驻侧栏同源，避免中文标签被裁切
                            .frame(width: drawerWidth)
                            .transition(reduceMotion ? .opacity : .move(edge: .leading))
                            .zIndex(2)
                    }
                }
            }
            .animation(reduceMotion ? nil : .snappy, value: store.sidebarOpen)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .foregroundStyle(AppTheme.textPrimary)
            .tint(AppTheme.accent)
        }
        // iOS 只保留 64 条待发提醒：每次回前台按当前数据重排，
        // 让「最近 56 条」滚动窗口始终覆盖即将到来的课程/考试/作业。
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            let snapshot = store.snapshot
            Task { await NotificationScheduler.schedule(snapshot: snapshot) }
        }
    }

    private func topBar(showMenu: Bool) -> some View {
        HStack(spacing: 12) {
            if showMenu {
                Button {
                    withAnimation(reduceMotion ? nil : .snappy) {
                        store.sidebarOpen.toggle()
                    }
                } label: {
                    Image(systemName: "line.3.horizontal")
                        .font(.title3.weight(.semibold))
                        .frame(
                            width: DesignTokens.Touch.minTarget,
                            height: DesignTokens.Touch.minTarget
                        )
                        .background(
                            AppTheme.surface,
                            in: RoundedRectangle(cornerRadius: DesignTokens.Radius.control)
                        )
                }
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(store.page.title)
                    .font(.system(
                        size: GeneratedDesignTokens.Typography.topBarTitle,
                        weight: .semibold
                    ))
                Text("SUES 校园通")
                    .font(.system(size: GeneratedDesignTokens.Typography.topBarSubtitle))
                    .foregroundStyle(AppTheme.textSecondary)
            }

            Spacer()

            if store.isDemoData {
                Text("演示数据")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(AppTheme.gold)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 5)
                    .background(AppTheme.gold.opacity(0.12), in: Capsule())
            }

            // 顶栏「布局」入口与 Android TopAppBar 一致：首页右上角进入编辑态
            if store.page == .home && !store.homeEditing {
                Button("布局") {
                    withAnimation(
                        reduceMotion
                            ? nil
                            : .timingCurve(
                                0.2, 0, 0, 1,
                                duration: DesignTokens.Motion.standard
                            )
                    ) {
                        store.homeEditing = true
                    }
                }
                .font(.system(
                    size: GeneratedDesignTokens.Typography.topBarAction,
                    weight: .semibold
                ))
                .foregroundStyle(AppTheme.accent)
                .padding(.horizontal, 12)
                .frame(height: DesignTokens.Touch.minTarget)
                .background(AppTheme.accent.opacity(0.12), in: Capsule())
            }

            // Android 首页顶栏只有「布局」，刷新靠下拉；其余页面保留刷新按钮。
            if store.page != .home {
                Button {
                    Task {
                        let granted = await NotificationScheduler.requestPermissionIfNeeded()
                        await store.refreshCampusCard()
                        await store.refreshUjing()
                        await NotificationScheduler.schedule(snapshot: store.snapshot)
                        store.statusMessage = granted
                            ? "已刷新数据并重新安排提醒"
                            : "已刷新数据，但通知权限未开启，提醒不会触发"
                    }
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.callout.weight(.semibold))
                        .frame(
                            width: DesignTokens.Touch.minTarget,
                            height: DesignTokens.Touch.minTarget
                        )
                        .background(
                            AppTheme.surface,
                            in: RoundedRectangle(cornerRadius: DesignTokens.Radius.control)
                        )
                }
            }
        }
        .foregroundStyle(AppTheme.textPrimary)
        .padding(.horizontal, DesignTokens.Space.md)
        .padding(.vertical, 10)
        .background(AppTheme.backgroundTop.opacity(0.94))
        .overlay(alignment: .bottom) {
            Rectangle().fill(AppTheme.divider).frame(height: 1)
        }
    }

    @ViewBuilder
    private var content: some View {
        switch store.page {
        case .home:
            HomeView()
        case .schedule:
            ScheduleView()
        case .grades:
            GradesView()
        case .exams:
            ExamsView()
        case .learning:
            LearningView()
        case .quickLinks:
            QuickLinksView()
        case .ujing:
            UjingView()
        case .campusCard:
            CampusCardView()
        case .toolbox:
            ToolboxView()
        case .account:
            AccountView()
        }
    }

    private var pageContent: some View {
        ZStack {
            content
                .id(store.page)
                .transition(
                    reduceMotion
                        ? .opacity
                        : .asymmetric(
                            insertion: .opacity.combined(with: .offset(y: 8)),
                            removal: .opacity
                        )
                )
        }
        .animation(
            reduceMotion
                ? nil
                : .timingCurve(
                    0.2, 0, 0, 1,
                    duration: DesignTokens.Motion.page
                ),
            value: store.page
        )
    }
}

private struct SidebarView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.colorScheme) private var colorScheme

    /// 与 Android AppearancePalette.primaryContainer 一致：
    /// 浅色用 14% 强调色叠底，深色用 22%，保证选中行在两种主题下都够显眼。
    private var selectedFill: Color {
        AppTheme.accent.opacity(colorScheme == .dark ? 0.22 : 0.14)
    }

    private var middlePages: [AppPage] {
        AppPage.allCases.filter { $0 != .home && $0 != .toolbox && $0 != .account }
    }

    private var bottomPages: [AppPage] { [.toolbox, .account] }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // 侧栏头部：3x18 强调条 + 20pt 标题 + 11pt 副标题，对齐 Android 侧栏头部
            HStack(spacing: 7) {
                RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.accentBar)
                    .fill(AppTheme.accent)
                    .frame(width: 3, height: 18)
                VStack(alignment: .leading, spacing: 1) {
                    Text("SUES")
                        .font(.system(
                            size: GeneratedDesignTokens.Typography.sidebarHeaderTitle,
                            weight: .bold
                        ))
                    Text("校园速查")
                        .font(.system(size: GeneratedDesignTokens.Typography.sidebarHeaderSubtitle))
                        .foregroundStyle(AppTheme.textTertiary)
                }
            }
            .padding(.horizontal, GeneratedDesignTokens.Layout.sidebarHeaderPadding)
            .padding(.top, GeneratedDesignTokens.Layout.sidebarHeaderPadding)
            .padding(.bottom, 10)

            Rectangle().fill(AppTheme.divider).frame(height: 1)

            ScrollView {
                VStack(spacing: GeneratedDesignTokens.Layout.sidebarItemSpacing) {
                    // Android SidebarNavigation 顺序：首页 → 主功能 → 分隔线 → 工具箱/账户，
                    // 分隔线让底部两项和主功能区分开。
                    if let home = AppPage.allCases.first {
                        sidebarRow(home)
                    }
                    ForEach(middlePages) { item in
                        sidebarRow(item)
                    }
                    VStack(spacing: 0) {
                        Rectangle().fill(AppTheme.divider).frame(height: 1)
                        Spacer().frame(height: 3)
                    }
                    ForEach(bottomPages) { item in
                        sidebarRow(item)
                    }
                }
                .padding(.horizontal, GeneratedDesignTokens.Layout.sidebarListPadding)
                .padding(.top, 16)
                .padding(.bottom, 8)
            }
        }
        .frame(maxHeight: .infinity)
        .background(
            LinearGradient(
                colors: [AppTheme.surfaceTop, AppTheme.surface],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()
        )
        .overlay(alignment: .trailing) {
            Rectangle()
                .fill(AppTheme.cardBorder)
                .frame(width: 1)
                .ignoresSafeArea()
        }
    }

    /// 单行导航项：3x18 强调条 + 13pt 文字，选中 = 强调色浅底 + 45% 强调色描边。
    /// 与 Android MainActivity 侧栏项（44dp 高、12dp 圆角、13sp）保持一致。
    private func sidebarRow(_ item: AppPage) -> some View {
        let selected = item == store.page
        return Button {
            store.navigate(item)
        } label: {
            // Android SideNavItem：3dp 强调条 → 9dp → 13sp 文字
            HStack(spacing: 9) {
                RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.accentBar)
                    .fill(selected ? AppTheme.accent : Color.clear)
                    .frame(width: 3, height: 18)
                Text(item.title)
                    .font(.system(
                        size: GeneratedDesignTokens.Typography.sidebarItem,
                        weight: selected ? .semibold : .regular
                    ))
                    .lineLimit(1)
                    .minimumScaleFactor(0.9)
                Spacer(minLength: 0)
            }
            .foregroundStyle(selected ? AppTheme.textPrimary : AppTheme.textSecondary)
            .padding(.horizontal, 12)
            .frame(height: GeneratedDesignTokens.Touch.minTarget)
            .contentShape(Rectangle())
            .background(
                selected ? selectedFill : Color.clear,
                in: RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.sidebarItem)
            )
            .overlay {
                if selected {
                    RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.sidebarItem)
                        .stroke(AppTheme.accent.opacity(0.45), lineWidth: 1)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
