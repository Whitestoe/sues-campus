import Combine
import Foundation

final class NavigationPreferencesStore: ObservableObject {
    static let shared = NavigationPreferencesStore()

    /// 与 Android 导航顺序对齐（去掉 iOS 不支持的「校园快递」入口）：
    /// 首页 → 校园卡 → 课表 → 成绩 → 考试 → 学习通 → 常用网站 → U净 → 工具箱/账户。
    static let defaultOrder: [AppPage] = [
        .home, .campusCard, .schedule, .grades, .exams,
        .learning, .quickLinks, .ujing, .toolbox, .account
    ]
    /// 上一版 iOS 默认顺序，仅用于启动时迁移到与 Android 对齐的顺序。
    private static let legacyDefaultOrder: [AppPage] = [
        .home, .campusCard, .schedule, .exams, .grades,
        .learning, .ujing, .quickLinks, .toolbox, .account
    ]
    /// 首页、工具箱和账户始终保留，避免隐藏后无法返回或没有设置入口。
    static let fixedPages: [AppPage] = [.home, .toolbox, .account]

    @Published private(set) var order: [AppPage]
    @Published private(set) var hiddenPages: [AppPage]

    private let defaults: UserDefaults
    private let storageKey: String

    init(
        defaults: UserDefaults = .standard,
        storageKey: String = NavigationPreferencesStore.defaultStorageKey
    ) {
        self.defaults = defaults
        self.storageKey = storageKey
        let restored = Self.restore(from: defaults, key: storageKey)
        order = restored.order
        hiddenPages = restored.hiddenPages
    }

    var visiblePages: [AppPage] {
        order.filter { isVisible($0) }
    }

    func isVisible(_ page: AppPage) -> Bool {
        Self.fixedPages.contains(page) || !hiddenPages.contains(page)
    }

    func setVisible(_ visible: Bool, for page: AppPage) {
        guard !Self.fixedPages.contains(page) else { return }
        if visible {
            guard hiddenPages.contains(page) else { return }
            hiddenPages = hiddenPages.filter { $0 != page }
        } else {
            guard !hiddenPages.contains(page) else { return }
            let requestedHidden = hiddenPages + [page]
            hiddenPages = Self.defaultOrder.filter {
                !Self.fixedPages.contains($0) && requestedHidden.contains($0)
            }
        }
        persist()
    }

    func canMoveUp(_ page: AppPage) -> Bool {
        canMove(page, offset: -1)
    }

    func canMoveDown(_ page: AppPage) -> Bool {
        canMove(page, offset: 1)
    }

    func moveUp(_ page: AppPage) {
        move(page, offset: -1)
    }

    func moveDown(_ page: AppPage) {
        move(page, offset: 1)
    }

    func reset() {
        defaults.removeObject(forKey: storageKey)
        order = Self.defaultOrder
        hiddenPages = []
    }

    private func canMove(_ page: AppPage, offset: Int) -> Bool {
        guard !Self.fixedPages.contains(page),
              let index = order.firstIndex(of: page) else { return false }
        let destination = index + offset
        return order.indices.contains(destination)
            && !Self.fixedPages.contains(order[destination])
    }

    private func move(_ page: AppPage, offset: Int) {
        guard canMove(page, offset: offset),
              let index = order.firstIndex(of: page) else { return }
        var nextOrder = order
        nextOrder.swapAt(index, index + offset)
        order = Self.normalizedOrder(from: nextOrder.map(\.rawValue))
        persist()
    }

    private func persist() {
        let payload = StoredPreferences(
            order: order.map(\.rawValue),
            hiddenPages: hiddenPages.map(\.rawValue)
        )
        guard let data = try? JSONEncoder().encode(payload) else { return }
        defaults.set(data, forKey: storageKey)
    }

    private static func restore(
        from defaults: UserDefaults,
        key: String
    ) -> (order: [AppPage], hiddenPages: [AppPage]) {
        guard let data = defaults.data(forKey: key),
              let payload = try? JSONDecoder().decode(StoredPreferences.self, from: data) else {
            return (defaultOrder, [])
        }
        let hiddenRawValues = Set(payload.hiddenPages)
        let restoredHidden = defaultOrder.filter {
            !fixedPages.contains($0) && hiddenRawValues.contains($0.rawValue)
        }
        let isLegacyDefault = payload.order == legacyDefaultOrder.map(\.rawValue)
        return (
            isLegacyDefault ? defaultOrder : normalizedOrder(from: payload.order),
            restoredHidden
        )
    }

    private static func normalizedOrder(from rawValues: [String]) -> [AppPage] {
        var optionalPages: [AppPage] = []
        for rawValue in rawValues {
            guard let page = AppPage(rawValue: rawValue),
                  !fixedPages.contains(page),
                  !optionalPages.contains(page) else { continue }
            optionalPages.append(page)
        }
        for page in defaultOrder
        where !fixedPages.contains(page) && !optionalPages.contains(page) {
            optionalPages.append(page)
        }
        return [.home] + optionalPages + [.toolbox, .account]
    }

    private struct StoredPreferences: Codable {
        let order: [String]
        let hiddenPages: [String]
    }

    static let defaultStorageKey = "ios-navigation-preferences-v1"
}
