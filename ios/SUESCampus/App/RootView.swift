import SwiftUI

struct RootView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @StateObject private var navigation = NavigationPreferencesStore.shared

    var body: some View {
        GeometryReader { proxy in
            let expanded = proxy.size.width >= GeneratedDesignTokens.Layout.sidebarBreakpoint
            let baseSidebarWidth = GeneratedDesignTokens.Layout.sidebarWidth(
                screenWidth: proxy.size.width
            )
            let sidebarWidth = scaledSidebarWidth(
                base: baseSidebarWidth,
                availableWidth: proxy.size.width
            )
            // 默认沿用 Android 四档宽度；辅助功能字号下增宽，抽屉与常驻侧栏同宽。
            let drawerWidth = sidebarWidth
            // 顶栏高度 = 内容 44pt + 上下各 10pt 内边距。
            let drawerTopInset: CGFloat = 64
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
                            if !ScreenshotMode.showsAppearance {
                                topBar(showMenu: false)
                            }
                            pageContent
                        }
                    }
                } else {
                    VStack(spacing: 0) {
                        if !ScreenshotMode.showsAppearance {
                            topBar(showMenu: !editingHome)
                        }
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

                        VStack(spacing: 0) {
                            SidebarView(isDrawer: true)
                                .frame(width: drawerWidth)
                                .clipShape(
                                    UnevenRoundedRectangle(
                                        topLeadingRadius: 0,
                                        bottomLeadingRadius: 0,
                                        bottomTrailingRadius: 24,
                                        topTrailingRadius: 24
                                    )
                                )
                                .shadow(color: .black.opacity(0.12), radius: 18, x: 6, y: 0)
                            Spacer(minLength: 0)
                        }
                        .padding(.top, drawerTopInset)
                        .ignoresSafeArea(edges: .bottom)
                        .frame(maxWidth: .infinity, alignment: .leading)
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
        .environmentObject(navigation)
        .onAppear {
            ensureVisibleCurrentPage()
        }
        // 每次回前台按当前数据重排：候选按 Android 类别上限生成，
        // 提交前再按 iOS 待发容量选择最近一批，并保留运行中的 U净提醒。
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            let snapshot = store.notificationSnapshot
            Task { await NotificationScheduler.schedule(snapshot: snapshot) }
        }
        .onChange(of: store.page) { _, _ in
            // 首页编辑态只在首页有效；离开首页时统一收尾（而不是依赖 HomeView.onDisappear，
            // 宽屏布局切换也会触发 onDisappear，会把编辑态误关）。
            store.homeEditing = false
            ensureVisibleCurrentPage()
        }
        .onChange(of: navigation.hiddenPages) { _, _ in
            ensureVisibleCurrentPage()
        }
    }

    /// 默认四档侧栏宽度不变；辅助功能字号按档增宽，同时给小屏留出页面区域。
    private func scaledSidebarWidth(base: CGFloat, availableWidth: CGFloat) -> CGFloat {
        let scale: CGFloat
        switch dynamicTypeSize {
        case .accessibility1: scale = 1.35
        case .accessibility2: scale = 1.5
        case .accessibility3: scale = 1.65
        case .accessibility4: scale = 1.8
        case .accessibility5: scale = 1.95
        default: scale = 1
        }
        return min(base * scale, max(base, availableWidth * 0.72))
    }

    /// 启动恢复、组件跳转或偏好变更落到已隐藏页面时，统一回到固定可见的首页。
    private func ensureVisibleCurrentPage() {
        guard !navigation.isVisible(store.page) else { return }
        store.navigate(.home)
    }

    private func topBar(showMenu: Bool) -> some View {
        HStack(spacing: 12) {
            if showMenu {
                Button {
                    withAnimation(reduceMotion ? nil : .snappy) {
                        store.sidebarOpen.toggle()
                    }
                } label: {
                    // Android `MainActivity.kt:668-679`：导航图标是纯字符「☰ / ✕」，无底色。
                    Text(store.sidebarOpen ? "✕" : "☰")
                        .font(.app(21))
                        .frame(
                            width: DesignTokens.Touch.minTarget,
                            height: DesignTokens.Touch.minTarget
                        )
                }
                .accessibilityLabel(store.sidebarOpen ? L10n.text("关闭侧边栏") : L10n.text("打开侧边栏"))
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(store.page.title)
                    .font(.app(GeneratedDesignTokens.Typography.topBarTitle,
                        weight: .semibold))
                Text("SUES 校园通")
                    .font(.app(GeneratedDesignTokens.Typography.topBarSubtitle))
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
                // Android `MainActivity.kt:697-699`：TextButton + 12sp，无胶囊底色。
                .font(.app(12))
                .foregroundStyle(AppTheme.accent)
                .frame(height: DesignTokens.Touch.minTarget)
            }

            // Android 顶栏没有刷新按钮，刷新一律靠下拉刷新；这里不提供额外入口。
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
        if ScreenshotMode.showsAppearance {
            AppearanceSettingsView()
        } else {
            pageBody
        }
    }

    @ViewBuilder
    private var pageBody: some View {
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
    @EnvironmentObject private var navigation: NavigationPreferencesStore
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    /// true 时为手机抽屉：由 RootView 负责裁剪圆角与投影。
    var isDrawer = false

    /// 与 Android AppearancePalette.primaryContainer 一致：
    /// 浅色用 14% 强调色叠底，深色用 22%，保证选中行在两种主题下都够显眼。
    private var selectedFill: Color {
        AppTheme.accent.opacity(colorScheme == .dark ? 0.22 : 0.14)
    }

    private var middlePages: [AppPage] {
        navigation.visiblePages.filter {
            !NavigationPreferencesStore.fixedPages.contains($0)
        }
    }

    private var bottomPages: [AppPage] {
        navigation.visiblePages.filter { $0 == .toolbox || $0 == .account }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // 侧栏头部：3x18 强调条 + 20pt 标题 + 11pt 副标题，对齐 Android 侧栏头部
            HStack(spacing: 7) {
                RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.accentBar)
                    .fill(AppTheme.accent)
                    .frame(width: 3, height: 18)
                VStack(alignment: .leading, spacing: 1) {
                    Text("SUES")
                        .font(.app(24, weight: .bold))
                    Text("校园速查")
                        .font(.app(13))
                        .foregroundStyle(AppTheme.textTertiary)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 18)
            .padding(.bottom, 10)

            Rectangle().fill(AppTheme.divider).frame(height: 1)

            ScrollView {
                VStack(spacing: 4) {
                    // 首页固定在最前，主功能按导航偏好重排/过滤，工具箱与账户固定在末尾。
                    if let home = navigation.visiblePages.first(where: { $0 == .home }) {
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
                .padding(.horizontal, 12)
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
        )
        .overlay(alignment: .trailing) {
            Rectangle()
                .fill(AppTheme.cardBorder)
                .frame(width: 1)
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
                    .font(.app(14,
                        weight: selected ? .semibold : .regular))
                    .lineLimit(dynamicTypeSize.isAccessibilitySize ? 2 : 1)
                    .minimumScaleFactor(dynamicTypeSize.isAccessibilitySize ? 1 : 0.9)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
            }
            .foregroundStyle(selected ? AppTheme.textPrimary : AppTheme.textSecondary)
            .padding(.horizontal, 12)
            .frame(minHeight: 44)
            .contentShape(Rectangle())
            .background(
                selected ? selectedFill : Color.clear,
                in: RoundedRectangle(cornerRadius: 8)
            )
            .overlay {
                if selected {
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(AppTheme.accent.opacity(0.45), lineWidth: 1)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
