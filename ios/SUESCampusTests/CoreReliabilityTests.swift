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
}
