import SwiftUI

/// 卡片/容器层级（surface ladder）：
/// - `.primary`：每页至多一个强调容器（渐变、主题色描边、高光、轻阴影），用于首页校园卡等唯一主指标；
/// - `.standard`：普通内容卡，单层主题底色 + hairline 描边，无阴影、无渐变；
/// - `.tonal`：分组容器，surfaceContainerLow 底色，权重最低，用于列表/次级信息组；
/// - `.outlined`：描边卡，用于空态与占位提示；
/// - `.plain`：纯排版容器，无背景无描边，直接落在页面背景上。
enum CardVariant: Equatable {
    case primary
    case standard
    case tonal
    case outlined
    case plain
}

/// 统一的卡片容器实现。`SectionCard` 在其之上保留旧调用兼容。
/// 所有 widget 仍走原有 widget 外观（透明度、图片背景下限、圆角、标题行高），
/// 仅通过 variant 区分强调/普通层级，不改变 WidgetContent 的渲染契约。
struct SurfaceCard<Content: View>: View {
    @EnvironmentObject private var appearance: AppearanceStore
    @Environment(\.homeWidgetCategory) private var category
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.cardMinHeight) private var cardMinHeight

    let title: String?
    let badge: String?
    let badgeColor: Color?
    let variant: CardVariant
    let usesWidgetSurface: Bool
    let content: Content

    init(
        title: String? = nil,
        badge: String? = nil,
        badgeColor: Color? = nil,
        variant: CardVariant = .standard,
        usesWidgetSurface: Bool = false,
        @ViewBuilder content: () -> Content
    ) {
        self.title = title
        self.badge = badge
        self.badgeColor = badgeColor
        self.variant = variant
        self.usesWidgetSurface = usesWidgetSurface
        self.content = content()
    }

    private var isWidgetStyle: Bool {
        category != nil || usesWidgetSurface
    }

    var body: some View {
        let usesWidgetStyle = isWidgetStyle
        let mode = appearance.settings.appearanceMode.themeMode(
            systemDark: colorScheme == .dark
        )
        let palette = AppPalette.resolve(appearance.settings, mode: mode)
        let spec = surfaceSpec(
            usesWidgetStyle ? .widget : .sectionCard,
            appearance: appearance,
            palette: palette,
            mode: mode
        )
        let radius = cornerRadius(for: usesWidgetStyle, usesWidgetSpec: usesWidgetStyle)
        VStack(
            alignment: .leading,
            // Android AtomicWidgetSurface：标题行与内容之间为 GridGap/3 = 4
            spacing: usesWidgetStyle ? GeneratedDesignTokens.Space.xxs : 12
        ) {
            if title != nil || badge != nil {
                HStack(spacing: 6) {
                    if let title {
                        HStack(spacing: 6) {
                            RoundedRectangle(cornerRadius: GeneratedDesignTokens.Radius.accentBar)
                                .fill(AppTheme.accent(for: category))
                                .frame(
                                    width: GeneratedDesignTokens.Widget.accentBarWidth,
                                    height: GeneratedDesignTokens.Widget.accentBarHeight
                                )
                            Text(title)
                                .font(.app(
                                    usesWidgetStyle
                                        ? GeneratedDesignTokens.Typography.widgetTitle
                                        : 18,
                                    weight: usesWidgetStyle ? .medium : .semibold
                                ))
                                .foregroundStyle(AppTheme.textSecondary)
                                .lineLimit(2)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    Spacer(minLength: 4)
                    if let badge {
                        Text(badge)
                            .font(.app(
                                usesWidgetStyle
                                    ? GeneratedDesignTokens.Typography.widgetBadge
                                    : 12
                            ))
                            .foregroundStyle(badgeColor ?? AppTheme.accent(for: category))
                            .lineLimit(2)
                            .multilineTextAlignment(.trailing)
                    }
                }
                .frame(minHeight: Font.scaledValue(GeneratedDesignTokens.Widget.titleRowHeight))
            }
            content
                // Android 内容区顶部额外 4pt
                .padding(.top, usesWidgetStyle ? GeneratedDesignTokens.Space.xxs : 0)
        }
        .padding(contentPadding(for: usesWidgetStyle))
        // 让卡片背景铺满最小高度（紧凑 widget 用 minHeight 接收内容自适应）；
        // 注意必须画在 background 之前，否则 outer frame 只会留出空白。
        .frame(minHeight: cardMinHeight ?? 0, alignment: .topLeading)
        // Android AtomicWidgetSurface：Box(fillMaxSize) + Column(fillMaxSize)，
        // 卡片背景必须铺满整格；否则固定 224/212pt 的格子只画出内容高度，
        // 剩余高度会变成行与行之间的大片空白。
        .frame(
            maxWidth: .infinity,
            maxHeight: usesWidgetStyle ? .infinity : nil,
            alignment: .topLeading
        )
        .background {
            backgroundView(
                usesWidgetStyle: usesWidgetStyle,
                palette: palette,
                spec: spec,
                mode: mode,
                radius: radius
            )
        }
        .overlay {
            borderView(
                usesWidgetStyle: usesWidgetStyle,
                palette: palette,
                spec: spec,
                mode: mode,
                radius: radius
            )
        }
        .overlay(alignment: .top) {
            highlightView(
                usesWidgetStyle: usesWidgetStyle,
                mode: mode,
                radius: radius
            )
        }
        .shadow(
            color: shadowColor(
                usesWidgetStyle: usesWidgetStyle,
                palette: palette,
                spec: spec,
                mode: mode
            ),
            radius: shadowRadius(usesWidgetStyle: usesWidgetStyle, spec: spec),
            x: 0,
            y: shadowY(usesWidgetStyle: usesWidgetStyle, spec: spec)
        )
    }

    // MARK: - 尺寸

    private func contentPadding(for usesWidgetStyle: Bool) -> CGFloat {
        if usesWidgetStyle { return DesignTokens.Typography.widgetPadding }
        switch variant {
        case .plain: return 0
        case .tonal: return 14
        case .primary, .standard, .outlined: return DesignTokens.Space.md
        }
    }

    private func cornerRadius(for usesWidgetStyle: Bool, usesWidgetSpec: Bool) -> CGFloat {
        if usesWidgetStyle { return DesignTokens.Radius.widgetCard }
        switch variant {
        case .primary: return DesignTokens.Radius.xl
        case .standard, .tonal, .outlined: return DesignTokens.Radius.lg
        case .plain: return 0
        }
    }

    // MARK: - 背景 / 描边 / 高光 / 阴影

    @ViewBuilder
    private func backgroundView(
        usesWidgetStyle: Bool,
        palette: AppPalette,
        spec: SurfaceSpec,
        mode: ThemeMode,
        radius: CGFloat
    ) -> some View {
        if variant == .plain {
            EmptyView()
        } else {
            switch variant {
            case .primary:
                richBackground(palette: palette, spec: spec, mode: mode, radius: radius)
            case .standard:
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    // widget 普通卡用更平的 surface 底色（无渐变、无阴影），
                    // 让 primary 主卡的渐变/主题描边在首页保持唯一强调。
                    .fill(usesWidgetStyle ? palette.surface.color : palette.surfaceRaised.color)
                    .opacity(spec.surfaceOpacity)
            case .tonal:
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(palette.surfaceContainerLow.color)
                    .opacity(spec.surfaceOpacity)
            case .outlined:
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(palette.surface.color)
                    .opacity(spec.surfaceOpacity)
            case .plain:
                EmptyView()
            }
        }
    }

    @ViewBuilder
    private func richBackground(
        palette: AppPalette,
        spec: SurfaceSpec,
        mode: ThemeMode,
        radius: CGFloat
    ) -> some View {
        RoundedRectangle(cornerRadius: radius, style: .continuous)
            .fill(
                LinearGradient(
                    colors: spec.colors,
                    startPoint: .top,
                    endPoint: .bottom
                )
            )
            .opacity(spec.surfaceOpacity)
            .overlay {
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [
                                palette.accent.color.opacity(mode == .light ? 0.10 : 0.16),
                                .clear
                            ],
                            startPoint: .topTrailing,
                            endPoint: .center
                        )
                    )
                    .opacity(spec.surfaceOpacity)
            }
    }

    @ViewBuilder
    private func borderView(
        usesWidgetStyle: Bool,
        palette: AppPalette,
        spec: SurfaceSpec,
        mode: ThemeMode,
        radius: CGFloat
    ) -> some View {
        switch variant {
        case .plain:
            EmptyView()
        case .primary:
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .stroke(
                    palette.accent.color.opacity(mode == .light ? 0.55 : 0.60),
                    lineWidth: 1.5
                )
        case .standard:
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .stroke(
                    spec.strokeColor.opacity(
                        mode == .light
                            ? DesignTokens.Opacity.borderAlphaLight
                            : max(DesignTokens.Opacity.hairline, 0.18)
                    ),
                    lineWidth: 1
                )
        case .tonal:
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .stroke(
                    palette.outline.color.opacity(mode == .light ? 0.55 : 0.22),
                    lineWidth: 1
                )
        case .outlined:
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .stroke(
                    palette.outline.color.opacity(mode == .light ? 1.0 : 0.36),
                    lineWidth: 1
                )
        }
    }

    @ViewBuilder
    private func highlightView(
        usesWidgetStyle: Bool,
        mode: ThemeMode,
        radius: CGFloat
    ) -> some View {
        if variant == .primary {
            // Android AtomicWidgetSurface：顶部 1pt 高光为「透明→白→透明」水平渐变
            Rectangle()
                .fill(
                    LinearGradient(
                        colors: [
                            .clear,
                            mode == .light
                                ? Color.white.opacity(DesignTokens.Opacity.topHighlightLight)
                                : Color.white.opacity(DesignTokens.Opacity.topHighlight),
                            .clear
                        ],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                )
                .frame(height: 1)
                .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
                .allowsHitTesting(false)
        }
    }

    private func shadowColor(
        usesWidgetStyle: Bool,
        palette: AppPalette,
        spec: SurfaceSpec,
        mode: ThemeMode
    ) -> Color {
        guard variant == .primary else { return .clear }
        if usesWidgetStyle {
            return spec.shadowColor.opacity(spec.shadowAlpha)
        }
        return Color.black.opacity(min(0.18, spec.shadowAlpha * 1.5))
    }

    private func shadowRadius(usesWidgetStyle: Bool, spec: SurfaceSpec) -> CGFloat {
        guard variant == .primary else { return 0 }
        return usesWidgetStyle ? spec.shadowRadius : 12
    }

    private func shadowY(usesWidgetStyle: Bool, spec: SurfaceSpec) -> CGFloat {
        guard variant == .primary else { return 0 }
        return usesWidgetStyle ? spec.shadowY : 3
    }
}

private struct CardMinHeightKey: EnvironmentKey {
    static var defaultValue: CGFloat? { nil }
}

extension EnvironmentValues {
    /// 卡片内容的最小高度：由外层（如首页紧凑 widget 网格）注入，
    /// SurfaceCard 在绘制背景之前应用，保证底色与卡片一起撑高。
    var cardMinHeight: CGFloat? {
        get { self[CardMinHeightKey.self] }
        set { self[CardMinHeightKey.self] = newValue }
    }
}
