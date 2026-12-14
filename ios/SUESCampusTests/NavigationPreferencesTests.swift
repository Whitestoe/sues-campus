import XCTest
@testable import SUESCampus

final class NavigationPreferencesTests: XCTestCase {
    private var suiteName: String!
    private var defaults: UserDefaults!
    private let storageKey = "navigation-test"

    override func setUp() {
        super.setUp()
        suiteName = "NavigationPreferencesTests.\(UUID().uuidString)"
        defaults = UserDefaults(suiteName: suiteName)
        defaults.removePersistentDomain(forName: suiteName)
    }

    override func tearDown() {
        defaults.removePersistentDomain(forName: suiteName)
        defaults = nil
        suiteName = nil
        super.tearDown()
    }

    func testDefaultsUseOriginalOrderAndVisibility() {
        let store = makeStore()

        XCTAssertEqual(store.order, [
            .home, .campusCard, .schedule, .exams, .grades,
            .learning, .ujing, .quickLinks, .toolbox, .account
        ])
        XCTAssertEqual(store.hiddenPages, [])
        XCTAssertEqual(store.visiblePages, store.order)
        XCTAssertTrue(AppPage.allCases.allSatisfy { store.isVisible($0) })
    }

    func testMovingOptionalPagesReordersAndPersists() {
        let store = makeStore()

        store.moveDown(.campusCard)
        XCTAssertEqual(Array(store.order.prefix(3)), [.home, .schedule, .campusCard])
        XCTAssertTrue(store.canMoveUp(.campusCard))

        store.moveDown(.quickLinks)
        XCTAssertEqual(store.order, [
            .home, .schedule, .campusCard, .exams, .grades,
            .learning, .ujing, .quickLinks, .toolbox, .account
        ])
        XCTAssertEqual(makeStore().order, store.order)
    }

    func testFixedPagesAndBoundariesCannotMove() {
        let store = makeStore()

        XCTAssertFalse(store.canMoveUp(.home))
        XCTAssertFalse(store.canMoveUp(.campusCard))
        XCTAssertFalse(store.canMoveDown(.quickLinks))
        XCTAssertFalse(store.canMoveUp(.toolbox))
        XCTAssertFalse(store.canMoveDown(.toolbox))
        XCTAssertFalse(store.canMoveUp(.account))
        XCTAssertFalse(store.canMoveDown(.account))
        XCTAssertTrue(store.canMoveUp(.quickLinks))

        store.moveDown(.home)
        store.moveUp(.campusCard)
        store.moveDown(.toolbox)
        store.moveDown(.account)
        XCTAssertEqual(store.order, NavigationPreferencesStore.defaultOrder)

        store.moveDown(.campusCard)
        let moved = store.order
        store.moveUp(.schedule)
        XCTAssertEqual(store.order, moved)
        XCTAssertFalse(store.canMoveUp(.schedule))
        XCTAssertFalse(store.canMoveDown(store.order[store.order.count - 3]))
    }

    func testVisibilityPersistsAndFixedPagesStayVisible() {
        let store = makeStore()

        for page in NavigationPreferencesStore.fixedPages {
            store.setVisible(false, for: page)
            XCTAssertTrue(store.isVisible(page))
        }
        XCTAssertEqual(store.hiddenPages, [])
        XCTAssertEqual(store.visiblePages, NavigationPreferencesStore.defaultOrder)

        store.setVisible(false, for: .campusCard)
        store.setVisible(false, for: .schedule)
        XCTAssertEqual(store.hiddenPages, [.campusCard, .schedule])
        XCTAssertFalse(store.visiblePages.contains(.campusCard))
        XCTAssertFalse(store.visiblePages.contains(.schedule))
        XCTAssertTrue(store.visiblePages.contains(.toolbox))
        XCTAssertTrue(store.visiblePages.contains(.account))

        let restored = makeStore()
        XCTAssertEqual(restored.hiddenPages, [.campusCard, .schedule])
        XCTAssertEqual(restored.visiblePages, store.visiblePages)

        restored.setVisible(true, for: .campusCard)
        XCTAssertEqual(makeStore().hiddenPages, [.schedule])
    }

    func testHidingEveryOptionalPageKeepsEssentialEntryPoints() {
        let store = makeStore()

        for page in store.order where !NavigationPreferencesStore.fixedPages.contains(page) {
            store.setVisible(false, for: page)
        }

        XCTAssertEqual(store.visiblePages, [.home, .toolbox, .account])
        XCTAssertEqual(makeStore().visiblePages, [.home, .toolbox, .account])
    }

    func testResetClearsStoredPreferencesAndRestoresDefaults() {
        let store = makeStore()
        store.moveDown(.campusCard)
        store.setVisible(false, for: .grades)
        XCTAssertNotNil(defaults.data(forKey: storageKey))

        store.reset()

        XCTAssertEqual(store.order, NavigationPreferencesStore.defaultOrder)
        XCTAssertEqual(store.hiddenPages, [])
        XCTAssertNil(defaults.object(forKey: storageKey))
        let restored = makeStore()
        XCTAssertEqual(restored.order, NavigationPreferencesStore.defaultOrder)
        XCTAssertEqual(restored.visiblePages, NavigationPreferencesStore.defaultOrder)
    }

    func testStoredRawValuesDropUnknownsAndDuplicatesAndPinFixedPages() throws {
        try writeJSON([
            "order": [
                "quickLinks", "unknown", "home", "quickLinks", "account",
                "grades", "toolbox", "toolbox", "campusCard"
            ],
            "hiddenPages": [
                "unknown", "home", "toolbox", "account", "campusCard", "campusCard"
            ]
        ])

        let store = makeStore()

        XCTAssertEqual(store.order, [
            .home, .quickLinks, .grades, .campusCard, .schedule, .exams,
            .learning, .ujing, .toolbox, .account
        ])
        XCTAssertEqual(
            Set(store.order.map(\.rawValue)),
            Set(AppPage.allCases.map(\.rawValue))
        )
        XCTAssertEqual(store.order.count, AppPage.allCases.count)
        XCTAssertEqual(store.order.first, .home)
        XCTAssertEqual(Array(store.order.suffix(2)), [.toolbox, .account])
        XCTAssertEqual(store.hiddenPages, [.campusCard])
        XCTAssertTrue(store.isVisible(.home))
        XCTAssertTrue(store.isVisible(.toolbox))
        XCTAssertTrue(store.isVisible(.account))

        store.moveUp(.home)
        XCTAssertEqual(store.order.first, .home)
        XCTAssertEqual(makeStore().order, store.order)
    }

    func testStoredOrderAppendsMissingPagesInDefaultOrder() throws {
        try writeJSON([
            "order": ["ujing"],
            "hiddenPages": []
        ])

        let store = makeStore()

        XCTAssertEqual(store.order, [
            .home, .ujing, .campusCard, .schedule, .exams, .grades,
            .learning, .quickLinks, .toolbox, .account
        ])
        XCTAssertEqual(store.visiblePages, store.order)
    }

    func testMalformedOrIncompletePersistedPayloadFallsBackToDefaults() throws {
        defaults.set(Data("{ not valid JSON".utf8), forKey: storageKey)
        assertDefaults(makeStore())

        defaults.set(Data("[]".utf8), forKey: storageKey)
        assertDefaults(makeStore())

        try writeJSON(["order": ["quickLinks"], "hiddenPages": "campusCard"])
        assertDefaults(makeStore())

        try writeJSON(["order": ["quickLinks"]])
        assertDefaults(makeStore())
    }

    private func makeStore() -> NavigationPreferencesStore {
        NavigationPreferencesStore(defaults: defaults, storageKey: storageKey)
    }

    private func assertDefaults(
        _ store: NavigationPreferencesStore,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        XCTAssertEqual(store.order, NavigationPreferencesStore.defaultOrder, file: file, line: line)
        XCTAssertEqual(store.hiddenPages, [], file: file, line: line)
        XCTAssertEqual(store.visiblePages, store.order, file: file, line: line)
    }

    private func writeJSON(_ object: [String: Any]) throws {
        let data = try JSONSerialization.data(withJSONObject: object)
        defaults.set(data, forKey: storageKey)
    }
}
