import Foundation
import SwiftUI
import WebKit

/// 全局状态提示：成功/失败由产生状态的调用方显式标注，
/// 展示层不再根据中文文案猜测颜色。
struct StatusUpdate: Equatable, Sendable {
    enum Severity: Equatable, Sendable {
        case info
        case success
        case failure
    }

    var text: String = ""
    var severity: Severity = .info

    var isError: Bool { severity == .failure }

    static let empty = StatusUpdate()
}

@MainActor
final class AppStore: ObservableObject {
    @Published var page: AppPage = .home {
        didSet { UserDefaults.standard.set(page.rawValue, forKey: Self.pageKey) }
    }
    @Published var sidebarOpen = false
    @Published var homeEditing = false
    @Published var snapshot: AppSnapshot
    @Published var homeWidgets: [HomeWidgetKind]
    @Published var academicHistory: [AcademicTermSnapshot]
    @Published var isDemoData: Bool
    @Published private(set) var status = StatusUpdate.empty
    @Published var ujingBusy = false
    @Published var ujingLoggedIn = false
    @Published var ujingStatus = ""
    @Published var campusBusy = false
    @Published var campusLoggedIn = false
    @Published var campusStatus = ""
    @Published var learningBusy = false
    @Published var learningLoggedIn = false
    @Published var learningStatus = ""
    @Published var learningStatusIsError = false
    /// 最近一次学习通抓取时间，对应 Android 学习通页的「抓取时间」。
    @Published var learningUpdatedAt: Date?
    /// 学习通账号姓名：Android 用 `sso.chaoxing.com/apis/login/userLogin4Uname.do` 的 `msg.name`，
    /// 账户页与学习通页头直接展示。
    @Published var learningDisplayName = ""
    /// U净登录手机号的脱敏形式（`已登录 198****6438`），与 Android `laundryPhoneMasked` 对齐。
    @Published var ujingPhoneMasked = ""
    /// 最近一次教务同步时间，对应 Android 课表页汇总行里的同步时间。
    @Published var academicUpdatedAt: Date?

    /// 兼容只读取文案的展示层（如账户页）。
    var statusMessage: String { status.text }

    private let secureStore: any SecureStoring
    private let ujingClient: UjingClient
    private let perfectCampusClient: PerfectCampusClient
    private let chaoxingClient: ChaoxingClient
    private let snapshotKey = "ios-app-snapshot-v1"
    private let widgetsKey = "ios-home-widgets-v1"
    private var ujingSession: UjingSession?
    private var perfectSession: PerfectCampusSession?
    private var pendingCampusLogin: PendingCampusLogin?
    private var deviceId: String
    /// 每个域的会话代次：退出/清空时递增，在途响应即使返回也不能再写入状态。
    private var learningEpoch = 0
    private var ujingEpoch = 0
    private var campusEpoch = 0
    /// 同一域内最新一次请求的令牌：后发请求覆盖前一次，旧请求不得复位 busy。
    private var learningRequestToken = 0
    private var ujingRequestToken = 0
    private var campusRequestToken = 0
    private var learningRefreshTask: Task<Void, Never>?
    private var learningSyncTask: Task<[LearningTask], Error>?
    private var ujingRefreshTask: Task<Void, Never>?
    private var campusRefreshTask: Task<Void, Never>?
    private static let deviceIdKey = "ios-device-id"
    private static let learningNameKey = "ios-learning-display-name"
    private static let ujingPhoneKey = "ios-ujing-phone-masked"
    private static let pageKey = "ios-app-page"

    /// 与 Android 首页默认布局一致：下一节课（宽卡）、校园卡、U净、学习通、考试。
    static let defaultWidgetOrder: [HomeWidgetKind] = [
        .nextClassWide,
        .campusCardCompact,
        .ujingCompact,
        .learningCompact,
        .examCompact
    ]

    /// 0.3.4 及以前的默认顺序，用于启动时自动迁移一次。
    static let legacyWidgetOrder: [HomeWidgetKind] = [
        .campusCardCompact,
        .learningCompact,
        .ujingCompact,
        .nextClassWide,
        .examCompact
    ]

    /// 上一版默认顺序（宽卡在第二行），同样在启动时迁移到当前默认顺序。
    static let previousDefaultWidgetOrder: [HomeWidgetKind] = [
        .campusCardCompact,
        .learningCompact,
        .nextClassWide,
        .ujingCompact,
        .examCompact
    ]

    init(
        secureStore: any SecureStoring = SecureStore(),
        ujingClient: UjingClient = UjingClient(),
        perfectCampusClient: PerfectCampusClient = PerfectCampusClient(),
        chaoxingClient: ChaoxingClient = ChaoxingClient()
    ) {
        self.secureStore = secureStore
        self.ujingClient = ujingClient
        self.perfectCampusClient = perfectCampusClient
        self.chaoxingClient = chaoxingClient
        if let storedDeviceId = UserDefaults.standard.string(forKey: Self.deviceIdKey) {
            deviceId = storedDeviceId
        } else {
            let generated = UUID().uuidString
            UserDefaults.standard.set(generated, forKey: Self.deviceIdKey)
            deviceId = generated
        }
        // 解码失败不能当成“首次安装”：把损坏的原始字节备份一份，方便排查/恢复。
        let storedData = UserDefaults.standard.data(forKey: "ios-app-snapshot-v1")
        let stored = storedData.flatMap { try? JSONDecoder().decode(AppSnapshot.self, from: $0) }
        if let storedData, stored == nil {
            UserDefaults.standard.set(storedData, forKey: "ios-app-snapshot-v1.corrupt")
            NSLog("[Snapshot] 本机快照解码失败，已备份原始数据")
        }
        snapshot = stored ?? .demo
        isDemoData = stored == nil
        academicHistory = AcademicHistoryStore.load()
        let storedWidgets = UserDefaults.standard.stringArray(forKey: "ios-home-widgets-v1")
        let parsed = (storedWidgets ?? []).compactMap(HomeWidgetKind.init(rawValue:))
        // 只有“从未存储过”才回填默认布局；用户显式删空（[]）时保持为空。
        let needsDefaultWidgetMigration = parsed == Self.legacyWidgetOrder ||
            parsed == Self.previousDefaultWidgetOrder
        homeWidgets = storedWidgets == nil ? Self.defaultWidgetOrder : (
            needsDefaultWidgetMigration ? Self.defaultWidgetOrder : parsed
        )
        if storedWidgets != nil, needsDefaultWidgetMigration {
            UserDefaults.standard.set(Self.defaultWidgetOrder.map(\.rawValue), forKey: "ios-home-widgets-v1")
        }
        ujingSession = Self.loadUjingSession(secureStore: secureStore)
        ujingLoggedIn = ujingSession != nil
        ujingPhoneMasked = UserDefaults.standard.string(forKey: Self.ujingPhoneKey) ?? ""
        if let savedPage = UserDefaults.standard.string(forKey: Self.pageKey),
           let restored = AppPage(rawValue: savedPage) {
            page = restored
        }
        perfectSession = Self.loadPerfectSession(secureStore: secureStore)
        campusLoggedIn = perfectSession != nil
        learningDisplayName = UserDefaults.standard.string(forKey: Self.learningNameKey) ?? ""
        // CI 截图模式：注入演示数据并固定到指定页，不写入用户存储。
        if ScreenshotMode.isEnabled {
            snapshot = .demo
            isDemoData = true
            learningDisplayName = "杨同学"
            if let target = ScreenshotMode.page {
                page = target
            }
            sidebarOpen = ScreenshotMode.showsSidebar
        }
    }

    var nextCourse: (CourseEntry, Date)? {
        snapshot.nextCourse()
    }

    /// 通知排期只使用真实数据。演示快照不得覆盖或清空真实用户的待发提醒。
    var notificationSnapshot: AppSnapshot {
        isDemoData ? (Self.load(AppSnapshot.self, key: snapshotKey) ?? .empty) : snapshot
    }

    var nextExam: ExamEntry? {
        snapshot.exams
            .filter { $0.startAt >= Date() }
            .min { $0.startAt < $1.startAt }
    }

    var activeLearning: [LearningTask] {
        learningCandidates(now: Date())
    }

    func nextExam(now: Date) -> ExamEntry? {
        snapshot.exams
            .filter { $0.startAt >= now }
            .min { $0.startAt < $1.startAt }
    }

    func learningCounts(now: Date) -> LearningCounts {
        let upcoming = snapshot.learning.filter {
            $0.active && ($0.dueAt == nil || $0.dueAt! > now)
        }
        return LearningCounts(
            homework: upcoming.count { $0.kind == .homework },
            signIns: upcoming.count { $0.kind == .signIn },
            exams: upcoming.count { $0.kind == .exam }
        )
    }

    func learningCandidates(now: Date) -> [LearningTask] {
        let upcoming = snapshot.learning.filter {
            $0.active && ($0.dueAt == nil || $0.dueAt! > now)
        }
        let homework = upcoming
            .filter { $0.kind == .homework }
            .min { ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture) }
        let signIn = upcoming
            .filter { $0.kind == .signIn }
            .min { ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture) }
        let exam = upcoming
            .filter { $0.kind == .exam }
            .min { ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture) }
        return [homework, signIn, exam].compactMap { $0 }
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
        homeEditing = false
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

    func moveWidgetToEnd(_ widget: HomeWidgetKind) {
        guard let index = homeWidgets.firstIndex(of: widget),
              index != homeWidgets.count - 1 else { return }
        homeWidgets.append(homeWidgets.remove(at: index))
        persistWidgets()
    }

    private func report(_ text: String, severity: StatusUpdate.Severity = .success) {
        status = StatusUpdate(text: text, severity: severity)
    }

    func saveSnapshot() {
        guard !isDemoData else {
            report(L10n.text("演示数据不会保存到本机"), severity: .info)
            return
        }
        if Self.save(snapshot, key: snapshotKey) {
            report(L10n.text("已保存到本机"))
        } else {
            report(L10n.text("保存失败，请重试"), severity: .failure)
        }
    }

    func applyAcademic(_ result: AcademicSyncResult) {
        // 教务页面偶尔解析失败会返回空数组；空结果不得覆盖已有缓存，
        // 否则一次教务改版或半途失败就会清空历史成绩和考试。
        if result.courses.isEmpty, result.exams.isEmpty, result.scores.isEmpty {
            // 空结果视为失败：保留旧数据是对的，但这次同步没有成功。
            report(L10n.text("教务数据解析为空，已保留原有内容"), severity: .failure)
            return
        }
        beginRealSessionIfNeeded()
        if !result.semester.isEmpty {
            snapshot.semester = result.semester
        }
        if result.semesterStart > AppSnapshot.semesterStartFloor {
            snapshot.semesterStart = result.semesterStart
        }
        if result.currentWeek > 0 {
            snapshot.serverCurrentWeek = result.currentWeek
        }
        if let student = result.student, !student.name.isEmpty {
            snapshot.student = student
        }
        if !result.courses.isEmpty {
            snapshot.courses = result.courses
        }
        if !result.exams.isEmpty {
            snapshot.exams = result.exams
        }
        academicUpdatedAt = Date()
        if !result.scores.isEmpty {
            snapshot.scores = result.scores
        }
        if !result.history.isEmpty {
            academicHistory = result.history
            AcademicHistoryStore.save(academicHistory)
        }
        isDemoData = false
        let saved = persistSnapshot()
        let updatedMessage = result.diagnostics.isEmpty
            ? L10n.text("教务信息已更新")
            : L10n.format("教务信息已更新 · %@", result.diagnostics)
        // 保存失败时不能报“已更新”成功态；内存里仍展示本次已解析的数据。
        if saved {
            report(updatedMessage)
        } else {
            report(L10n.text("教务信息已更新，但本机保存失败，请重试"), severity: .failure)
        }
        if !result.diagnostics.isEmpty {
            NSLog("[Academic] %@", result.diagnostics)
        }
        Task {
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
    }

    func syncLearning(cookieHeader: String) async throws -> [LearningTask] {
        cancelLearningTasks()
        let epoch = learningEpoch
        learningRequestToken += 1
        let token = learningRequestToken
        let task = Task { [weak self] () throws -> [LearningTask] in
            guard let self else { throw ChaoxingError.staleSession }
            return try await self.performSyncLearning(
                cookieHeader: cookieHeader,
                epoch: epoch,
                token: token
            )
        }
        learningSyncTask = task
        return try await withTaskCancellationHandler(operation: {
            try await task.value
        }, onCancel: {
            task.cancel()
        })
    }

    func refreshLearning() async {
        cancelLearningTasks()
        let epoch = learningEpoch
        learningRequestToken += 1
        let token = learningRequestToken
        let task = Task { [weak self] in
            guard let self else { return }
            await self.performRefreshLearning(epoch: epoch, token: token)
        }
        learningRefreshTask = task
        await withTaskCancellationHandler(operation: {
            await task.value
        }, onCancel: {
            task.cancel()
        })
    }

    private func cancelLearningTasks() {
        learningRefreshTask?.cancel()
        learningRefreshTask = nil
        learningSyncTask?.cancel()
        learningSyncTask = nil
    }

    private func performRefreshLearning(epoch: Int, token: Int) async {
        guard epoch == learningEpoch, token == learningRequestToken else { return }
        learningBusy = true
        defer {
            if token == learningRequestToken { learningBusy = false }
        }
        do {
            let cookies = await ChaoxingClient.cookieHeader()
            // 每个 await 之后都校验会话与请求令牌，旧响应不得写回。
            guard epoch == learningEpoch, token == learningRequestToken else { return }
            guard !cookies.isEmpty else { throw ChaoxingError.signedOut }
            let result = try await chaoxingClient.fetch(cookieHeader: cookies)
            guard epoch == learningEpoch, token == learningRequestToken else { return }
            await refreshLearningDisplayName(cookieHeader: cookies, epoch: epoch)
            guard epoch == learningEpoch, token == learningRequestToken else { return }
            applyLearningResult(result)
        } catch {
            guard epoch == learningEpoch, token == learningRequestToken else { return }
            if Task.isCancelled { return }
            if Self.isUnauthorized(error) { learningLoggedIn = false }
            learningStatus = error.localizedDescription
            learningStatusIsError = true
        }
    }

    private func performSyncLearning(
        cookieHeader: String,
        epoch: Int,
        token: Int
    ) async throws -> [LearningTask] {
        guard epoch == learningEpoch, token == learningRequestToken else {
            throw ChaoxingError.staleSession
        }
        learningBusy = true
        defer {
            if token == learningRequestToken { learningBusy = false }
        }
        do {
            let result = try await chaoxingClient.fetch(cookieHeader: cookieHeader)
            guard epoch == learningEpoch, token == learningRequestToken else {
                throw ChaoxingError.staleSession
            }
            let merged = applyLearningResult(result)
            await refreshLearningDisplayName(cookieHeader: cookieHeader, epoch: epoch)
            guard epoch == learningEpoch, token == learningRequestToken else {
                throw ChaoxingError.staleSession
            }
            // 部分范围未知时可信数据已合并，但要让同步页看到失败提示而不是“全量成功”。
            if result.hasUnknownScopes { throw ChaoxingError.partial }
            return merged
        } catch {
            guard epoch == learningEpoch, token == learningRequestToken else {
                throw ChaoxingError.staleSession
            }
            if Task.isCancelled { throw CancellationError() }
            if Self.isUnauthorized(error) { learningLoggedIn = false }
            learningStatus = error.localizedDescription
            learningStatusIsError = true
            throw error
        }
    }

    /// 只合并本轮可信范围（课程 × 类型），未知/失败范围沿用旧缓存。
    @discardableResult
    private func applyLearningResult(_ result: ChaoxingFetchResult) -> [LearningTask] {
        beginRealSessionIfNeeded()
        let merged = result.merged(with: snapshot.learning)
        snapshot.learning = merged
        let saved = persistSnapshot()
        learningLoggedIn = true
        if result.hasUnknownScopes {
            learningStatus = L10n.text("学习通部分数据未能更新，已保留旧缓存")
            learningStatusIsError = true
            if saved {
                report(L10n.text("学习通部分更新，部分旧数据已保留"), severity: .info)
            } else {
                report(L10n.text("学习通部分更新，但本机保存失败，请重试"), severity: .failure)
            }
        } else {
            learningStatus = saved ? L10n.text("学习通已更新") : L10n.text("学习通已更新，但本机保存失败，请重试")
            learningStatusIsError = !saved
            learningUpdatedAt = Date()
            report(learningStatus, severity: saved ? .success : .failure)
        }
        Task {
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
        return merged
    }

    func applyLearning(_ tasks: [LearningTask]) {
        beginRealSessionIfNeeded()
        snapshot.learning = tasks
        let saved = persistSnapshot()
        learningLoggedIn = true
        learningStatus = saved ? L10n.text("学习通已更新") : L10n.text("学习通已更新，但本机保存失败，请重试")
        learningStatusIsError = !saved
        learningUpdatedAt = Date()
        report(learningStatus, severity: saved ? .success : .failure)
        Task {
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
    }

    func logoutLearning() {
        invalidateLearningRequests()
        snapshot.learning = []
        learningLoggedIn = false
        learningStatus = ""
        learningStatusIsError = false
        learningUpdatedAt = nil
        learningDisplayName = ""
        UserDefaults.standard.removeObject(forKey: Self.learningNameKey)
        UserDefaults.standard.set(false, forKey: NotificationScheduler.Key.learning)
        let saved = updatePersistedSnapshot { $0.learning = [] }
        if saved {
            report(L10n.text("已退出学习通"))
        } else {
            report(L10n.text("已退出学习通，但本机数据保存失败"), severity: .failure)
        }
        Task {
            await ChaoxingClient.clearCookies()
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
    }

    /// 与 Android `ChaoxingClient.fetchDisplayName()` 对齐：失败不影响任务同步。
    private func refreshLearningDisplayName(cookieHeader: String, epoch: Int) async {
        guard let name = try? await chaoxingClient.fetchDisplayName(cookieHeader: cookieHeader),
              !name.isEmpty,
              epoch == learningEpoch else { return }
        learningDisplayName = name
        UserDefaults.standard.set(name, forKey: Self.learningNameKey)
    }

    func sendUjingCode(phone: String) async {
        let context = beginUjingOperation()
        ujingBusy = true
        defer {
            if context.token == ujingRequestToken { ujingBusy = false }
        }
        do {
            try await ujingClient.sendCode(phone: phone.trimmingCharacters(in: .whitespacesAndNewlines))
            guard context.epoch == ujingEpoch, context.token == ujingRequestToken else { return }
            ujingStatus = L10n.text("验证码已发送")
        } catch {
            guard context.epoch == ujingEpoch, context.token == ujingRequestToken else { return }
            ujingStatus = error.localizedDescription
        }
    }

    func loginUjing(phone: String, code: String) async {
        let context = beginUjingOperation()
        ujingBusy = true
        defer {
            if context.token == ujingRequestToken { ujingBusy = false }
        }
        do {
            let session = try await ujingClient.login(
                phone: phone.trimmingCharacters(in: .whitespacesAndNewlines),
                code: code.trimmingCharacters(in: .whitespacesAndNewlines)
            )
            guard context.epoch == ujingEpoch, context.token == ujingRequestToken else { return }
            guard saveUjingSession(session) else {
                // 保存失败时清掉钥匙串里的旧会话，避免下次启动“复活”成上一账号。
                secureStore.remove("ujing.session")
                ujingSession = nil
                ujingLoggedIn = false
                ujingStatus = L10n.text("登录成功但会话保存失败，请重试")
                return
            }
            ujingSession = session
            ujingLoggedIn = true
            ujingPhoneMasked = Self.maskPhone(phone)
            UserDefaults.standard.set(ujingPhoneMasked, forKey: Self.ujingPhoneKey)
            ujingStatus = L10n.text("U净登录成功")
            await refreshUjing()
        } catch {
            guard context.epoch == ujingEpoch, context.token == ujingRequestToken else { return }
            ujingStatus = error.localizedDescription
        }
    }

    func refreshUjing() async {
        ujingRefreshTask?.cancel()
        ujingRefreshTask = nil
        ujingRequestToken += 1
        let epoch = ujingEpoch
        let token = ujingRequestToken
        let task = Task { [weak self] in
            guard let self else { return }
            await self.performRefreshUjing(epoch: epoch, token: token)
        }
        ujingRefreshTask = task
        await withTaskCancellationHandler(operation: {
            await task.value
        }, onCancel: {
            task.cancel()
        })
    }

    private func performRefreshUjing(epoch: Int, token: Int) async {
        guard epoch == ujingEpoch, token == ujingRequestToken else { return }
        guard let session = ujingSession else {
            ujingLoggedIn = false
            ujingStatus = L10n.text("请先登录 U净")
            return
        }
        ujingBusy = true
        defer {
            if token == ujingRequestToken { ujingBusy = false }
        }
        do {
            let result = try await ujingClient.fetch(session: session)
            // await 之后确认会话没有退出、也没有被新的登录/刷新取代。
            guard epoch == ujingEpoch, token == ujingRequestToken,
                  ujingSession?.token == session.token,
                  ujingSession?.savedAt == session.savedAt else { return }
            let runningState = result.runningState
            guard runningState != .unknown || result.hasHistory else {
                ujingStatus = L10n.text("U净数据未能确认，已保留旧缓存")
                return
            }
            // 退出演示前先恢复盘上的真实快照，避免只保留本轮 U净数据而覆盖其他域。
            beginRealSessionIfNeeded()
            let partial = snapshot.mergeUjing(result)
            let saved = persistSnapshot()
            if partial {
                ujingStatus = saved
                    ? L10n.text("U净部分数据已更新，未能确认的部分保留旧缓存")
                    : L10n.text("U净部分数据已更新，但本机保存失败，请重试")
            } else {
                ujingStatus = saved ? L10n.text("U净已更新") : L10n.text("U净已更新，但本机保存失败，请重试")
            }
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        } catch {
            guard epoch == ujingEpoch, token == ujingRequestToken else { return }
            if Task.isCancelled { return }
            if Self.isUnauthorized(error) {
                // 只清内存会让旧 token 在下次启动时从 Keychain 复活，必须同步清理持久会话。
                let saved = clearExpiredUjingSession()
                ujingStatus = saved
                    ? L10n.text("U净登录已失效，请重新登录")
                    : L10n.text("U净登录已失效，请重新登录；本机清理保存失败")
            } else {
                ujingStatus = error.localizedDescription
            }
        }
    }

    func logoutUjing() {
        invalidateUjingRequests()
        ujingSession = nil
        ujingLoggedIn = false
        ujingPhoneMasked = ""
        UserDefaults.standard.removeObject(forKey: Self.ujingPhoneKey)
        let removedSession = secureStore.remove("ujing.session")
        let saved = clearPersistedRunningOrder()
        ujingStatus = removedSession && saved
            ? L10n.text("已退出 U净")
            : L10n.text("已退出 U净，但本机清理保存失败")
        Task {
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
    }

    func sendPerfectCampusCode(phone: String) async {
        let context = beginCampusOperation()
        campusBusy = true
        defer {
            if context.token == campusRequestToken { campusBusy = false }
        }
        do {
            let pending = try await perfectCampusClient.beginLogin(deviceId: deviceId)
            guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
            pendingCampusLogin = pending
            try await perfectCampusClient.sendCode(
                pending: pending,
                phone: phone.trimmingCharacters(in: .whitespacesAndNewlines)
            )
            guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
            campusStatus = L10n.text("完美校园验证码已发送")
        } catch {
            guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
            pendingCampusLogin = nil
            campusStatus = Self.campusMessage(error)
        }
    }

    func loginPerfectCampus(phone: String, code: String) async {
        let context = beginCampusOperation()
        campusBusy = true
        defer {
            if context.token == campusRequestToken { campusBusy = false }
        }
        do {
            let pending: PendingCampusLogin
            if let current = pendingCampusLogin {
                pending = current
            } else {
                pending = try await perfectCampusClient.beginLogin(deviceId: deviceId)
                guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
                pendingCampusLogin = pending
            }
            let session = try await perfectCampusClient.loginWithSms(
                pending: pending,
                phone: phone.trimmingCharacters(in: .whitespacesAndNewlines),
                code: code.trimmingCharacters(in: .whitespacesAndNewlines)
            )
            guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
            guard savePerfectSession(session) else {
                secureStore.remove("perfect-campus.session")
                perfectSession = nil
                campusLoggedIn = false
                pendingCampusLogin = nil
                campusStatus = L10n.text("登录成功但会话保存失败，请重试")
                return
            }
            perfectSession = session
            campusLoggedIn = true
            pendingCampusLogin = nil
            campusStatus = L10n.text("完美校园登录成功")
            await refreshCampusCard()
        } catch {
            guard context.epoch == campusEpoch, context.token == campusRequestToken else { return }
            campusStatus = Self.campusMessage(error)
        }
    }

    func refreshCampusCard() async {
        campusRefreshTask?.cancel()
        campusRefreshTask = nil
        campusRequestToken += 1
        let epoch = campusEpoch
        let token = campusRequestToken
        let task = Task { [weak self] in
            guard let self else { return }
            await self.performRefreshCampusCard(epoch: epoch, token: token)
        }
        campusRefreshTask = task
        await withTaskCancellationHandler(operation: {
            await task.value
        }, onCancel: {
            task.cancel()
        })
    }

    private func performRefreshCampusCard(epoch: Int, token: Int) async {
        guard epoch == campusEpoch, token == campusRequestToken else { return }
        guard let session = perfectSession else {
            campusLoggedIn = false
            campusStatus = L10n.text("请先登录完美校园")
            return
        }
        campusBusy = true
        defer {
            if token == campusRequestToken { campusBusy = false }
        }
        do {
            let result = try await perfectCampusClient.fetchCard(session: session)
            guard epoch == campusEpoch, token == campusRequestToken,
                  perfectSession?.sessionId == session.sessionId,
                  perfectSession?.deviceId == session.deviceId else { return }
            beginRealSessionIfNeeded()
            // 余额已确认时可以更新，但明细失败/结构异常不能把旧账单当成空数组清掉。
            snapshot.card = result.merged(into: snapshot.card)
            let saved = persistSnapshot()
            if result.transactionsConfirmed {
                campusStatus = saved ? L10n.text("校园卡已更新") : L10n.text("校园卡已更新，但本机保存失败，请重试")
            } else {
                campusStatus = saved
                    ? L10n.text("校园卡余额已更新，交易明细未能确认，已保留旧缓存")
                    : L10n.text("校园卡余额已更新，但交易明细未能确认且本机保存失败，请重试")
            }
        } catch {
            guard epoch == campusEpoch, token == campusRequestToken else { return }
            if Task.isCancelled { return }
            let message = Self.campusMessage(error)
            if Self.isUnauthorized(error) {
                let saved = clearExpiredCampusSession()
                campusStatus = saved ? message : L10n.format("%@；本机清理保存失败", message)
            } else {
                campusStatus = message
            }
        }
    }

    /// 把底层错误翻译成中文提示；解析失败时附带内容摘要，避免把英文系统错误直接展示给用户。
    static func campusMessage(_ error: Error) -> String {
        NSLog("[Campus] %@", String(describing: error))
        if let campus = error as? PerfectCampusError {
            return campus.localizedDescription
        }
        if let urlError = error as? URLError {
            switch urlError.code {
            case .notConnectedToInternet, .networkConnectionLost:
                return L10n.text("网络连接不可用，请检查网络后重试")
            case .timedOut:
                return L10n.text("校园卡服务响应超时，请稍后重试")
            case .cannotFindHost, .cannotConnectToHost, .dnsLookupFailed:
                return L10n.text("无法连接校园卡服务，请确认网络或 VPN 后重试")
            case .secureConnectionFailed, .serverCertificateUntrusted:
                return L10n.text("HTTPS 握手失败，请确认系统时间或代理设置")
            default:
                return L10n.format("网络请求失败（%lld），请稍后重试", urlError.code.rawValue)
            }
        }
        let nsError = error as NSError
        if nsError.domain == NSCocoaErrorDomain {
            return L10n.text("校园卡服务返回的内容无法解析，可能被校园网或 VPN 拦截，请稍后重试")
        }
        return L10n.text("校园卡服务暂不可用，请稍后重试")
    }

    private static func isUnauthorized(_ error: Error) -> Bool {
        if let ujing = error as? UjingClientError, ujing == .unauthorized { return true }
        if let campus = error as? PerfectCampusError, campus == .unauthorized { return true }
        if let chaoxing = error as? ChaoxingError, case .signedOut = chaoxing { return true }
        return false
    }

    /// Android 账户页 `已登录 198****6438` 的脱敏规则：保留前 3 位与后 4 位。
    static func maskPhone(_ phone: String) -> String {
        let digits = phone.filter(\.isNumber)
        guard digits.count >= 7 else { return digits }
        let prefix = digits.prefix(3)
        let suffix = digits.suffix(4)
        return "\(prefix)****\(suffix)"
    }

    func logoutPerfectCampus() {
        invalidateCampusRequests()
        perfectSession = nil
        pendingCampusLogin = nil
        campusLoggedIn = false
        campusStatus = L10n.text("已退出完美校园")
        let removedSession = secureStore.remove("perfect-campus.session")
        // 与 Android 退出语义一致：清空余额、卡号与交易缓存（内存与盘上真实快照），
        // 仅保留需要重新登录的标记，避免退出后仍展示旧卡片数据。
        snapshot.card = Self.loggedOutCampusCard
        let saved = updatePersistedSnapshot { $0.card = Self.loggedOutCampusCard }
        if !removedSession || !saved {
            report(L10n.text("已退出完美校园，但本机数据保存失败"), severity: .failure)
        }
    }

    /// 完美校园退出/鉴权失效后的空卡片状态；不发请求、不写演示数据。
    private static var loggedOutCampusCard: CampusCardSnapshot {
        CampusCardSnapshot(
            balance: 0,
            cardNumber: nil,
            transactions: [],
            fetchedAt: .distantPast,
            needsLogin: true
        )
    }

    func clearAllData() {
        // 先让在途请求失效并取消，再清内存与磁盘，旧响应不得在清空后写回。
        invalidateLearningRequests()
        invalidateUjingRequests()
        invalidateCampusRequests()
        snapshot = .empty
        academicHistory = []
        AcademicHistoryStore.clear()
        homeWidgets = Self.defaultWidgetOrder
        homeEditing = false
        UserDefaults.standard.removeObject(forKey: snapshotKey)
        secureStore.remove("academic.username")
        secureStore.remove("academic.password")
        secureStore.remove("ujing.session")
        secureStore.remove("perfect-campus.session")
        ujingSession = nil
        ujingLoggedIn = false
        ujingStatus = ""
        perfectSession = nil
        pendingCampusLogin = nil
        campusLoggedIn = false
        campusStatus = ""
        learningBusy = false
        learningLoggedIn = false
        learningStatus = ""
        learningUpdatedAt = nil
        learningDisplayName = ""
        ujingPhoneMasked = ""
        academicUpdatedAt = nil
        UserDefaults.standard.removeObject(forKey: Self.ujingPhoneKey)
        UserDefaults.standard.removeObject(forKey: Self.learningNameKey)
        QuickLinkStore.shared.clear()
        AppearanceStore.shared.clear()
        NotificationScheduler.cancelAll()
        NotificationScheduler.clearPreferences()
        NavigationPreferencesStore.shared.reset()
        WKWebsiteDataStore.default().removeData(
            ofTypes: WKWebsiteDataStore.allWebsiteDataTypes(),
            modifiedSince: .distantPast
        ) {}
        UserDefaults.standard.removeObject(forKey: Self.deviceIdKey)
        deviceId = UUID().uuidString
        UserDefaults.standard.set(deviceId, forKey: Self.deviceIdKey)
        persistWidgets()
        isDemoData = false
        report(L10n.text("本地数据已清空"))
        // 让排期器在已失效的旧排期之后补跑一次空快照，确保清空后没有残留提醒。
        Task {
            await NotificationScheduler.schedule(snapshot: .empty)
        }
    }

    func restoreDemo() {
        // 演示数据只在本会话内展示，不写盘：避免覆盖用户的真实课表、成绩和校园卡，
        // 重启后仍能回到原来的真实数据（isDemoData 由加载逻辑重新判断）。
        snapshot = .demo
        isDemoData = true
        report(L10n.text("已载入演示数据，重启 App 后恢复真实数据"), severity: .info)
    }

    @discardableResult
    func saveAcademicCredentials(username: String, password: String) -> Bool {
        let oldUsername = secureStore.string(for: "academic.username")
        let oldPassword = secureStore.string(for: "academic.password")
        do {
            try secureStore.set(username, for: "academic.username")
            try secureStore.set(password, for: "academic.password")
            // 两把钥匙串条目无法组成事务：写入后必须读回校验，
            // 失败时恢复旧值，避免账号与密码错配。
            guard savedAcademicUsername == username, savedAcademicPassword == password else {
                throw NSError(
                    domain: "AppStore.Keychain",
                    code: 1,
                    userInfo: [NSLocalizedDescriptionKey: L10n.text("钥匙串写入校验失败，请重试")]
                )
            }
            report(L10n.text("教务账号已保存到 Keychain"))
            return true
        } catch {
            restoreCredential(oldUsername, key: "academic.username")
            restoreCredential(oldPassword, key: "academic.password")
            report(L10n.format("账号保存失败：%@", error.localizedDescription), severity: .failure)
            return false
        }
    }

    private func restoreCredential(_ value: String?, key: String) {
        if let value {
            try? secureStore.set(value, for: key)
        } else {
            secureStore.remove(key)
        }
    }

    var savedAcademicUsername: String {
        secureStore.string(for: "academic.username") ?? ""
    }

    var savedAcademicPassword: String {
        secureStore.string(for: "academic.password") ?? ""
    }

    private func persistWidgets() {
        UserDefaults.standard.set(homeWidgets.map(\.rawValue), forKey: widgetsKey)
    }

    @discardableResult
    private func persistSnapshot() -> Bool {
        // 演示数据只在本会话内展示，绝不写盘覆盖真实数据。
        guard !isDemoData else { return true }
        return Self.save(snapshot, key: snapshotKey)
    }

    /// 真实数据第一次落地前恢复盘上的真实快照，避免演示数据混入，
    /// 也避免只写入本轮刷新域而丢掉其他真实域。
    private func beginRealSessionIfNeeded() {
        guard isDemoData else { return }
        snapshot = Self.load(AppSnapshot.self, key: snapshotKey) ?? .empty
        isDemoData = false
    }

    /// 退出/失效 U净会话时清理运行中订单；同时清内存展示和盘上真实快照，避免旧订单残留。
    @discardableResult
    private func clearPersistedRunningOrder() -> Bool {
        snapshot.runningLaundry = nil
        return updatePersistedSnapshot { $0.runningLaundry = nil }
    }

    /// 演示模式只更新真实快照中的对应域，避免把演示数据写盘或让已退出的真实缓存复活。
    @discardableResult
    private func updatePersistedSnapshot(_ update: (inout AppSnapshot) -> Void) -> Bool {
        if isDemoData {
            guard var stored = Self.load(AppSnapshot.self, key: snapshotKey) else { return true }
            update(&stored)
            return Self.save(stored, key: snapshotKey)
        }
        update(&snapshot)
        return persistSnapshot()
    }

    /// U净返回鉴权失败后清理所有会跨启动恢复的登录痕迹。
    @discardableResult
    private func clearExpiredUjingSession() -> Bool {
        ujingSession = nil
        ujingLoggedIn = false
        ujingPhoneMasked = ""
        UserDefaults.standard.removeObject(forKey: Self.ujingPhoneKey)
        let removedSession = secureStore.remove("ujing.session")
        let saved = clearPersistedRunningOrder()
        Task {
            await NotificationScheduler.schedule(snapshot: notificationSnapshot)
        }
        return removedSession && saved
    }

    /// 完美校园鉴权失效后同步清理会话，并把卡片标记为需重新登录后落盘。
    @discardableResult
    private func clearExpiredCampusSession() -> Bool {
        perfectSession = nil
        campusLoggedIn = false
        let removedSession = secureStore.remove("perfect-campus.session")
        snapshot.card = Self.loggedOutCampusCard
        let saved = updatePersistedSnapshot { $0.card = Self.loggedOutCampusCard }
        return removedSession && saved
    }

    private struct RequestContext {
        let epoch: Int
        let token: Int
    }

    private func beginUjingOperation() -> RequestContext {
        ujingRefreshTask?.cancel()
        ujingRefreshTask = nil
        ujingRequestToken += 1
        return RequestContext(epoch: ujingEpoch, token: ujingRequestToken)
    }

    private func beginCampusOperation() -> RequestContext {
        campusRefreshTask?.cancel()
        campusRefreshTask = nil
        campusRequestToken += 1
        return RequestContext(epoch: campusEpoch, token: campusRequestToken)
    }

    private func invalidateLearningRequests() {
        learningEpoch += 1
        learningRequestToken += 1
        learningRefreshTask?.cancel()
        learningRefreshTask = nil
        learningSyncTask?.cancel()
        learningSyncTask = nil
        learningBusy = false
    }

    private func invalidateUjingRequests() {
        ujingEpoch += 1
        ujingRequestToken += 1
        ujingRefreshTask?.cancel()
        ujingRefreshTask = nil
        ujingBusy = false
    }

    private func invalidateCampusRequests() {
        campusEpoch += 1
        campusRequestToken += 1
        campusRefreshTask?.cancel()
        campusRefreshTask = nil
        campusBusy = false
    }

    private static func loadUjingSession(secureStore: any SecureStoring) -> UjingSession? {
        guard let text = secureStore.string(for: "ujing.session"),
              let data = text.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(UjingSession.self, from: data)
    }

    private func saveUjingSession(_ session: UjingSession) -> Bool {
        guard let data = try? JSONEncoder().encode(session),
              let text = String(data: data, encoding: .utf8) else { return false }
        do {
            try secureStore.set(text, for: "ujing.session")
            return true
        } catch {
            ujingStatus = L10n.format("会话保存失败：%@", error.localizedDescription)
            return false
        }
    }

    private static func loadPerfectSession(
        secureStore: any SecureStoring
    ) -> PerfectCampusSession? {
        guard let text = secureStore.string(for: "perfect-campus.session"),
              let data = text.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(PerfectCampusSession.self, from: data)
    }

    private func savePerfectSession(_ session: PerfectCampusSession) -> Bool {
        guard let data = try? JSONEncoder().encode(session),
              let text = String(data: data, encoding: .utf8) else { return false }
        do {
            try secureStore.set(text, for: "perfect-campus.session")
            return true
        } catch {
            campusStatus = L10n.format("会话保存失败：%@", error.localizedDescription)
            return false
        }
    }

    private static func load<T: Decodable>(_ type: T.Type, key: String) -> T? {
        guard let data = UserDefaults.standard.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(type, from: data)
    }

    @discardableResult
    private static func save<T: Codable>(_ value: T, key: String) -> Bool {
        guard let data = try? JSONEncoder().encode(value) else { return false }
        let defaults = UserDefaults.standard
        defaults.set(data, forKey: key)
        // UserDefaults.set 没有返回值：读回比对并尝试解码，才能发现写入失败或不完整。
        guard let readBack = defaults.data(forKey: key), readBack == data else { return false }
        return (try? JSONDecoder().decode(T.self, from: readBack)) != nil
    }
}

struct LearningCounts {
    var homework: Int
    var signIns: Int
    var exams: Int

    var total: Int { homework + signIns + exams }
}
