import Foundation
import SwiftUI

@MainActor
final class AppStore: ObservableObject {
    @Published var page: AppPage = .home
    @Published var sidebarOpen = false
    @Published var snapshot: AppSnapshot
    @Published var homeWidgets: [HomeWidgetKind]
    @Published var isDemoData: Bool
    @Published var statusMessage = ""

    private let secureStore = SecureStore()
    private let snapshotKey = "ios-app-snapshot-v1"
    private let widgetsKey = "ios-home-widgets-v1"

    init() {
        let stored = Self.load(AppSnapshot.self, key: "ios-app-snapshot-v1")
        snapshot = stored ?? .demo
        isDemoData = stored == nil
        let storedWidgets = UserDefaults.standard.stringArray(forKey: "ios-home-widgets-v1") ?? []
        let parsed = storedWidgets.compactMap(HomeWidgetKind.init(rawValue:))
        homeWidgets = parsed.isEmpty ? [
            .nextClassWide,
            .campusCardCompact,
            .ujingCompact,
            .learningCompact,
            .examCompact,
            .gradesCompact
        ] : parsed
    }

    var nextCourse: (CourseEntry, Date)? {
        snapshot.nextCourse()
    }

    var nextExam: ExamEntry? {
        snapshot.exams
            .filter { $0.startAt >= Date() }
            .min { $0.startAt < $1.startAt }
    }

    var activeLearning: [LearningTask] {
        snapshot.learning
            .filter(\.active)
            .sorted { ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture) }
    }

    var thisMonthLaundrySpend: Double {
        let calendar = Calendar.current
        return snapshot.laundry
            .filter { calendar.isDate($0.createdAt, equalTo: Date(), toGranularity: .month) }
            .compactMap(\.amount)
            .reduce(0, +)
    }

    func navigate(_ target: AppPage) {
        page = target
        sidebarOpen = false
    }

    func addWidget(_ widget: HomeWidgetKind) {
        guard !homeWidgets.contains(widget) else { return }
        homeWidgets.append(widget)
        persistWidgets()
    }

    func removeWidget(_ widget: HomeWidgetKind) {
        homeWidgets.removeAll { $0 == widget }
        persistWidgets()
    }

    func moveWidget(from source: HomeWidgetKind, to target: HomeWidgetKind) {
        guard source != target,
              let from = homeWidgets.firstIndex(of: source),
              let to = homeWidgets.firstIndex(of: target) else { return }
        homeWidgets.move(fromOffsets: IndexSet(integer: from), toOffset: to > from ? to + 1 : to)
        persistWidgets()
    }

    func saveSnapshot() {
        Self.save(snapshot, key: snapshotKey)
        isDemoData = false
        statusMessage = "已保存到本机"
    }

    func clearAllData() {
        snapshot = .empty
        homeWidgets = [.nextClassWide]
        UserDefaults.standard.removeObject(forKey: snapshotKey)
        secureStore.remove("academic.username")
        secureStore.remove("academic.password")
        persistWidgets()
        isDemoData = false
        statusMessage = "本地数据已清空"
    }

    func restoreDemo() {
        snapshot = .demo
        isDemoData = true
        saveSnapshot()
        statusMessage = "已载入演示数据"
    }

    func saveAcademicCredentials(username: String, password: String) {
        do {
            try secureStore.set(username, for: "academic.username")
            try secureStore.set(password, for: "academic.password")
            statusMessage = "教务账号已保存到 Keychain"
        } catch {
            statusMessage = "账号保存失败：\(error.localizedDescription)"
        }
    }

    var savedAcademicUsername: String {
        secureStore.string(for: "academic.username") ?? ""
    }

    private func persistWidgets() {
        UserDefaults.standard.set(homeWidgets.map(\.rawValue), forKey: widgetsKey)
    }

    private static func load<T: Decodable>(_ type: T.Type, key: String) -> T? {
        guard let data = UserDefaults.standard.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(type, from: data)
    }

    private static func save<T: Encodable>(_ value: T, key: String) {
        guard let data = try? JSONEncoder().encode(value) else { return }
        UserDefaults.standard.set(data, forKey: key)
    }
}
