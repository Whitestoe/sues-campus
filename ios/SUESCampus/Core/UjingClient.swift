import CryptoKit
import Foundation

struct UjingSession: Codable {
    var token: String
    var phone: String
    var savedAt: Date
}

struct UjingResult {
    var running: LaundryOrder?
    var history: [LaundryRecord]
}

enum UjingClientError: LocalizedError, Equatable {
    case invalidResponse
    case unauthorized
    case failed(String)

    var errorDescription: String? {
        switch self {
        case .invalidResponse: "U净返回了无法识别的数据"
        case .unauthorized: "U净登录状态已失效，请重新登录"
        case .failed(let message): message
        }
    }
}

struct UjingClient {
    private let baseURL = URL(string: "https://phoenix.ujing.online")!
    private let session: URLSession

    init() {
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 25
        configuration.timeoutIntervalForResource = 40
        session = URLSession(configuration: configuration)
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
        _ = try await execute(request, fallback: "验证码发送失败")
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
        let root = try await execute(request, fallback: "U净登录失败")
        let token = string(in: dictionary(root["data"]), key: "token")
        guard !token.isEmpty else {
            throw UjingClientError.failed("U净登录未返回 token")
        }
        return UjingSession(token: token, phone: phone, savedAt: Date())
    }

    func fetch(session auth: UjingSession) async throws -> UjingResult {
        async let running = fetchRunning(session: auth)
        async let orders = fetchHistory(session: auth)
        async let water = fetchWaterHistory(session: auth)
        // 运行中的订单失败不应让历史记录一起消失。
        let runningResult: LaundryOrder?
        do {
            runningResult = try await running
        } catch {
            runningResult = nil
        }
        let (orderRecords, waterRecords) = try await (orders, water)
        return UjingResult(
            running: runningResult,
            history: orderRecords + waterRecords
        )
    }

    private func fetchRunning(session auth: UjingSession) async throws -> LaundryOrder? {
        let request = try makeRequest(
            path: "/api/v1/orders/running",
            headers: businessHeaders(token: auth.token)
        )
        let root = try await execute(request, fallback: "读取洗衣订单失败")
        let orderId = runningOrderId(root)
        guard !orderId.isEmpty else { return nil }

        let detail = try makeRequest(
            path: "/api/v1/orders/\(orderId)/detail",
            query: [URLQueryItem(name: "additional", value: "price")],
            headers: businessHeaders(token: auth.token)
        )
        let detailRoot = try await execute(detail, fallback: "读取洗衣订单详情失败")
        guard let data = dictionary(detailRoot["data"]) else { return nil }
        let id = string(in: data, key: "orderId")
        guard !id.isEmpty else { return nil }
        let device = dictionary(data["device"])
        return LaundryOrder(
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
        )
    }

    private func fetchHistory(session auth: UjingSession) async throws -> [LaundryRecord] {
        let request = try makeRequest(
            path: "/api/v1/orders/history",
            query: [
                URLQueryItem(name: "page", value: "1"),
                URLQueryItem(name: "size", value: "30")
            ],
            headers: businessHeaders(token: auth.token)
        )
        let root = try await execute(request, fallback: "读取 U净洗衣记录失败")
        let rows = array(root["data"])
            ?? array(dictionary(root["data"])?["items"])
            ?? array(root["items"])
            ?? []
        return rows.compactMap { row in
            guard let id = nonEmpty(row["orderId"]),
                  let createdAt = parseDate(string(in: row, key: "createAt")) else { return nil }
            let deviceType = string(in: row, key: "deviceTypeName")
            let no = string(in: row, key: "deviceNo")
            return LaundryRecord(
                id: stableUUID("W\(id)"),
                kind: washerKind(deviceType),
                title: nonEmpty("\(no)号 · \(deviceType)") ?? "洗衣设备",
                location: string(in: row, key: "storeName"),
                createdAt: createdAt,
                amount: firstAmount(row, keys: ["payPrice", "payment", "totalPayment"])
            )
        }
    }

    private func fetchWaterHistory(session auth: UjingSession) async throws -> [LaundryRecord] {
        let body = try JSONSerialization.data(withJSONObject: ["skip": 0, "limit": 30])
        let request = try makeRequest(
            path: "/api/v1/water/waterOrderList",
            method: "POST",
            headers: businessHeaders(token: auth.token),
            body: body
        )
        let root = try await execute(request, fallback: "读取 U净饮水记录失败")
        let rows = array(root["data"])
            ?? array(dictionary(root["data"])?["items"])
            ?? array(root["items"])
            ?? []
        return rows.compactMap { row in
            guard let id = nonEmpty(row["id"]) ?? nonEmpty(row["orderId"]),
                  let createdAt = parseDate(string(in: row, key: "createAt")) else { return nil }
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
    }

    private func execute(_ request: URLRequest, fallback: String) async throws -> [String: Any] {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw UjingClientError.invalidResponse
        }
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw UjingClientError.invalidResponse
        }
        guard (200..<300).contains(http.statusCode) else {
            if http.statusCode == 401 || http.statusCode == 403 {
                throw UjingClientError.unauthorized
            }
            throw UjingClientError.failed(nonEmpty(root["message"]) ?? nonEmpty(root["reason"]) ?? "HTTP \(http.statusCode)")
        }
        let code = int(in: root, key: "code")
        if code != 0 && code != 200 {
            if code == 401 { throw UjingClientError.unauthorized }
            throw UjingClientError.failed(nonEmpty(root["message"]) ?? nonEmpty(root["reason"]) ?? fallback)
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

    private func runningOrderId(_ root: [String: Any]) -> String {
        let rows = array(dictionary(root["data"])?["items"])
            ?? array(root["data"])
            ?? array(root["items"])
            ?? []
        return rows.compactMap { nonEmpty($0["orderId"]) }.first ?? ""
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
