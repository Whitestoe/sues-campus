import XCTest
import SwiftUI
@testable import SUESCampus

/// Dynamic Type 语义字号与课表辅助功能布局判定的回归测试。
/// 只覆盖可在模拟器运行的纯逻辑，不依赖截图或真机。
final class AccessibilityLayoutTests: XCTestCase {
    // MARK: - 字号角色

    func testTextStyleMappingUsesDistinctSemanticRoles() {
        let expected: [(AppTextStyle, Font.TextStyle)] = [
            (.pageTitle, .title2),
            (.sectionTitle, .headline),
            (.body, .body),
            (.footnote, .footnote),
            (.caption, .caption)
        ]
        XCTAssertEqual(expected.count, AppTextStyle.allCases.count)
        for (role, textStyle) in expected {
            XCTAssertEqual(role.textStyle, textStyle, "\(role.rawValue) 应映射到系统 \(textStyle)")
        }
    }

    func testLegacyFixedSizesInferNearestSemanticRole() {
        XCTAssertEqual(AppTextStyle.inferred(for: 24), .pageTitle)
        XCTAssertEqual(AppTextStyle.inferred(for: 18), .pageTitle)
        XCTAssertEqual(AppTextStyle.inferred(for: 17), .sectionTitle)
        XCTAssertEqual(AppTextStyle.inferred(for: 15), .sectionTitle)
        XCTAssertEqual(AppTextStyle.inferred(for: 14), .body)
        XCTAssertEqual(AppTextStyle.inferred(for: 13), .body)
        XCTAssertEqual(AppTextStyle.inferred(for: 12), .footnote)
        XCTAssertEqual(AppTextStyle.inferred(for: 11), .footnote)
        XCTAssertEqual(AppTextStyle.inferred(for: 10), .caption)
        XCTAssertEqual(AppTextStyle.inferred(for: 6), .caption)
    }

    // MARK: - 缩放曲线

    func testDefaultCategoryKeepsRequestedBaseline() {
        for role in AppTextStyle.allCases {
            XCTAssertEqual(
                Font.scaledValue(18, style: role, for: .large),
                18,
                accuracy: 0.01,
                "\(role.rawValue) 在默认 Large 档位不应改变基线字号"
            )
        }
    }

    func testEveryRoleGrowsAtAccessibilitySizes() {
        for role in AppTextStyle.allCases {
            let normal = Font.scaledValue(12, style: role, for: .large)
            let accessibility = Font.scaledValue(12, style: role, for: .accessibility5)
            XCTAssertGreaterThan(
                accessibility,
                normal,
                "\(role.rawValue) 应在辅助功能字号下放大"
            )
        }
    }

    func testPageTitleScalesLessAggressivelyThanBody() {
        let title = Font.scaledValue(18, style: .pageTitle, for: .accessibility5)
        let body = Font.scaledValue(18, style: .body, for: .accessibility5)
        XCTAssertGreaterThan(title, 18)
        XCTAssertGreaterThan(body, title)
        // 根因修复：标题不再挂在 `.body` 曲线上，否则会与正文同比放大。
        XCTAssertGreaterThan(body / 18, title / 18)
    }

    func testScalingIsMonotonicAcrossCategories() {
        let sizes: [DynamicTypeSize] = [
            .xSmall, .small, .medium, .large, .xLarge, .xxLarge, .xxxLarge,
            .accessibility1, .accessibility2, .accessibility3, .accessibility4, .accessibility5
        ]
        for role in AppTextStyle.allCases {
            let values = sizes.map { Font.scaledValue(13, style: role, for: $0) }
            for index in 1..<values.count {
                XCTAssertGreaterThanOrEqual(
                    values[index],
                    values[index - 1],
                    "\(role.rawValue): \(sizes[index - 1]) → \(sizes[index]) 不应回缩"
                )
            }
        }
    }

    func testDynamicTypeSizeMapsToExpandedUIKitCategories() {
        XCTAssertEqual(DynamicTypeSize.large.appContentSizeCategory, .large)
        XCTAssertEqual(
            DynamicTypeSize.accessibility5.appContentSizeCategory,
            .accessibilityExtraExtraExtraLarge
        )
    }

    // MARK: - 课表呈现策略

    func testAccessibilitySizesAlwaysUseGroupedList() {
        let accessibilitySizes: [DynamicTypeSize] = [
            .accessibility1, .accessibility2, .accessibility3, .accessibility4, .accessibility5
        ]
        for size in accessibilitySizes {
            XCTAssertTrue(
                ScheduleLayoutPolicy.usesAccessibleList(
                    dynamicTypeSize: size,
                    availableWidth: 834
                ),
                "\(size) 应切换为按星期分组的纵向列表"
            )
        }
    }

    func testStandardSizesKeepGridOnRegularWidths() {
        let standardSizes: [DynamicTypeSize] = [
            .xSmall, .small, .medium, .large, .xLarge, .xxLarge
        ]
        for size in standardSizes {
            XCTAssertFalse(
                ScheduleLayoutPolicy.usesAccessibleList(
                    dynamicTypeSize: size,
                    availableWidth: 390
                ),
                "\(size) 在常规宽度仍应保留课表网格"
            )
        }
    }

    func testXXXLargeUsesGroupedList() {
        XCTAssertTrue(
            ScheduleLayoutPolicy.usesAccessibleList(
                dynamicTypeSize: .xxxLarge,
                availableWidth: 834
            ),
            "xxxLarge 已接近辅助功能字号，应改用按星期分组的纵向列表"
        )
    }

    func testNarrowWidthFallsBackToGroupedList() {
        XCTAssertTrue(
            ScheduleLayoutPolicy.usesAccessibleList(
                dynamicTypeSize: .large,
                availableWidth: 280
            )
        )
        XCTAssertFalse(
            ScheduleLayoutPolicy.usesAccessibleList(
                dynamicTypeSize: .large,
                availableWidth: ScheduleLayoutPolicy.minimumGridWidth
            )
        )
    }

    func testGridRowHeightStaysAtBaseForDefaultAndGrowsForLargeNonAccessibilitySizes() {
        let base = ScheduleLayoutPolicy.baseRowHeight
        XCTAssertEqual(ScheduleLayoutPolicy.gridRowHeight(for: .large), base, accuracy: 0.01)
        XCTAssertEqual(ScheduleLayoutPolicy.gridRowHeight(for: .xSmall), base, accuracy: 0.01)
        XCTAssertGreaterThan(ScheduleLayoutPolicy.gridRowHeight(for: .xxxLarge), base)
        // 行高下限 80、块间距 2：单节课程槽位仍大于 44pt 触控目标。
        XCTAssertGreaterThan(base - 2, DesignTokens.Touch.minTarget)
        // 最小日列宽 46 减去块间距 2，保证课程块宽度不小于 44pt。
        XCTAssertGreaterThanOrEqual(46 - 2, DesignTokens.Touch.minTarget)
    }

    // MARK: - 快捷入口 / 首页组件 / 账户验证码行策略

    func testQuickLinksGridCollapsesToOneColumnAtXXXLargeAndAccessibilitySizes() {
        XCTAssertEqual(QuickLinksLayoutPolicy.columnCount(for: .xxxLarge), 1)
        let accessibilitySizes: [DynamicTypeSize] = [
            .accessibility1, .accessibility2, .accessibility3, .accessibility4, .accessibility5
        ]
        for size in accessibilitySizes {
            XCTAssertEqual(
                QuickLinksLayoutPolicy.columnCount(for: size),
                1,
                "\(size) 下快捷入口应为单列，避免三列固定宽度裁切名称"
            )
        }
        XCTAssertEqual(QuickLinksLayoutPolicy.columnCount(for: .xxLarge), 2)
        for size in [DynamicTypeSize.xSmall, .small, .medium, .large, .xLarge] {
            XCTAssertEqual(QuickLinksLayoutPolicy.columnCount(for: size), 3)
        }
    }

    func testHomeWidgetGridCollapsesToOneColumnAtXXXLargeAndAccessibilitySizes() {
        XCTAssertEqual(
            HomeWidgetLayoutPolicy.columnCount(baseColumns: 2, dynamicTypeSize: .xxxLarge),
            1
        )
        for size in [DynamicTypeSize.accessibility1, .accessibility5] {
            XCTAssertEqual(
                HomeWidgetLayoutPolicy.columnCount(baseColumns: 4, dynamicTypeSize: size),
                1,
                "\(size) 下首页组件应单列铺满整行"
            )
        }
        XCTAssertEqual(
            HomeWidgetLayoutPolicy.columnCount(baseColumns: 2, dynamicTypeSize: .large),
            2
        )
        XCTAssertEqual(
            HomeWidgetLayoutPolicy.columnCount(baseColumns: 3, dynamicTypeSize: .xxLarge),
            3
        )
        XCTAssertEqual(
            HomeWidgetLayoutPolicy.columnCount(baseColumns: 4, dynamicTypeSize: .large),
            4
        )
    }

    func testAccountCodeRowStacksOnlyAtAccessibilitySizes() {
        let accessibilitySizes: [DynamicTypeSize] = [
            .accessibility1, .accessibility2, .accessibility3, .accessibility4, .accessibility5
        ]
        for size in accessibilitySizes {
            XCTAssertTrue(
                AccountLoginLayoutPolicy.stacksCodeRow(for: size),
                "\(size) 下验证码输入与发送按钮应纵向排列"
            )
        }
        for size in [DynamicTypeSize.xSmall, .small, .medium, .large, .xLarge, .xxLarge, .xxxLarge] {
            XCTAssertFalse(
                AccountLoginLayoutPolicy.stacksCodeRow(for: size),
                "\(size) 仍可保持输入框 + 发送按钮同一行"
            )
        }
    }

    // MARK: - 成绩 / U净 / 校园卡 / 账户操作行 / 工具箱 / 首页编辑 / 考试筛选

    private var accessibilitySizesForLayoutTests: [DynamicTypeSize] {
        [.accessibility1, .accessibility2, .accessibility3, .accessibility4, .accessibility5]
    }

    private var standardSizesForLayoutTests: [DynamicTypeSize] {
        [.xSmall, .small, .medium, .large, .xLarge, .xxLarge, .xxxLarge]
    }

    func testGradesSummaryRowsStackOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                GradesLayoutPolicy.stacksSummaryRows(for: size),
                "\(size) 下学生信息、学期统计与成绩卡头应纵向排列"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(
                GradesLayoutPolicy.stacksSummaryRows(for: size),
                "\(size) 仍保持原横向摘要布局"
            )
        }
    }

    func testUjingLayoutAdaptationsOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                UjingLayoutPolicy.stacksKindButtons(for: size),
                "\(size) 下 U净分类按钮应纵向堆叠并按文字自适应高度"
            )
            XCTAssertTrue(
                UjingLayoutPolicy.stacksRunningOrderRow(for: size),
                "\(size) 下运行中订单名称与倒计时应分行"
            )
            XCTAssertTrue(
                UjingLayoutPolicy.stacksHistoryHeader(for: size),
                "\(size) 下记录卡标题与分类应分行"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(UjingLayoutPolicy.stacksKindButtons(for: size))
            XCTAssertFalse(UjingLayoutPolicy.stacksRunningOrderRow(for: size))
            XCTAssertFalse(UjingLayoutPolicy.stacksHistoryHeader(for: size))
        }
    }

    func testCampusCardTransactionRowsStackOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                CampusCardLayoutPolicy.stacksTransactionRows(for: size),
                "\(size) 下分类汇总与交易明细应纵向排列"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(
                CampusCardLayoutPolicy.stacksTransactionRows(for: size),
                "\(size) 仍保持原交易行横向布局"
            )
        }
    }

    func testAccountActionRowsStackOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                AccountActionLayoutPolicy.stacksButtonRow(for: size),
                "\(size) 下账户卡片双按钮应纵向堆叠"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(
                AccountActionLayoutPolicy.stacksButtonRow(for: size),
                "\(size) 仍保持双按钮并排"
            )
        }
    }

    func testToolboxAdaptiveLayoutPolicy() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertEqual(
                ToolboxLayoutPolicy.permissionColumnCount(for: size),
                1,
                "\(size) 下权限磁贴应单列"
            )
            XCTAssertTrue(ToolboxLayoutPolicy.allowsPermissionDetailWrap(for: size))
            XCTAssertTrue(ToolboxLayoutPolicy.stacksNavigationStatusRow(for: size))
            XCTAssertEqual(
                ToolboxLayoutPolicy.prominentButtonMinHeight(for: size),
                DesignTokens.Touch.minTarget,
                accuracy: 0.01,
                "\(size) 下主按钮最小高度应满足 44pt 点击区"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertEqual(
                ToolboxLayoutPolicy.permissionColumnCount(for: size),
                2,
                "\(size) 仍保持双列权限磁贴"
            )
            XCTAssertFalse(ToolboxLayoutPolicy.allowsPermissionDetailWrap(for: size))
            XCTAssertFalse(ToolboxLayoutPolicy.stacksNavigationStatusRow(for: size))
            XCTAssertEqual(
                ToolboxLayoutPolicy.prominentButtonMinHeight(for: size),
                42,
                accuracy: 0.01,
                "\(size) 保持原 42pt 视觉高度"
            )
        }
    }

    func testHomeEditingActionsStackOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                HomeWidgetLayoutPolicy.stacksEditingActions(for: size),
                "\(size) 下首页编辑栏的添加组件与完成布局应分行"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(
                HomeWidgetLayoutPolicy.stacksEditingActions(for: size),
                "\(size) 仍保持编辑栏按钮并排"
            )
        }
    }

    func testExamFilterRowStacksOnlyAtAccessibilitySizes() {
        for size in accessibilitySizesForLayoutTests {
            XCTAssertTrue(
                ExamsFilterLayoutPolicy.stacksFilterRow(for: size),
                "\(size) 下考试筛选项应纵向排列"
            )
        }
        for size in standardSizesForLayoutTests {
            XCTAssertFalse(
                ExamsFilterLayoutPolicy.stacksFilterRow(for: size),
                "\(size) 仍保持筛选项同一行"
            )
        }
    }
}
