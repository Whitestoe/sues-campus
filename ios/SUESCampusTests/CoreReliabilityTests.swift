import Foundation
import XCTest
@testable import SUESCampus

/// 纯逻辑回归：校历周次、学习通可信范围合并、U净三态合并、通知排期合并与偏好重置。
final class CoreReliabilityTests: XCTestCase {

    // MARK: - 校历周次

    func testSemesterWeekStateBeforeStartUnknownAndBoundaries() {
        let calendar = Calendar.current
        let start = calendar.date(
            from: DateComponents(year: 2026, month: 9, day: 7, hour: 12)
        )!

        // 空快照没有可信开始日：未知而不是“第 1 周”。
        var snapshot = AppSnapshot.empty
        XCTAssertEqual(snapshot.weekState(on: start), .unknown)
        XCTAssertEqual(snapshot.currentWeek, 0)
        XCTAssertEqual(snapshot.courses(on: start), [])

        snapshot.semesterStart = start
        snapshot.serverCurrentWeek = nil
        func day(_ offset: Int) -> Date {
            calendar.date(byAdding: .day, value: offset, to: start)!
        }

        // 开学前 -1..-6 天：向零截断曾把它们算成第 1 周，现在必须是未开学。
        for offset in -6 ... -1 {
            XCTAssertEqual(snapshot.weekState(on: day(offset)), .beforeStart, "offset \(offset)")
            XCTAssertEqual(snapshot.courseWeek(on: day(offset)), 0, "offset \(offset)")
        }
        XCTAssertEqual(snapshot.weekState(on: day(0)), .week(1))
        XCTAssertEqual(snapshot.weekState(on: day(6)), .week(1))
        XCTAssertEqual(snapshot.weekState(on: day(7)), .week(2))
        XCTAssertEqual(snapshot.weekState(on: day(13)), .week(2))
        XCTAssertEqual(snapshot.weekState(on: day(14)), .week(3))
    }

    func testServerCurrentWeekFallbackStillReportsWeek() {
        var snapshot = AppSnapshot.empty
        snapshot.serverCurrentWeek = 3
        XCTAssertEqual(snapshot.currentWeek, 3)
        XCTAssertEqual(snapshot.semesterWeekState, .week(3))
    }

    private func makeCourse(weeks: String) -> CourseEntry {
        CourseEntry(
            name: "高等数学",
            teacher: "李老师",
            room: "A101",
            weekday: 1,
            startPeriod: 1,
            endPeriod: 2,
            weeks: weeks,
            startTime: "08:00",
            endTime: "09:40"
        )
    }

    func testEmptyWeeksNeverMatchAnyWeek() {
        let course = makeCourse(weeks: "  ")
        XCTAssertFalse(course.occurs(inWeek: 1))
        XCTAssertFalse(course.occurs(inWeek: 8))
        XCTAssertFalse(course.occurs(inWeek: 0))
    }

    func testWeeksRangeAndParitySegments() {
        let course = makeCourse(weeks: "1~5(单),6-16周")
        XCTAssertTrue(course.occurs(inWeek: 1))
        XCTAssertFalse(course.occurs(inWeek: 2))
        XCTAssertTrue(course.occurs(inWeek: 5))
        XCTAssertTrue(course.occurs(inWeek: 6))
        XCTAssertTrue(course.occurs(inWeek: 7))
        XCTAssertTrue(course.occurs(inWeek: 16))
        XCTAssertFalse(course.occurs(inWeek: 17))
        XCTAssertFalse(course.occurs(inWeek: 0))
        XCTAssertFalse(course.occurs(inWeek: -1))
        // 全角数字不是可识别的周次，不能误命中。
        XCTAssertFalse(makeCourse(weeks: "１-１６").occurs(inWeek: 1))
    }

    func testCourseListsDoNotTreatUnknownWeekAsEveryWeek() {
        let calendar = Calendar.current
        let start = calendar.date(
            from: DateComponents(year: 2026, month: 9, day: 7, hour: 12)
        )!
        let beforeStart = calendar.date(byAdding: .day, value: -3, to: start)!
        let nextWeek = calendar.date(byAdding: .day, value: 7, to: start)!
        var snapshot = AppSnapshot.empty
        snapshot.semesterStart = start
        snapshot.courses = [makeCourse(weeks: "1-16")]
        XCTAssertEqual(snapshot.courses(on: start).map(\.name), ["高等数学"], "2026-09-07 是周一，第 1 周命中")
        XCTAssertEqual(snapshot.courses(on: nextWeek).map(\.name), ["高等数学"], "第 2 周仍命中")
        XCTAssertTrue(snapshot.courses(on: beforeStart).isEmpty, "开学前不应命中任何课程")
        XCTAssertTrue(snapshot.courses(on: calendar.date(byAdding: .day, value: 1, to: start)!).isEmpty,
                      "周二不匹配周一课程")

        snapshot.courses = [makeCourse(weeks: "")]
        XCTAssertTrue(snapshot.courses(on: start).isEmpty, "空 weeks 不再匹配整学期")
    }

    // MARK: - 学习通可信范围合并

    private func makeTask(
        kind: LearningKind,
        title: String,
        course: String,
        due: Date?
    ) -> LearningTask {
        LearningTask(
            kind: kind,
            title: title,
            course: course,
            status: "未交",
            dueAt: due,
            active: true
        )
    }

    func testChaoxingMergeReplacesOnlyTrustedScopes() {
        let due = Date(timeIntervalSince1970: 2_000_000_000)
        let oldHomework = makeTask(kind: .homework, title: "旧作业", course: "高等数学", due: due)
        let oldExam = makeTask(kind: .exam, title: "旧考试", course: "高等数学", due: due)
        let otherCourse = makeTask(kind: .homework, title: "其他课程作业", course: "大学英语", due: due)
        let newHomework = makeTask(kind: .homework, title: "新作业", course: "高等数学", due: due)
        let result = ChaoxingFetchResult(
            tasks: [newHomework],
            trustedScopes: [ChaoxingFetchResult.Scope(course: "高等数学", kind: .homework)],
            attemptedCourses: ["高等数学", "大学英语"],
            isCourseListComplete: true,
            hasUnknownScopes: true
        )

        let merged = result.merged(with: [oldHomework, oldExam, otherCourse])
        XCTAssertTrue(merged.contains { $0.title == "新作业" })
        XCTAssertFalse(merged.contains { $0.title == "旧作业" }, "可信范围内的成功结果替换旧缓存")
        XCTAssertTrue(merged.contains { $0.title == "旧考试" }, "同课程未知类型保留旧缓存")
        XCTAssertTrue(merged.contains { $0.title == "其他课程作业" }, "其他课程的未知范围保留旧缓存")
    }

    func testChaoxingConfirmedEmptyClearsOnlyThatScope() {
        let due = Date(timeIntervalSince1970: 2_000_000_000)
        let oldHomework = makeTask(kind: .homework, title: "旧作业", course: "高等数学", due: due)
        let oldExam = makeTask(kind: .exam, title: "旧考试", course: "高等数学", due: due)
        let result = ChaoxingFetchResult(
            tasks: [],
            trustedScopes: [ChaoxingFetchResult.Scope(course: "高等数学", kind: .homework)],
            attemptedCourses: ["高等数学"],
            isCourseListComplete: false,
            hasUnknownScopes: false
        )

        let merged = result.merged(with: [oldHomework, oldExam])
        XCTAssertFalse(merged.contains { $0.title == "旧作业" }, "明确为空的可信范围清除旧作业")
        XCTAssertTrue(merged.contains { $0.title == "旧考试" }, "未列入可信范围的数据继续沿用")
    }

    func testChaoxingCompleteCourseListDropsRetiredCourseTasks() {
        let due = Date(timeIntervalSince1970: 2_000_000_000)
        let retired = makeTask(kind: .homework, title: "已退课作业", course: "已退课程", due: due)
        let kept = makeTask(kind: .exam, title: "保留考试", course: "高等数学", due: due)
        let result = ChaoxingFetchResult(
            tasks: [],
            trustedScopes: [],
            attemptedCourses: ["高等数学"],
            isCourseListComplete: true,
            hasUnknownScopes: true
        )

        let merged = result.merged(with: [retired, kept])
        XCTAssertFalse(merged.contains { $0.title == "已退课作业" })
        XCTAssertTrue(merged.contains { $0.title == "保留考试" })
    }

    // MARK: - U净三态合并

    private func makeOrder(id: String) -> LaundryOrder {
        LaundryOrder(
            orderId: id,
            status: 40,
            remainSeconds: 600,
            workMinutes: 40,
            deviceNo: "3号",
            storeName: "东区洗衣房",
            deviceTypeName: "滚筒洗衣机",
            fetchedAt: Date(timeIntervalSince1970: 1_900_000_000)
        )
    }

    private func makeRecord(at: Date) -> LaundryRecord {
        LaundryRecord(
            kind: .wash,
            title: "洗衣",
            location: "东区洗衣房",
            createdAt: at,
            amount: 4
        )
    }

    func testUjingUnknownRunningKeepsOldOrder() {
        var snapshot = AppSnapshot.empty
        let old = makeOrder(id: "old")
        let oldRecord = makeRecord(at: Date(timeIntervalSince1970: 1_899_999_000))
        snapshot.runningLaundry = old
        snapshot.laundry = [oldRecord]

        let partial = snapshot.mergeUjing(
            UjingResult(runningState: .unknown, history: []),
            now: Date(timeIntervalSince1970: 1_900_000_200)
        )

        XCTAssertTrue(partial)
        XCTAssertEqual(snapshot.runningLaundry?.orderId, "old")
        XCTAssertEqual(snapshot.runningLaundry?.fetchedAt, old.fetchedAt)
        XCTAssertTrue(snapshot.laundry.isEmpty, "历史查询成功时仍可独立更新")
    }

    func testUjingExplicitNoneClearsRunningOrder() {
        var snapshot = AppSnapshot.empty
        snapshot.runningLaundry = makeOrder(id: "old")

        let partial = snapshot.mergeUjing(UjingResult(runningState: .none, history: nil))

        XCTAssertNil(snapshot.runningLaundry, "仅明确无运行订单才清除")
        XCTAssertTrue(partial, "历史缺失属于部分结果")
    }

    func testUjingExplicitNoneWithHistoryIsComplete() {
        var snapshot = AppSnapshot.empty
        snapshot.runningLaundry = makeOrder(id: "old")
        let fresh = makeRecord(at: Date(timeIntervalSince1970: 1_900_000_100))

        let partial = snapshot.mergeUjing(
            UjingResult(runningState: .none, history: [fresh]),
            now: Date(timeIntervalSince1970: 1_900_000_200)
        )

        XCTAssertFalse(partial)
        XCTAssertNil(snapshot.runningLaundry)
        XCTAssertEqual(snapshot.laundry.map(\.id), [fresh.id])
    }

    func testUjingRunningReplacesOrderAndPreservesHistoryWhenMissing() {
        var snapshot = AppSnapshot.empty
        let oldRecord = makeRecord(at: Date(timeIntervalSince1970: 1_899_999_000))
        snapshot.laundry = [oldRecord]
        let newOrder = makeOrder(id: "new")

        let partial = snapshot.mergeUjing(
            UjingResult(runningState: .running(newOrder), history: nil),
            now: Date(timeIntervalSince1970: 1_900_000_200)
        )

        XCTAssertTrue(partial)
        XCTAssertEqual(snapshot.runningLaundry?.orderId, "new")
        XCTAssertEqual(snapshot.laundry.map(\.id), [oldRecord.id])
    }

    // MARK: - 响应结构解析

    func testPerfectCampusTransactionFailureIsDistinctFromConfirmedEmpty() throws {
        let client = PerfectCampusClient()
        XCTAssertThrowsError(try client.parseTransactions([
            "result_": false,
            "message_": "会话已失效"
        ])) { error in
            XCTAssertEqual(error as? PerfectCampusError, .unauthorized)
        }
        XCTAssertThrowsError(try client.parseTransactions([
            "result_": true,
            "body": ["unexpected": [String: Any]()]
        ])) { error in
            XCTAssertEqual(error as? PerfectCampusError, .invalidResponse)
        }
        XCTAssertThrowsError(try client.parseTransactions([
            "result_": true,
            "body": ["items": [["unexpected": 1]]]
        ])) { error in
            XCTAssertEqual(error as? PerfectCampusError, .invalidResponse)
        }
        XCTAssertThrowsError(try client.parseTransactions([
            "result_": true,
            "body": [String: Any]()
        ])) { error in
            XCTAssertEqual(error as? PerfectCampusError, .invalidResponse)
        }

        let emptyRows: [[String: Any]] = []
        XCTAssertTrue(try client.parseTransactions([
            "result_": true,
            "body": ["items": emptyRows]
        ]).isEmpty)

        let rows = try client.parseTransactions([
            "result_": true,
            "body": [
                "items": [[
                    "accdscrp": "一食堂",
                    "tranamt": "-12.50",
                    "businessopdt": "2026-12-28 12:00:00"
                ]]
            ]
        ])
        XCTAssertEqual(rows.count, 1)
        XCTAssertEqual(rows.first?.place, "一食堂")
        XCTAssertEqual(rows.first?.amount, -12.5)
        XCTAssertEqual(rows.first?.isExpense, true)
    }

    func testCampusCardMergeKeepsOldTransactionsUnlessDetailWasConfirmed() {
        let oldTransaction = CardTransaction(
            time: "2026-12-27 08:00:00",
            place: "旧食堂",
            amount: -8,
            category: "餐饮",
            isExpense: true
        )
        let existing = CampusCardSnapshot(
            balance: 10,
            cardNumber: "old-number",
            transactions: [oldTransaction],
            fetchedAt: .distantPast,
            needsLogin: false
        )
        let freshCard = CampusCardSnapshot(
            balance: 26.5,
            cardNumber: "new-number",
            transactions: [],
            fetchedAt: Date(),
            needsLogin: false
        )

        let partial = CampusCardFetchResult(card: freshCard, transactionsConfirmed: false)
            .merged(into: existing)
        XCTAssertEqual(partial.balance, 26.5)
        XCTAssertEqual(partial.cardNumber, "new-number")
        XCTAssertEqual(partial.transactions.map(\.place), ["旧食堂"])

        let confirmedEmpty = CampusCardFetchResult(card: freshCard, transactionsConfirmed: true)
            .merged(into: existing)
        XCTAssertTrue(confirmedEmpty.transactions.isEmpty)
    }

    func testUjingHistoryRowsRejectUnknownShapeButAcceptConfirmedEmpty() throws {
        let client = UjingClient()
        let malformed: [String: Any] = ["data": ["unexpected": [String: Any]()]]
        XCTAssertThrowsError(try client.historyRows(in: malformed))

        let emptyItems: [String: Any] = ["data": ["items": [[String: Any]]()]]
        XCTAssertTrue(try client.historyRows(in: emptyItems).isEmpty)

        let emptyData: [String: Any] = ["data": [String: Any]()]
        XCTAssertTrue(try client.historyRows(in: emptyData).isEmpty)

        let rows: [String: Any] = [
            "data": [
                ["orderId": "order-1", "createAt": "2026-12-28 12:00:00"]
            ]
        ]
        XCTAssertEqual(try client.historyRows(in: rows).count, 1)

        let rowsBehindNullData: [String: Any] = [
            "data": NSNull(),
            "items": [["orderId": "order-2", "createAt": "2026-12-28 12:00:00"]]
        ]
        XCTAssertEqual(try client.historyRows(in: rowsBehindNullData).count, 1)

        let rowsBehindMetadata: [String: Any] = [
            "data": ["total": 1],
            "items": [["orderId": "order-3", "createAt": "2026-12-28 12:00:00"]]
        ]
        XCTAssertEqual(try client.historyRows(in: rowsBehindMetadata).count, 1)
    }

    func testUjingRejectsMixedMalformedHistoryRows() async throws {
        let session = makeStubSession { request in
            let payload: [String: Any]
            switch request.url?.path {
            case "/api/v1/orders/running":
                payload = ["code": 0, "data": [[String: Any]]()]
            case "/api/v1/orders/history":
                payload = [
                    "code": 0,
                    "data": [
                        ["orderId": "valid-order", "createAt": "2026-12-28 12:00:00"],
                        ["orderId": "broken-order", "createAt": "not-a-date"]
                    ]
                ]
            case "/api/v1/water/waterOrderList":
                payload = ["code": 0, "data": [[String: Any]]()]
            default:
                throw URLError(.badURL)
            }
            return (200, try JSONSerialization.data(withJSONObject: payload))
        }
        defer { session.invalidateAndCancel() }
        let client = UjingClient(session: session)
        let auth = UjingSession(
            token: "token",
            phone: "13800000000",
            savedAt: Date(timeIntervalSince1970: 1_900_000_000)
        )

        let result = try await client.fetch(session: auth)

        XCTAssertEqual(result.runningState, .none)
        XCTAssertNil(result.history, "历史中任意一行损坏时，整批历史都不可用于替换旧缓存")
    }

    func testUjingHTTPUnauthorizedWithoutJSONBodyIsRecognized() async {
        let session = makeStubSession { _ in
            (401, Data("<html>login required</html>".utf8))
        }
        defer { session.invalidateAndCancel() }
        let client = UjingClient(session: session)

        do {
            try await client.sendCode(phone: "13800000000")
            XCTFail("401 must not be treated as a generic response failure")
        } catch {
            XCTAssertEqual(error as? UjingClientError, .unauthorized)
        }
    }

    func testPerfectCampusFetchKeepsBalanceWhenTransactionShapeIsInvalid() async throws {
        let lock = NSLock()
        var callCount = 0
        let session = makeStubSession { _ in
            lock.lock()
            callCount += 1
            let current = callCount
            lock.unlock()
            let payload: [String: Any] = current == 1
                ? ["result_": true, "body": ["balance": "12.50"]]
                : [
                    "result_": true,
                    "body": ["items": [["unexpected": 1]]]
                ]
            return (200, try JSONSerialization.data(withJSONObject: payload))
        }
        defer { session.invalidateAndCancel() }
        let client = PerfectCampusClient(session: session)

        let result = try await client.fetchCard(session: makeCampusSession())

        XCTAssertEqual(result.card.balance, 12.5)
        XCTAssertFalse(result.transactionsConfirmed)
        XCTAssertTrue(result.card.transactions.isEmpty)
    }

    func testPerfectCampusFetchKeepsWholeOldTransactionsWhenAnyRowIsInvalid() async throws {
        let lock = NSLock()
        var callCount = 0
        let session = makeStubSession { _ in
            lock.lock()
            callCount += 1
            let current = callCount
            lock.unlock()
            let payload: [String: Any] = current == 1
                ? ["result_": true, "body": ["balance": "12.50"]]
                : [
                    "result_": true,
                    "body": [
                        "items": [
                            ["accdscrp": "一食堂", "tranamt": "-8", "opdt": "2026-12-28 12:00:00"],
                            ["unexpected": 1]
                        ]
                    ]
                ]
            return (200, try JSONSerialization.data(withJSONObject: payload))
        }
        defer { session.invalidateAndCancel() }
        let client = PerfectCampusClient(session: session)

        let result = try await client.fetchCard(session: makeCampusSession())

        XCTAssertEqual(result.card.balance, 12.5)
        XCTAssertFalse(result.transactionsConfirmed)
        XCTAssertTrue(result.card.transactions.isEmpty, "混合异常行不能变成只含部分记录的已确认结果")
    }

    func testPerfectCampusFetchRethrowsBusinessAuthFailureFromTransactions() async throws {
        let lock = NSLock()
        var callCount = 0
        let session = makeStubSession { _ in
            lock.lock()
            callCount += 1
            let current = callCount
            lock.unlock()
            let payload: [String: Any] = current == 1
                ? ["result_": true, "body": ["balance": "12.50"]]
                : ["result_": false, "message_": "会话已失效"]
            return (200, try JSONSerialization.data(withJSONObject: payload))
        }
        defer { session.invalidateAndCancel() }
        let client = PerfectCampusClient(session: session)

        do {
            _ = try await client.fetchCard(session: makeCampusSession())
            XCTFail("A business auth failure must not become a partial balance update")
        } catch {
            XCTAssertEqual(error as? PerfectCampusError, .unauthorized)
        }
    }

    // MARK: - 演示模式下的真实快照清理

    @MainActor
    func testDemoLearningLogoutClearsPersistedRealTasksOnly() throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previous = defaults.data(forKey: key)
        defer { restoreSnapshotData(previous, key: key, defaults: defaults) }

        var real = AppSnapshot.empty
        real.semester = "2026-2027-1"
        real.learning = [
            makeTask(
                kind: .homework,
                title: "真实作业",
                course: "高等数学",
                due: Date(timeIntervalSince1970: 2_000_000_000)
            )
        ]
        real.card.balance = 42
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let store = AppStore(secureStore: makeTestSecureStore())
        XCTAssertFalse(store.isDemoData)
        store.restoreDemo()
        XCTAssertTrue(store.isDemoData)
        store.logoutLearning()

        let saved = try JSONDecoder().decode(
            AppSnapshot.self,
            from: XCTUnwrap(defaults.data(forKey: key))
        )
        XCTAssertTrue(saved.learning.isEmpty)
        XCTAssertEqual(saved.semester, "2026-2027-1")
        XCTAssertEqual(saved.card.balance, 42)
    }

    @MainActor
    func testDemoCampusLogoutMarksPersistedCardNeedsLoginWithoutLosingData() throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previous = defaults.data(forKey: key)
        defer { restoreSnapshotData(previous, key: key, defaults: defaults) }

        var real = AppSnapshot.empty
        real.learning = [
            makeTask(
                kind: .exam,
                title: "真实考试",
                course: "大学英语",
                due: Date(timeIntervalSince1970: 2_000_000_000)
            )
        ]
        real.card = CampusCardSnapshot(
            balance: 88,
            cardNumber: "20261228",
            transactions: [
                CardTransaction(
                    time: "2026-12-27 08:00:00",
                    place: "旧食堂",
                    amount: -8,
                    category: "餐饮",
                    isExpense: true
                )
            ],
            fetchedAt: Date(timeIntervalSince1970: 1_900_000_000),
            needsLogin: false
        )
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let store = AppStore(secureStore: makeTestSecureStore())
        store.restoreDemo()
        store.logoutPerfectCampus()

        let saved = try JSONDecoder().decode(
            AppSnapshot.self,
            from: XCTUnwrap(defaults.data(forKey: key))
        )
        XCTAssertTrue(saved.card.needsLogin)
        XCTAssertEqual(saved.card.balance, 88)
        XCTAssertEqual(saved.card.cardNumber, "20261228")
        XCTAssertEqual(saved.card.transactions.map(\.place), ["旧食堂"])
        XCTAssertEqual(saved.learning.map(\.title), ["真实考试"])
    }

    @MainActor
    func testUjingUnauthorizedRefreshClearsPersistedSessionAndRunningOrder() async throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previousSnapshot = defaults.data(forKey: key)
        defer { restoreSnapshotData(previousSnapshot, key: key, defaults: defaults) }

        let secureStore = makeTestSecureStore()
        let session = UjingSession(
            token: "expired-token",
            phone: "13800000000",
            savedAt: Date(timeIntervalSince1970: 1_900_000_000)
        )
        try secureStore.set(
            String(decoding: JSONEncoder().encode(session), as: UTF8.self),
            for: "ujing.session"
        )
        defer { secureStore.remove("ujing.session") }

        var real = AppSnapshot.empty
        real.semester = "2026-2027-1"
        real.runningLaundry = makeLaundryOrder(orderId: "real-order")
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let urlSession = makeStubSession { _ in (401, Data()) }
        defer { urlSession.invalidateAndCancel() }
        let store = AppStore(
            secureStore: secureStore,
            ujingClient: UjingClient(session: urlSession)
        )
        XCTAssertTrue(store.ujingLoggedIn)

        await store.refreshUjing()

        XCTAssertFalse(store.ujingLoggedIn)
        XCTAssertNil(secureStore.string(for: "ujing.session"))
        XCTAssertNil(store.snapshot.runningLaundry)
        XCTAssertNil(store.notificationSnapshot.runningLaundry)
        let saved = try JSONDecoder().decode(
            AppSnapshot.self,
            from: XCTUnwrap(defaults.data(forKey: key))
        )
        XCTAssertNil(saved.runningLaundry)
        XCTAssertEqual(saved.semester, "2026-2027-1")
    }

    @MainActor
    func testCampusUnauthorizedRefreshMarksPersistedCardNeedsLogin() async throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previousSnapshot = defaults.data(forKey: key)
        defer { restoreSnapshotData(previousSnapshot, key: key, defaults: defaults) }

        let secureStore = makeTestSecureStore()
        let session = makeCampusSession()
        try secureStore.set(
            String(decoding: JSONEncoder().encode(session), as: UTF8.self),
            for: "perfect-campus.session"
        )
        defer { secureStore.remove("perfect-campus.session") }

        var real = AppSnapshot.empty
        real.card = CampusCardSnapshot(
            balance: 20,
            cardNumber: "20261228",
            transactions: [],
            fetchedAt: .distantPast,
            needsLogin: false
        )
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let urlSession = makeStubSession { _ in (401, Data()) }
        defer { urlSession.invalidateAndCancel() }
        let store = AppStore(
            secureStore: secureStore,
            perfectCampusClient: PerfectCampusClient(session: urlSession)
        )
        XCTAssertTrue(store.campusLoggedIn)

        await store.refreshCampusCard()

        XCTAssertFalse(store.campusLoggedIn)
        XCTAssertTrue(store.snapshot.card.needsLogin)
        XCTAssertNil(secureStore.string(for: "perfect-campus.session"))
        let saved = try JSONDecoder().decode(
            AppSnapshot.self,
            from: XCTUnwrap(defaults.data(forKey: key))
        )
        XCTAssertTrue(saved.card.needsLogin)
        XCTAssertEqual(saved.card.balance, 20)
    }

    @MainActor
    func testDemoUjingLogoutClearsVisibleAndPersistedRunningOrder() throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previousSnapshot = defaults.data(forKey: key)
        defer { restoreSnapshotData(previousSnapshot, key: key, defaults: defaults) }

        var real = AppSnapshot.empty
        real.semester = "2026-2027-1"
        real.runningLaundry = makeLaundryOrder(orderId: "real-order")
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let store = AppStore(secureStore: makeTestSecureStore())
        store.restoreDemo()
        store.snapshot.runningLaundry = makeLaundryOrder(orderId: "demo-order")
        store.logoutUjing()

        XCTAssertNil(store.snapshot.runningLaundry)
        XCTAssertNil(store.notificationSnapshot.runningLaundry)
        let saved = try JSONDecoder().decode(
            AppSnapshot.self,
            from: XCTUnwrap(defaults.data(forKey: key))
        )
        XCTAssertNil(saved.runningLaundry)
        XCTAssertEqual(saved.semester, "2026-2027-1")
    }

    @MainActor
    func testNotificationSnapshotUsesRealDataWhileDemoIsDisplayed() throws {
        let defaults = UserDefaults.standard
        let key = "ios-app-snapshot-v1"
        let previousSnapshot = defaults.data(forKey: key)
        defer { restoreSnapshotData(previousSnapshot, key: key, defaults: defaults) }

        var real = AppSnapshot.empty
        real.learning = [
            makeTask(
                kind: .homework,
                title: "真实作业",
                course: "高等数学",
                due: Date(timeIntervalSince1970: 2_000_000_000)
            )
        ]
        real.card.balance = 42
        defaults.set(try JSONEncoder().encode(real), forKey: key)

        let store = AppStore(secureStore: makeTestSecureStore())
        store.restoreDemo()

        XCTAssertTrue(store.isDemoData)
        XCTAssertEqual(store.notificationSnapshot.learning.map(\.title), ["真实作业"])
        XCTAssertEqual(store.notificationSnapshot.card.balance, 42)

        defaults.removeObject(forKey: key)
        let emptyStore = AppStore(secureStore: makeTestSecureStore())
        emptyStore.restoreDemo()

        XCTAssertTrue(emptyStore.isDemoData)
        XCTAssertTrue(emptyStore.notificationSnapshot.learning.isEmpty)
        XCTAssertEqual(emptyStore.notificationSnapshot.card.balance, 0)
    }

    // MARK: - 通知排期 latest-wins 与偏好重置

    private actor RunnerProbe {
        private(set) var started: [Int] = []
        private(set) var finished: [Int] = []

        func markStarted(_ id: Int) { started.append(id) }
        func markFinished(_ id: Int) { finished.append(id) }
        func snapshot() -> ([Int], [Int]) { (started, finished) }
    }

    private actor AsyncGate {
        private var opened = false
        private var waiters: [CheckedContinuation<Void, Never>] = []

        func wait() async {
            if opened { return }
            await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
                waiters.append(continuation)
            }
        }

        func open() {
            opened = true
            let pending = waiters
            waiters.removeAll()
            for continuation in pending { continuation.resume() }
        }
    }

    private func waitUntil(
        timeout: TimeInterval = 5,
        _ condition: @escaping () async -> Bool
    ) async throws {
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            if await condition() { return }
            try await Task.sleep(nanoseconds: 2_000_000)
        }
        XCTFail("等待条件超时")
    }

    func testLatestTaskRunnerCoalescesToLatestSubmission() async throws {
        let runner = NotificationScheduler.LatestTaskRunner()
        let probe = RunnerProbe()
        let gate = AsyncGate()

        let first = Task {
            await runner.submit {
                await probe.markStarted(1)
                await gate.wait()
                await probe.markFinished(1)
            }
        }
        try await waitUntil { await probe.started == [1] }

        // 执行期间的多次提交都返回，只保留最后一份。
        await runner.submit {
            await probe.markStarted(2)
            await probe.markFinished(2)
        }
        await runner.submit {
            await probe.markStarted(3)
            await probe.markFinished(3)
        }
        await runner.submit {
            await probe.markStarted(4)
            await probe.markFinished(4)
        }
        await gate.open()
        await first.value
        try await waitUntil { await probe.finished.contains(4) }

        let (started, finished) = await probe.snapshot()
        XCTAssertEqual(started, [1, 4])
        XCTAssertEqual(finished, [1, 4])
    }

    func testLatestTaskRunnerRunsAgainAfterIdle() async {
        let runner = NotificationScheduler.LatestTaskRunner()
        let probe = RunnerProbe()

        await runner.submit { await probe.markStarted(1) }
        await runner.submit { await probe.markStarted(2) }

        let started = await probe.started
        XCTAssertEqual(started, [1, 2])
    }

    func testClearPreferencesResetsAllReminderToggles() {
        let keys = [
            NotificationScheduler.Key.course,
            NotificationScheduler.Key.exam,
            NotificationScheduler.Key.learning,
            NotificationScheduler.Key.laundry
        ]
        let defaults = UserDefaults.standard
        let previous = keys.map { defaults.object(forKey: $0) }
        defer {
            for (key, value) in zip(keys, previous) {
                if let value {
                    defaults.set(value, forKey: key)
                } else {
                    defaults.removeObject(forKey: key)
                }
            }
        }

        for key in keys {
            defaults.set(true, forKey: key)
            XCTAssertTrue(NotificationScheduler.isEnabled(key))
        }

        NotificationScheduler.clearPreferences()

        for key in keys {
            XCTAssertFalse(NotificationScheduler.isEnabled(key))
            XCTAssertNil(defaults.object(forKey: key))
        }
    }

    // MARK: - 首页分钟时钟、状态严重级别与排期结果

    func testHomeClockSchedulesNextMinuteBoundary() {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0)!
        let date = calendar.date(from: DateComponents(
            year: 2026, month: 12, day: 29, hour: 10, minute: 5, second: 30
        ))!

        let boundary = HomeClock.nextMinuteBoundary(after: date, calendar: calendar)
        XCTAssertEqual(boundary.timeIntervalSince(date), 30, accuracy: 0.001)
        XCTAssertEqual(calendar.component(.minute, from: boundary), 6)
        XCTAssertEqual(calendar.component(.second, from: boundary), 0)

        // 恰好落在整分钟时继续推进到下一分钟，避免 sleep 返回后立刻空转。
        let next = HomeClock.nextMinuteBoundary(after: boundary, calendar: calendar)
        XCTAssertEqual(next.timeIntervalSince(boundary), 60, accuracy: 0.001)
    }

    func testHomeClockCountdownTextUsesStableMinuteSecondFormat() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)

        XCTAssertEqual(HomeClock.countdownText(to: now.addingTimeInterval(-5), from: now), "00:00")
        XCTAssertEqual(HomeClock.countdownText(to: now, from: now), "00:00")
        XCTAssertEqual(HomeClock.countdownText(to: now.addingTimeInterval(59), from: now), "00:59")
        XCTAssertEqual(HomeClock.countdownText(to: now.addingTimeInterval(3599.9), from: now), "59:59")
        XCTAssertEqual(HomeClock.countdownText(to: now.addingTimeInterval(3600), from: now), "1:00:00")
        XCTAssertEqual(HomeClock.countdownText(to: now.addingTimeInterval(3661), from: now), "1:01:01")
    }

    func testReminderScheduleOutcomeClassifiesFailureExplicitly() {
        XCTAssertTrue(ReminderScheduleOutcome.unauthorized.isFailure)
        XCTAssertTrue(ReminderScheduleOutcome.scheduled(count: 3, failed: 1).isFailure)
        XCTAssertFalse(ReminderScheduleOutcome.scheduled(count: 3, failed: 0).isFailure)
        XCTAssertFalse(ReminderScheduleOutcome.scheduled(count: 0, failed: 0).isFailure)
        XCTAssertFalse(ReminderScheduleOutcome.coalesced.isFailure)
    }

    @MainActor
    func testEmptyAcademicSyncReportsFailureStatus() {
        let store = AppStore(secureStore: makeTestSecureStore())
        store.applyAcademic(
            AcademicSyncResult(
                semester: "",
                semesterStart: .distantPast,
                currentWeek: 0,
                courses: [],
                exams: [],
                scores: []
            )
        )

        XCTAssertEqual(
            store.status,
            StatusUpdate(
                text: L10n.text("教务数据解析为空，已保留原有内容"),
                severity: .failure
            )
        )
        XCTAssertTrue(store.status.isError)
    }

    private func makeStubSession(
        _ handler: @escaping (URLRequest) throws -> (Int, Data)
    ) -> URLSession {
        StubURLProtocol.handler = handler
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [StubURLProtocol.self]
        return URLSession(configuration: configuration)
    }

    private func makeTestSecureStore() -> any SecureStoring {
        InMemorySecureStore()
    }

    private func makeCampusSession() -> PerfectCampusSession {
        PerfectCampusSession(
            deviceId: "test-device",
            sessionId: "test-session",
            appKey: String(repeating: "a", count: 24),
            phone: "13800000000",
            studentNo: nil,
            customerId: nil,
            savedAt: Date(timeIntervalSince1970: 1_900_000_000)
        )
    }

    private func makeLaundryOrder(orderId: String) -> LaundryOrder {
        LaundryOrder(
            orderId: orderId,
            status: 40,
            remainSeconds: 600,
            workMinutes: 30,
            deviceNo: "01",
            storeName: "测试洗衣房",
            deviceTypeName: "滚筒洗衣机",
            fetchedAt: Date(timeIntervalSince1970: 1_900_000_000)
        )
    }

    private func restoreSnapshotData(
        _ data: Data?,
        key: String,
        defaults: UserDefaults
    ) {
        if let data {
            defaults.set(data, forKey: key)
        } else {
            defaults.removeObject(forKey: key)
        }
    }
}

private final class InMemorySecureStore: SecureStoring {
    private var values: [String: String] = [:]

    func set(_ value: String, for key: String) throws {
        values[key] = value
    }

    func string(for key: String) -> String? {
        values[key]
    }

    @discardableResult
    func remove(_ key: String) -> Bool {
        values.removeValue(forKey: key) != nil
    }
}

private final class StubURLProtocol: URLProtocol {
    static var handler: ((URLRequest) throws -> (Int, Data))?

    override class func canInit(with request: URLRequest) -> Bool {
        true
    }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest {
        request
    }

    override func startLoading() {
        guard let handler = Self.handler, let url = request.url else {
            client?.urlProtocol(self, didFailWithError: URLError(.cannotConnectToHost))
            return
        }
        do {
            let (status, data) = try handler(request)
            guard let response = HTTPURLResponse(
                url: url,
                statusCode: status,
                httpVersion: nil,
                headerFields: ["Content-Type": "application/json"]
            ) else {
                client?.urlProtocol(self, didFailWithError: URLError(.badServerResponse))
                return
            }
            client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: data)
            client?.urlProtocolDidFinishLoading(self)
        } catch {
            client?.urlProtocol(self, didFailWithError: error)
        }
    }

    override func stopLoading() {}
}
