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

    static func schedule(snapshot: AppSnapshot) async {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()

        var requests: [UNNotificationRequest] = []
        if let (course, start) = snapshot.nextCourse() {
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
        if let order = snapshot.runningLaundry, order.estimatedEnd > Date() {
            requests.append(request(
                id: "laundry-\(order.orderId)",
                title: "\(order.kind.rawValue)即将结束",
                body: "\(order.storeName) · \(order.deviceNo)\n已到预计结束时间，请及时取出衣物。",
                fireDate: order.estimatedEnd
            ))
        }

        for request in requests {
            try? await center.add(request)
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
