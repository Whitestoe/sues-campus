import SwiftUI

struct RootView: View {
    @EnvironmentObject private var store: AppStore
    @EnvironmentObject private var appearance: AppearanceStore

    var body: some View {
        GeometryReader { proxy in
            let expanded = proxy.size.width >= 700
            let editingHome = store.page == .home && store.homeEditing
            ZStack(alignment: .leading) {
                AppearanceBackgroundView()

                if expanded && !editingHome {
                    HStack(spacing: 0) {
                        SidebarView()
                            .frame(width: 218)
                        VStack(spacing: 0) {
                            topBar(showMenu: false)
                            content
                        }
                    }
                } else {
                    VStack(spacing: 0) {
                        topBar(showMenu: !editingHome)
                        content
                    }

                    if store.sidebarOpen && !editingHome {
                        Color.black.opacity(0.52)
                            .ignoresSafeArea()
                            .onTapGesture {
                                withAnimation(.snappy) { store.sidebarOpen = false }
                            }
                            .transition(.opacity)

                        SidebarView()
                            .frame(width: min(278, proxy.size.width * 0.78))
                            .transition(.move(edge: .leading))
                            .zIndex(2)
                    }
                }
            }
            .animation(.snappy, value: store.sidebarOpen)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .foregroundStyle(AppTheme.textPrimary)
            .tint(AppTheme.accent)
        }
    }

    private func topBar(showMenu: Bool) -> some View {
        HStack(spacing: 12) {
            if showMenu {
                Button {
                    withAnimation(.snappy) { store.sidebarOpen.toggle() }
                } label: {
                    Image(systemName: "line.3.horizontal")
                        .font(.system(size: 19, weight: .semibold))
                        .frame(width: 38, height: 38)
                        .background(AppTheme.surface, in: RoundedRectangle(cornerRadius: 12))
                }
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(store.page.title)
                    .font(.system(size: 19, weight: .semibold))
                Text("SUES 校园通")
                    .font(.caption2)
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
                        _ = await NotificationScheduler.requestPermission()
                        await NotificationScheduler.schedule(snapshot: store.snapshot)
                        store.statusMessage = "提醒已重新安排"
                    }
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.system(size: 16, weight: .semibold))
                        .frame(width: 38, height: 38)
                        .background(AppTheme.surface, in: RoundedRectangle(cornerRadius: 12))
                }
            }
        }
        .foregroundStyle(AppTheme.textPrimary)
        .padding(.horizontal, 16)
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
                        .font(.system(size: 20, weight: .bold))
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
                                Image(systemName: item.icon)
                                    .frame(width: 20)
                                Text(item.title)
                                    .font(.system(size: 14, weight: item == store.page ? .semibold : .regular))
                                Spacer()
                            }
                            .foregroundStyle(item == store.page ? AppTheme.accent : AppTheme.textSecondary)
                            .padding(.horizontal, 12)
                            .frame(height: 43)
                            .background(
                                item == store.page ? AppTheme.accent.opacity(0.12) : .clear,
                                in: RoundedRectangle(cornerRadius: 12)
                            )
                            .overlay {
                                if item == store.page {
                                    RoundedRectangle(cornerRadius: 12)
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
                colors: [AppTheme.backgroundTop, AppTheme.surface, AppTheme.background],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()
        )
    }
}
