import SwiftUI

struct RootView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        GeometryReader { proxy in
            let expanded = proxy.size.width >= 700
            let editingHome = store.page == .home && store.homeEditing
            ZStack(alignment: .leading) {
                AppearanceBackgroundView()

                if expanded && !editingHome {
                    HStack(spacing: 0) {
                        SidebarView()
                            // v1.3：常驻侧栏 240 -> 208pt，主内容区获得更多空间
                            .frame(width: DesignTokens.Layout.sidebarPersistentPt)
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
                            // v1.3：浮层由 278/0.78 屏宽收敛到 <=216pt 且 <=0.68 屏宽
                            .frame(width: DesignTokens.Layout.sidebarOverlayWidth(
                                totalWidth: proxy.size.width
                            ))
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
                    .font(.title3.weight(.semibold))
                Text("SUES 校园通")
                    .font(.caption)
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

            if store.page != .home || !store.homeEditing {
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

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                Rectangle()
                    .fill(AppTheme.accent)
                    .frame(width: 3, height: 24)
                    .clipShape(Capsule())
                VStack(alignment: .leading, spacing: 1) {
                    Text("SUES")
                        .font(.title3.weight(.bold))
                    Text("校园速查")
                        .font(.caption2)
                        .foregroundStyle(AppTheme.textTertiary)
                }
            }
            .padding(.horizontal, 20)
            .padding(.top, 20)
            .padding(.bottom, 22)

            Rectangle().fill(AppTheme.divider).frame(height: 1)

            ScrollView {
                VStack(spacing: 6) {
                    ForEach(AppPage.allCases) { item in
                        Button {
                            store.navigate(item)
                        } label: {
                            HStack(spacing: 11) {
                                Rectangle()
                                    .fill(item == store.page ? AppTheme.accent : .clear)
                                    .frame(width: 3, height: 18)
                                    .clipShape(Capsule())
                                Image(systemName: item.icon)
                                    .frame(width: 20)
                                Text(item.title)
                                    .font(.subheadline.weight(item == store.page ? .semibold : .regular))
                                Spacer()
                            }
                            .foregroundStyle(item == store.page ? AppTheme.accent : AppTheme.textSecondary)
                            .padding(.horizontal, 12)
                            .frame(height: DesignTokens.Touch.minTarget)
                            .background(
                                item == store.page
                                    ? AppTheme.accent.opacity(DesignTokens.Opacity.stateSelected)
                                    : .clear,
                                in: RoundedRectangle(cornerRadius: DesignTokens.Radius.sidebarItem)
                            )
                            .overlay {
                                if item == store.page {
                                    RoundedRectangle(
                                        cornerRadius: DesignTokens.Radius.sidebarItem
                                    )
                                        .stroke(AppTheme.accent.opacity(0.35), lineWidth: 1)
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(12)
            }

            Text("iOS 免费签名版\n核心查询与提醒")
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)
                .padding(20)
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
}
