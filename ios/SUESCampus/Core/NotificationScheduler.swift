import Foundation
import UserNotifications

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

    /// 与工具箱的分项开关共用 key；默认开启，未写过值时按 true 处理。
    enum Key {
        static let course = "notify.course"
        static let exam = "notify.exam"
        static let learning = "notify.learning"
        static let laundry = "notify.laundry"
    }

    static func isEnabled(_ key: String) -> Bool {
        UserDefaults.standard.object(forKey: key) as? Bool ?? true
    }

    static func schedule(snapshot: AppSnapshot) async {
        guard await authorizationGranted() else {
            // 权限被拒绝或撤销后，旧请求不会消失；留着会让用户重新授权时
            // 收到与当前课表/考试不一致的过期提醒，这里一并清空待发请求。
            UNUserNotificationCenter.current().removeAllPendingNotificationRequests()
            return
        }
        let center = UNUserNotificationCenter.current()

        var requests: [UNNotificationRequest] = []
        if isEnabled(Key.course), let (course, start) = snapshot.nextCourse() {
            let fireDate = start.addingTimeInterval(-15 * 60)
            if fireDate > Date() {
                requests.append(request(
                    id: "course-\(course.id.uuidString)",
                    title: "15 分钟后上课",
                    body: "\(course.name) · \(course.room)",
                    fireDate: fireDate
                ))
            }
        }
        if isEnabled(Key.exam) {
            for exam in snapshot.exams.filter({ $0.startAt > Date() }).prefix(3) {
                let fireDate = exam.startAt.addingTimeInterval(-2 * 60 * 60)
                if fireDate > Date() {
                    requests.append(request(
                        id: "exam-\(exam.id.uuidString)",
                        title: "考试还有 2 小时",
                        body: "\(exam.course) · \(exam.location)",
                        fireDate: fireDate
                    ))
                }
            }
        }
        if isEnabled(Key.learning) {
            for task in snapshot.learning.filter(\.active).prefix(10) {
                guard let dueAt = task.dueAt else { continue }
                let fireDate = dueAt.addingTimeInterval(-2 * 60 * 60)
                if fireDate > Date() {
                    requests.append(request(
                        id: "learning-\(task.id.uuidString)",
                        title: "\(task.kind.rawValue)提醒",
                        body: "\(task.course) · \(task.title)",
                        fireDate: fireDate
                    ))
                }
            }
        }
        if isEnabled(Key.laundry),
           let order = snapshot.runningLaundry,
           order.estimatedEnd > Date() {
            requests.append(request(
                id: "laundry-\(order.orderId)",
                title: "\(order.kind.rawValue)即将结束",
                body: "\(order.storeName) · \(order.deviceNo)\n已到预计结束时间，请及时取出衣物。",
                fireDate: order.estimatedEnd
            ))
        }

        // 先把能加的成功加入，再清理本轮没有生成的旧请求：
        // 逐条 add 失败（权限被撤销、超过 64 条上限）时不会把已有提醒全部清空。
        var failed = 0
        for request in requests {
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
            NSLog("通知排期：\(failed)/\(requests.count) 条失败")
        }

        let keep = Set(requests.map(\.identifier))
        let pending = await center.pendingNotificationRequests()
        let stale = pending.map(\.identifier).filter { !keep.contains($0) }
        if !stale.isEmpty {
            center.removePendingNotificationRequests(withIdentifiers: stale)
        }
    }

    private static func request(id: String, title: String, body: String, fireDate: Date) -> UNNotificationRequest {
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
