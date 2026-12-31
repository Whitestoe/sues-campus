import CryptoKit
import Foundation

struct UjingSession: Codable {
    var token: String
    var phone: String
    var savedAt: Date
}

/// 运行中订单的查询结果：只有 `.none` 代表服务端明确返回“没有运行订单”。
enum UjingRunningState: Equatable {
    case running(LaundryOrder)
    case none
    case unknown

    var order: LaundryOrder? {
        if case .running(let order) = self { return order }
        return nil
    }
}

struct UjingResult {
    var runningState: UjingRunningState
    /// 洗衣/烘干与饮水历史分别更新；nil 表示该域查询失败，调用方只保留该域的旧记录。
    var washerHistory: [LaundryRecord]?
    var waterHistory: [LaundryRecord]?

    /// 兼容旧调用：仅在明确查到运行中订单时返回订单。
    var running: LaundryOrder? { runningState.order }
    var hasHistory: Bool { washerHistory != nil || waterHistory != nil }

    init(
        runningState: UjingRunningState,
        washerHistory: [LaundryRecord]? = nil,
        waterHistory: [LaundryRecord]? = nil
    ) {
        self.runningState = runningState
        self.washerHistory = washerHistory
        self.waterHistory = waterHistory
    }

    init(running: LaundryOrder?, history: [LaundryRecord]) {
        self.runningState = running.map { .running($0) } ?? .none
        self.washerHistory = history
        self.waterHistory = []
    }
}

enum UjingClientError: LocalizedError, Equatable {
    case invalidResponse
    case unauthorized
    case failed(String)

    var errorDescription: String? {
        switch self {
        case .invalidResponse: L10n.text("U净返回了无法识别的数据")
        case .unauthorized: L10n.text("U净登录状态已失效，请重新登录")
        case .failed(let message): message
        }
    }
}

extension AppSnapshot {
    /// 三态合并：只有明确结果才替换运行中订单/历史；未知或失败的范围保留旧缓存。
    /// 返回 true 表示有范围未能确认（部分更新），调用方不得提示全量成功。
    @discardableResult
    mutating func mergeUjing(_ result: UjingResult, now: Date = Date()) -> Bool {
        switch result.runningState {
        case .running(let order):
            runningLaundry = order
        case .none:
            // 只在明确查询成功且没有运行订单时清除。
            runningLaundry = nil
        case .unknown:
            break
        }
        if result.hasHistory {
            let cutoff = now.addingTimeInterval(-30 * 86_400)
            let oldWasher = laundry.filter { $0.kind != .water }
            let oldWater = laundry.filter { $0.kind == .water }
            let washer = result.washerHistory ?? oldWasher
            let water = result.waterHistory ?? oldWater
            laundry = Array((washer + water)
                .filter { $0.createdAt >= cutoff }
                .sorted { $0.createdAt > $1.createdAt }
                .prefix(60))
        }
        return result.runningState == .unknown || result.washerHistory == nil || result.waterHistory == nil
    }
}

struct UjingClient {
    private let baseURL = URL(string: "https://phoenix.ujing.online")!
    private let session: URLSession

    init(session: URLSession? = nil) {
        if let session {
            self.session = session
            return
        }
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 25
        configuration.timeoutIntervalForResource = 40
        self.session = URLSession(configuration: configuration)
    }

    func sendCode(phone: String) async throws {
        let request = try makeRequest(
            path: "/api/v1/captcha",
            query: [
                URLQueryItem(name: "mobile", value: phone),
                URLQueryItem(name: "sessionId", value: "AFS_SWITCH_OFF"),
                URLQueryItem(name: "sig", value: "AFS_SWITCH_OFF"),
                URLQueryItem(name: "token", value: "AFS_SWITCH_OFF"),
                URLQueryItem(name: "type", value: "1")
            ],
            headers: loginHeaders
        )
        _ = try await execute(request, fallback: L10n.text("验证码发送失败"))
    }

    func login(phone: String, code: String) async throws -> UjingSession {
        let body = try JSONSerialization.data(withJSONObject: [
            "captcha": code,
            "mobile": phone
        ])
        let request = try makeRequest(
            path: "/api/v1/login",
            method: "POST",
            headers: loginHeaders,
            body: body
        )
        let root = try await execute(request, fallback: L10n.text("U净登录失败"))
        let token = string(in: dictionary(root["data"]), key: "token")
        guard !token.isEmpty else {
            throw UjingClientError.failed(L10n.text("U净登录未返回 token"))
        }
        return UjingSession(token: token, phone: phone, savedAt: Date())
    }

    func fetch(session auth: UjingSession) async throws -> UjingResult {
        async let runningTask = fetchRunning(session: auth)
        async let ordersTask = fetchHistory(session: auth)
        async let waterTask = fetchWaterHistory(session: auth)

        // 运行中订单失败不应让历史记录一起消失；鉴权失效仍然整体失败。
        var runningState: UjingRunningState = .unknown
        do {
            runningState = try await runningTask
        } catch {
            if Self.isUnauthorized(error) { throw error }
            if Task.isCancelled { throw CancellationError() }
        }

        var orders: [LaundryRecord]?
        var ordersError: Error?
        do {
            orders = try await ordersTask
        } catch {
            ordersError = error
        }
        var water: [LaundryRecord]?
        var waterError: Error?
        do {
            water = try await waterTask
        } catch {
            waterError = error
        }
        if let unauthorized = [ordersError, waterError].compactMap({ $0 })
            .first(where: { Self.isUnauthorized($0) }) {
            throw unauthorized
        }
        if Task.isCancelled { throw CancellationError() }

        // 两类历史各自独立合并；失败的一域保留旧缓存，成功的一域仍可更新。
        // 运行中订单与历史都没有可信结果时按失败处理，避免上层误报“已更新”。
        if runningState == .unknown, orders == nil, water == nil {
            throw ordersError ?? waterError ?? UjingClientError.invalidResponse
        }
        return UjingResult(
            runningState: runningState,
            washerHistory: orders,
            waterHistory: water
        )
    }

    private static func isUnauthorized(_ error: Error) -> Bool {
        (error as? UjingClientError) == .unauthorized
    }

    private func fetchRunning(session auth: UjingSession) async throws -> UjingRunningState {
        let request = try makeRequest(
            path: "/api/v1/orders/running",
            headers: businessHeaders(token: auth.token)
        )
        let root = try await execute(request, fallback: L10n.text("读取洗衣订单失败"))
        let orderId = try runningOrderId(root)
        guard !orderId.isEmpty else { return .none }

        let detail = try makeRequest(
            path: "/api/v1/orders/\(orderId)/detail",
            query: [URLQueryItem(name: "additional", value: "price")],
            headers: businessHeaders(token: auth.token)
        )
        let detailRoot = try await execute(detail, fallback: L10n.text("读取洗衣订单详情失败"))
        guard let data = dictionary(detailRoot["data"]),
              let id = nonEmpty(data["orderId"]) else {
            // 有订单号但详情不可解析：不能当成“没有运行订单”。
            throw UjingClientError.invalidResponse
        }
        let device = dictionary(data["device"])
        return .running(LaundryOrder(
            orderId: id,
            status: int(in: data, key: "status"),
            remainSeconds: max(0, int(in: data, key: "remainTime")),
            workMinutes: int(in: data, key: "workTime"),
            deviceNo: string(in: data, key: "deviceNo"),
            storeName: string(in: data, key: "storeName"),
            deviceTypeName: firstNonEmpty(
                string(in: data, key: "deviceTypeName"),
                string(in: data, key: "customDeviceType"),
                string(in: device, key: "deviceTypeName")
            ),
            fetchedAt: Date()
        ))
    }

    private func fetchHistory(session auth: UjingSession) async throws -> [LaundryRecord] {
        // 与 Android `UjingClient.fetchHistory` 同语义：最多 10 页 × 30 条，
        // 只保留 30 天内记录；按到达 30 天截止线或短页停止翻页。
        let cutoff = Date().addingTimeInterval(-30 * 86_400)
        var records: [(record: LaundryRecord, orderId: String)] = []
        for page in 1 ... 10 {
            let request = try makeRequest(
                path: "/api/v1/orders/history",
                query: [
                    URLQueryItem(name: "page", value: "\(page)"),
                    URLQueryItem(name: "size", value: "30")
                ],
                headers: businessHeaders(token: auth.token)
            )
            let root = try await execute(request, fallback: L10n.text("读取 U净洗衣记录失败"))
            let rows = try historyRows(in: root)
            let batch = try rows.map { row -> (record: LaundryRecord, orderId: String) in
                guard let id = nonEmpty(row["orderId"]),
                      let createdAt = parseDate(string(in: row, key: "createAt")) else {
                    throw UjingClientError.invalidResponse
                }
                let deviceType = string(in: row, key: "deviceTypeName")
                let no = string(in: row, key: "deviceNo")
                return (
                    LaundryRecord(
                        id: stableUUID("W\(id)"),
                        kind: washerKind(deviceType),
                        title: nonEmpty("\(no)号 · \(deviceType)") ?? "洗衣设备",
                        location: string(in: row, key: "storeName"),
                        createdAt: createdAt,
                        amount: nil
                    ),
                    id
                )
            }
            records += batch.filter { $0.record.createdAt >= cutoff }
            if batch.count < 30 || batch.contains(where: { $0.record.createdAt < cutoff }) { break }
        }
        var seen = Set<UUID>()
        let targets: [(record: LaundryRecord, orderId: String)] = Array(
            records
                .filter { seen.insert($0.record.id).inserted }
                .sorted { $0.record.createdAt > $1.record.createdAt }
                .prefix(60)
        )
        // Android 仅对最近 60 条洗衣/烘干订单逐单读取详情金额（最多 4 路并发）；
        // 非鉴权失败保留该条金额为空，鉴权失效则必须向上抛出以清理会话。
        var amounts = [Double?](repeating: nil, count: targets.count)
        for start in stride(from: 0, to: targets.count, by: 4) {
            let end = min(start + 4, targets.count)
            let chunk = Array(start ..< end)
            let values = try await withThrowingTaskGroup(of: (Int, Double?).self) { group in
                for index in chunk {
                    let orderId = targets[index].orderId
                    group.addTask {
                        do {
                            let amount = try await self.fetchWasherAmount(
                                session: auth,
                                orderId: orderId
                            )
                            return (index, amount)
                        } catch let error as UjingClientError {
                            if error == .unauthorized { throw error }
                            return (index, nil)
                        } catch is CancellationError {
                            throw CancellationError()
                        } catch {
                            return (index, nil)
                        }
                    }
                }
                var results: [(Int, Double?)] = []
                for try await value in group { results.append(value) }
                return results
            }
            for (index, amount) in values { amounts[index] = amount }
        }
        return zip(targets, amounts).map { target, amount in
            var updated = target.record
            updated.amount = amount
            return updated
        }
    }

    private func fetchWaterHistory(session auth: UjingSession) async throws -> [LaundryRecord] {
        // 饮水记录按 skip/limit 分页，同样最多 10 页 × 30 条、30 天内去重。
        let cutoff = Date().addingTimeInterval(-30 * 86_400)
        var records: [LaundryRecord] = []
        for page in 0 ..< 10 {
            let body = try JSONSerialization.data(withJSONObject: [
                "skip": page * 30,
                "limit": 30
            ])
            let request = try makeRequest(
                path: "/api/v1/water/waterOrderList",
                method: "POST",
                headers: businessHeaders(token: auth.token),
                body: body
            )
            let root = try await execute(request, fallback: L10n.text("读取 U净饮水记录失败"))
            let rows = try historyRows(in: root)
            let batch = try rows.map { row -> LaundryRecord in
                guard let id = nonEmpty(row["id"]) ?? nonEmpty(row["orderId"]),
                      let createdAt = parseDate(string(in: row, key: "createAt")) else {
                    throw UjingClientError.invalidResponse
                }
                let no = string(in: row, key: "no")
                return LaundryRecord(
                    id: stableUUID("D\(id)"),
                    kind: .water,
                    title: no.isEmpty ? "饮水设备" : "\(no)号饮水机",
                    location: string(in: row, key: "storeName"),
                    createdAt: createdAt,
                    amount: firstAmount(row, keys: ["payment", "amount", "payPrice"])
                )
            }
            records += batch.filter { $0.createdAt >= cutoff }
            if batch.count < 30 || batch.contains(where: { $0.createdAt < cutoff }) { break }
        }
        var seen = Set<UUID>()
        return records
            .filter { seen.insert($0.id).inserted }
            .sorted { $0.createdAt > $1.createdAt }
    }

    private func fetchWasherAmount(session auth: UjingSession, orderId: String) async throws -> Double? {
        guard !orderId.isEmpty else { return nil }
        let request = try makeRequest(
            path: "/api/v1/orders/\(orderId)/detail",
            query: [URLQueryItem(name: "additional", value: "price")],
            headers: businessHeaders(token: auth.token)
        )
        let root = try await execute(request, fallback: L10n.text("读取 U净订单金额失败"))
        let data = dictionary(root["data"]) ?? root
        return orderAmount(in: data)
    }

    /// 与 Android `UjingResponseParser.orderAmount` 一致：按顺序跳过 0/负数金额。
    private func orderAmount(in data: [String: Any]) -> Double? {
        for key in ["payPrice", "payment", "totalPayment"] {
            if let value = data[key] as? NSNumber {
                let amount = value.doubleValue
                if amount > 0 { return amount }
            } else if let value = data[key] as? String, let amount = Double(value), amount > 0 {
                return amount
            }
        }
        return nil
    }

    /// 支持 data 数组、data.items、顶层 items；只有实际数组才算明确结果，
    /// 空数组表示确认没有记录，null/空容器或其他结构一律视为无法识别。
    func historyRows(in root: [String: Any]) throws -> [[String: Any]] {
        if let raw = root["data"] {
            if let list = array(raw) { return list }
            if let data = dictionary(raw) {
                if let items = data["items"] {
                    guard let list = array(items) else { throw UjingClientError.invalidResponse }
                    return list
                }
            }
        }
        if let items = root["items"] {
            guard let list = array(items) else { throw UjingClientError.invalidResponse }
            return list
        }
        throw UjingClientError.invalidResponse
    }

    private func execute(_ request: URLRequest, fallback: String) async throws -> [String: Any] {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw UjingClientError.invalidResponse
        }
        // 网关可能用空响应体或 HTML 返回 401/403，鉴权失效不能依赖 JSON 解析成功。
        if http.statusCode == 401 || http.statusCode == 403 {
            throw UjingClientError.unauthorized
        }
        guard (200..<300).contains(http.statusCode) else {
            let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
            throw UjingClientError.failed(
                root.flatMap { nonEmpty($0["message"]) ?? nonEmpty($0["reason"]) }
                    ?? "HTTP \(http.statusCode)"
            )
        }
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw UjingClientError.invalidResponse
        }
        let code = int(in: root, key: "code")
        if code != 0 && code != 200 {
            let message = nonEmpty(root["message"]) ?? nonEmpty(root["reason"])
            if code == 401 || AuthSessionExpiry.isExpiredMessage(message ?? "") {
                throw UjingClientError.unauthorized
            }
            throw UjingClientError.failed(message ?? fallback)
        }
        return root
    }

    private func makeRequest(
        path: String,
        query: [URLQueryItem] = [],
        method: String = "GET",
        headers: [String: String],
        body: Data? = nil
    ) throws -> URLRequest {
        guard var components = URLComponents(url: baseURL, resolvingAgainstBaseURL: false) else {
            throw UjingClientError.invalidResponse
        }
        components.path = path
        components.queryItems = query.isEmpty ? nil : query
        guard let url = components.url else { throw UjingClientError.invalidResponse }
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.httpBody = body
        headers.forEach { request.setValue($1, forHTTPHeaderField: $0) }
        return request
    }

    private func businessHeaders(token: String) -> [String: String] {
        loginHeaders.merging([
            "x-app-code": "BI",
            "x-app-version": "2.4.2",
            "weex-version": "1.1.30",
            "Authorization": "Bearer \(token)"
        ]) { _, new in new }
    }

    private var loginHeaders: [String: String] {
        [
            "x-app-code": "ZI",
            "x-app-version": "2.4.3",
            "User-Agent": "U jing/2.4.3 (iPhone; iOS 17.3; Scale/3.00)",
            "x-mobile-brand": "apple",
            "x-mobile-model": "iPhone14,5",
            "x-user-geo": "-180.000000,-180.000000",
            "Content-Type": "application/json"
        ]
    }

    /// 明确为空数组时返回空字符串；结构无法识别时抛错，不能当作“没有运行订单”。
    private func runningOrderId(_ root: [String: Any]) throws -> String {
        let rows: [[String: Any]]
        if let data = dictionary(root["data"]), let items = array(data["items"]) {
            rows = items
        } else if let items = array(root["data"]) {
            rows = items
        } else if let items = array(root["items"]) {
            rows = items
        } else {
            // null、{} 或缺少数组都表示结构无法确认，不能当成“明确没有订单”。
            throw UjingClientError.invalidResponse
        }
        if rows.isEmpty { return "" }
        if let id = rows.compactMap({ nonEmpty($0["orderId"]) }).first { return id }
        // 有记录却没有 orderId，无法确认是否真的没有运行订单。
        throw UjingClientError.invalidResponse
    }

    private func washerKind(_ deviceType: String) -> LaundryKind {
        if deviceType.contains("烘干") || deviceType.contains("干衣") { return .dry }
        if deviceType.contains("饮水") || deviceType.contains("开水") { return .water }
        return .wash
    }

    private func parseDate(_ value: String) -> Date? {
        let iso = ISO8601DateFormatter()
        if let date = iso.date(from: value) { return date }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        return formatter.date(from: value)
    }

    /// 用订单号/设备号的 SHA-256 前 16 字节生成稳定 UUID。
    /// 原实现遇到非 ASCII/超长输入会回落到随机 UUID，导致每次刷新记录都换 id，
    /// SwiftUI diff 与本地通知去重都会失效。
    private func stableUUID(_ value: String) -> UUID {
        var bytes = Array(SHA256.hash(data: Data(value.utf8)).prefix(16))
        bytes[6] = (bytes[6] & 0x0F) | 0x50
        bytes[8] = (bytes[8] & 0x3F) | 0x80
        return UUID(uuid: (
            bytes[0], bytes[1], bytes[2], bytes[3],
            bytes[4], bytes[5], bytes[6], bytes[7],
            bytes[8], bytes[9], bytes[10], bytes[11],
            bytes[12], bytes[13], bytes[14], bytes[15]
        ))
    }

    private func dictionary(_ value: Any?) -> [String: Any]? {
        value as? [String: Any]
    }

    private func array(_ value: Any?) -> [[String: Any]]? {
        value as? [[String: Any]]
    }

    private func string(in dict: [String: Any]?, key: String) -> String {
        guard let value = dict?[key], !(value is NSNull) else { return "" }
        return String(describing: value)
    }

    private func int(in dict: [String: Any], key: String) -> Int {
        if let value = dict[key] as? Int { return value }
        if let value = dict[key] as? NSNumber { return value.intValue }
        return Int(string(in: dict, key: key)) ?? 0
    }

    private func nonEmpty(_ value: Any?) -> String? {
        guard let value, !(value is NSNull) else { return nil }
        let text = String(describing: value).trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : text
    }

    private func firstNonEmpty(_ values: String...) -> String {
        values.first { !$0.isEmpty } ?? ""
    }

    private func firstAmount(_ row: [String: Any], keys: [String]) -> Double? {
        for key in keys {
            if let value = row[key] as? NSNumber { return value.doubleValue }
            if let value = row[key] as? String, let amount = Double(value) { return amount }
        }
        return nil
    }
}
