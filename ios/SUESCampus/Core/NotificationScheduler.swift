import Foundation
import UserNotifications

/// 排期结果的结构化表达：调用方不再根据中文提示文案判断成功或失败。
enum ReminderScheduleOutcome: Equatable, Sendable {
    /// 当前没有通知权限；待发请求已清空。
    case unauthorized
    /// 本轮排期执行完成，`count` 为本轮保留的请求数，`failed` 为系统拒绝加入的数量。
    case scheduled(count: Int, failed: Int)
    /// 已有排期循环在执行，本次快照已并入最新值；结果由那次循环负责。
    case coalesced

    var isFailure: Bool {
        switch self {
        case .unauthorized:
            return true
        case let .scheduled(_, failed):
            return failed > 0
        case .coalesced:
            return false
        }
    }
}

/// 与 Android 三个 ReminderScheduler 对齐：
/// 课程未来 14 天最多 80 条、考试/学习通考试提前 2 小时、学习通作业按截止时间、
/// U净按预计结束时间；四类开关默认关闭。
enum NotificationScheduler {
    static func authorizationGranted() async -> Bool {
        let settings = await withCheckedContinuation {
            (continuation: CheckedContinuation<UNNotificationSettings, Never>) in
            UNUserNotificationCenter.current().getNotificationSettings {
                continuation.resume(returning: $0)
            }
        }
        return [.authorized, .provisional, .ephemeral].contains(settings.authorizationStatus)
    }

    static func cancelAll() {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        center.removeAllDeliveredNotifications()
    }

    static func requestPermission() async -> Bool {
        await withCheckedContinuation { (continuation: CheckedContinuation<Bool, Never>) in
            UNUserNotificationCenter.current().requestAuthorization(
                options: [.alert, .sound, .badge]
            ) { granted, _ in
                continuation.resume(returning: granted)
            }
        }
    }

    /// 只在系统尚未询问时弹窗；已拒绝时直接返回，避免每次刷新都重复请求。
    static func requestPermissionIfNeeded() async -> Bool {
        let status = await withCheckedContinuation {
            (continuation: CheckedContinuation<UNAuthorizationStatus, Never>) in
            UNUserNotificationCenter.current().getNotificationSettings {
                continuation.resume(returning: $0.authorizationStatus)
            }
        }
        if status == .notDetermined {
            return await requestPermission()
        }
        return [.authorized, .provisional, .ephemeral].contains(status)
    }

    /// 与工具箱的分项开关共用 key；与 Android 一致，未写过值时按关闭处理。
    enum Key {
        static let course = "notify.course"
        static let exam = "notify.exam"
        static let learning = "notify.learning"
        static let laundry = "notify.laundry"
    }

    static func isEnabled(_ key: String) -> Bool {
        UserDefaults.standard.object(forKey: key) as? Bool ?? false
    }

    /// 清空四个提醒开关（与工具箱 @AppStorage 共用同一批 key）。
    /// 调用方清空后应再 `await NotificationScheduler.schedule(snapshot:)` 以撤下旧提醒。
    static func clearPreferences() {
        let defaults = UserDefaults.standard
        for key in [Key.course, Key.exam, Key.learning, Key.laundry] {
            defaults.removeObject(forKey: key)
        }
    }

    /// 单飞 + 最新值合并：执行期间的多次提交只保留最后一份，结束后补跑一次。
    /// 既保证并发排期串行，也不会丢最后一次开关/刷新状态或堆积无界任务。
    actor LatestTaskRunner {
        private var pending: (() async -> Void)?
        private var running = false

        func submit(_ work: @escaping () async -> Void) async {
            pending = work
            guard !running else { return }
            running = true
            defer { running = false }
            while let next = pending {
                pending = nil
                await next()
            }
        }
    }

    private static let runner = LatestTaskRunner()

    /// 仅在调用方自己的快照真正执行时写入结果，避免把别的快照结果误报给当前调用。
    private final class OutcomeBox: @unchecked Sendable {
        var outcome: ReminderScheduleOutcome?
    }

    @discardableResult
    static func schedule(snapshot: AppSnapshot) async -> ReminderScheduleOutcome {
        let box = OutcomeBox()
        await runner.submit {
            box.outcome = await performSchedule(snapshot: snapshot)
        }
        return box.outcome ?? .coalesced
    }

    private static func performSchedule(snapshot: AppSnapshot) async -> ReminderScheduleOutcome {
        guard await authorizationGranted() else {
            // 权限被拒绝或撤销后，旧请求不会消失；留着会让用户重新授权时
            // 收到与当前课表/考试不一致的过期提醒，这里一并清空待发请求。
            UNUserNotificationCenter.current().removeAllPendingNotificationRequests()
            return .unauthorized
        }
        let center = UNUserNotificationCenter.current()
        let now = Date()

        var requests: [UNNotificationRequest] = []
        if isEnabled(Key.course) {
            requests += courseRequests(snapshot: snapshot, now: now)
        }
        if isEnabled(Key.exam) {
            requests += examRequests(snapshot: snapshot, now: now)
            requests += learningExamRequests(snapshot: snapshot, now: now)
        }
        if isEnabled(Key.learning) {
            requests += learningHomeworkRequests(snapshot: snapshot, now: now)
        }
        if isEnabled(Key.laundry),
           let order = snapshot.runningLaundry,
           order.estimatedEnd > now {
            requests.append(request(
                id: "laundry-\(order.orderId)",
                title: laundryTitle(order.kind),
                body: L10n.format("%@ · %@\n已到预计结束时间，请及时取出衣物。", order.storeName, order.deviceNo),
                fireDate: order.estimatedEnd
            ))
        }

        // iOS 最多只保留 64 条待发通知，超出部分会被系统静默丢弃。
        // 与 Android 的「按时间排序后只排最近的提醒」一致：按触发时间取最近 56 条，
        // App 每次回前台都会重排，窗口随时间自然前移。
        let selected = prioritized(requests)

        // 先把能加的成功加入，再清理本轮没有生成的旧请求：
        // 逐条 add 失败（权限被撤销、超过 64 条上限）时不会把已有提醒全部清空。
        var failed = 0
        for request in selected {
            do {
                try await center.add(request)
            } catch {
                failed += 1
                NSLog(
                    "通知排期失败 %@: %@",
                    request.identifier,
                    error.localizedDescription
                )
            }
        }
        if failed > 0 {
            NSLog("通知排期：\(failed)/\(selected.count) 条失败")
        }

        if requests.count > selected.count {
            NSLog(
                "通知排期：共 %d 条，超过上限，只排了最近的 %d 条",
                requests.count,
                selected.count
            )
        }

        let keep = Set(selected.map(\.identifier))
        let pending = await center.pendingNotificationRequests()
        let stale = pending.map(\.identifier).filter { !keep.contains($0) }
        if !stale.isEmpty {
            center.removePendingNotificationRequests(withIdentifiers: stale)
        }
        return .scheduled(count: selected.count, failed: failed)
    }

    // MARK: - 课程（未来 14 天，最多 80 条，提前 15 分钟）

    private static func courseRequests(snapshot: AppSnapshot, now: Date) -> [UNNotificationRequest] {
        let calendar = Calendar.current
        var occurrences: [(Date, CourseEntry)] = []
        for offset in 0 ... 14 {
            guard
                let day = calendar.date(
                    byAdding: .day,
                    value: offset,
                    to: calendar.startOfDay(for: now)
                )
            else { continue }
            let week = snapshot.courseWeek(on: day)
            guard week > 0 else { continue }
            let weekday = (calendar.component(.weekday, from: day) + 5) % 7 + 1
            for entry in snapshot.courses where entry.weekday == weekday && entry.occurs(inWeek: week) {
                guard
                    let start = AppSnapshot.combine(date: day, time: entry.startTime),
                    start > now
                else { continue }
                occurrences.append((start, entry))
            }
        }
        return occurrences
            .sorted { $0.0 < $1.0 }
            .prefix(80)
            .enumerated()
            .compactMap { index, item in
                let fireDate = item.0.addingTimeInterval(-15 * 60)
                guard fireDate > now else { return nil }
                var body = item.1.name
                if !item.1.room.isEmpty { body += " · \(item.1.room)" }
                body += "\n\(item.1.startTime)"
                if !item.1.endTime.isEmpty { body += "–\(item.1.endTime)" }
                return request(
                    id: "course-\(index)",
                    title: L10n.text("课程提醒"),
                    body: body,
                    fireDate: fireDate
                )
            }
    }

    // MARK: - 考试（提前 2 小时，最多 40 条）

    private static func examRequests(snapshot: AppSnapshot, now: Date) -> [UNNotificationRequest] {
        snapshot.exams
            .filter { $0.startAt > now }
            .sorted { $0.startAt < $1.startAt }
            .prefix(40)
            .compactMap { exam in
                let fireDate = exam.startAt.addingTimeInterval(-2 * 60 * 60)
                guard fireDate > now else { return nil }
                var body = exam.course.isEmpty ? L10n.text("考试") : exam.course
                body += "\n\(timeText(exam.startAt))"
                if !exam.location.isEmpty { body += " · \(exam.location)" }
                return request(
                    id: "exam-\(exam.id.uuidString)",
                    title: L10n.text("考试提醒"),
                    body: body,
                    fireDate: fireDate
                )
            }
    }

    // MARK: - 学习通（作业受 learning 开关控制，考试受 exam 开关控制，提前 2 小时）

    private static func learningHomeworkRequests(
        snapshot: AppSnapshot,
        now: Date
    ) -> [UNNotificationRequest] {
        snapshot.learning
            .filter { $0.kind == .homework }
            .compactMap { task -> (Date, LearningTask)? in
                guard let dueAt = task.dueAt, dueAt > now else { return nil }
                return (dueAt, task)
            }
            .sorted { $0.0 < $1.0 }
            .prefix(80)
            .compactMap { dueAt, task in
                let fireDate = dueAt.addingTimeInterval(-2 * 60 * 60)
                guard fireDate > now else { return nil }
                return request(
                    id: "homework-\(task.id.uuidString)",
                    title: L10n.text("学习通作业提醒"),
                    body: L10n.format("%@ · %@\n截止 %@", task.course.isEmpty ? task.title : task.course, task.title, timeText(dueAt)),
                    fireDate: fireDate
                )
            }
    }

    private static func learningExamRequests(
        snapshot: AppSnapshot,
        now: Date
    ) -> [UNNotificationRequest] {
        snapshot.learning
            .filter { $0.kind == .exam }
            .compactMap { task -> (Date, LearningTask)? in
                guard let startAt = task.dueAt, startAt > now else { return nil }
                return (startAt, task)
            }
            .sorted { $0.0 < $1.0 }
            .prefix(40)
            .compactMap { startAt, task in
                let fireDate = startAt.addingTimeInterval(-2 * 60 * 60)
                guard fireDate > now else { return nil }
                return request(
                    id: "learning-exam-\(task.id.uuidString)",
                    title: L10n.text("学习通考试提醒"),
                    body: L10n.format("%@ · %@\n开始 %@", task.course.isEmpty ? task.title : task.course, task.title, timeText(startAt)),
                    fireDate: fireDate
                )
            }
    }

    // MARK: - 工具

    private static func laundryTitle(_ kind: LaundryKind) -> String {
        switch kind {
        case .wash: L10n.text("洗衣已完成")
        case .dry: L10n.text("烘干已完成")
        case .water: L10n.text("U净订单已完成")
        }
    }

    private static func timeText(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "MM-dd HH:mm"
        return formatter.string(from: date)
    }

    /// iOS 64 条上限内按触发时间保留最近的一批。
    private static let maxPendingRequests = 56

    private static func prioritized(_ requests: [UNNotificationRequest]) -> [UNNotificationRequest] {
        let sorted = requests.sorted { fireDate(of: $0) < fireDate(of: $1) }
        return Array(sorted.prefix(maxPendingRequests))
    }

    private static func fireDate(of request: UNNotificationRequest) -> Date {
        guard let trigger = request.trigger as? UNCalendarNotificationTrigger,
              let date = Calendar.current.date(from: trigger.dateComponents) else {
            return .distantFuture
        }
        return date
    }

    private static func request(
        id: String,
        title: String,
        body: String,
        fireDate: Date
    ) -> UNNotificationRequest {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let trigger = UNCalendarNotificationTrigger(
            dateMatching: Calendar.current.dateComponents(
                [.year, .month, .day, .hour, .minute],
                from: fireDate
            ),
            repeats: false
        )
        return UNNotificationRequest(identifier: id, content: content, trigger: trigger)
    }
}
