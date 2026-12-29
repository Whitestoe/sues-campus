import CommonCrypto
import CryptoKit
import Foundation
import Security

struct PerfectCampusSession: Codable {
    var deviceId: String
    var sessionId: String
    var appKey: String
    var phone: String
    var studentNo: String?
    var customerId: String?
    var savedAt: Date
}

struct PendingCampusLogin {
    var deviceId: String
    var sessionId: String
    var appKey: String
    var privateKey: SecKey
}

enum PerfectCampusError: LocalizedError, Equatable {
    case invalidResponse
    case crypto
    case unauthorized
    case failed(String)

    var errorDescription: String? {
        switch self {
        case .invalidResponse: L10n.text("完美校园返回了无法识别的数据")
        case .crypto: L10n.text("完美校园加密会话建立失败")
        case .unauthorized: L10n.text("完美校园登录状态已失效，请重新登录")
        case .failed(let message): message
        }
    }
}

struct CampusCardFetchResult {
    var card: CampusCardSnapshot
    /// false 表示余额已确认，但交易明细查询/解析失败，调用方需保留旧账单。
    var transactionsConfirmed: Bool

    func merged(into existing: CampusCardSnapshot) -> CampusCardSnapshot {
        var merged = card
        if !transactionsConfirmed {
            merged.transactions = existing.transactions
        }
        return merged
    }
}

struct PerfectCampusClient {
    private let loginBase = URL(string: "https://app.17wanxiao.com/campus/cam_iface46/")!
    private let cardURL = URL(string: "https://server.17wanxiao.com/YKT_Interface/xyk")!
    static let tripleDesIV = Data("66666666".utf8)
    private let session: URLSession

    init(session: URLSession? = nil) {
        if let session {
            self.session = session
            return
        }
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 30
        configuration.timeoutIntervalForResource = 45
        self.session = URLSession(configuration: configuration)
    }

    func beginLogin(deviceId: String) async throws -> PendingCampusLogin {
        let attributes: [String: Any] = [
            kSecAttrKeyType as String: kSecAttrKeyTypeRSA,
            kSecAttrKeySizeInBits as String: 1024,
            kSecPrivateKeyAttrs as String: [
                kSecAttrIsPermanent as String: false
            ]
        ]
        var error: Unmanaged<CFError>?
        guard let privateKey = SecKeyCreateRandomKey(attributes as CFDictionary, &error),
              let publicKey = SecKeyCopyPublicKey(privateKey) else {
            throw PerfectCampusError.crypto
        }
        guard let publicRepresentation = SecKeyCopyExternalRepresentation(publicKey, &error) else {
            throw PerfectCampusError.crypto
        }
        let publicData = publicRepresentation as Data
        let header = Data([
            0x30, 0x81, 0x9f, 0x30, 0x0d, 0x06, 0x09,
            0x2a, 0x86, 0x48, 0x86, 0xf7, 0x0d, 0x01,
            0x01, 0x01, 0x05, 0x00, 0x03, 0x81, 0x8d,
            0x00
        ])
        let publicBase64 = (header + publicData).base64EncodedString()
        let encrypted = try await postText(
            url: loginBase.appendingPathComponent("exchangeSecretkey.action"),
            payload: ["key": publicBase64]
        )
        guard let encryptedData = Data(base64Encoded: encrypted) else {
            throw PerfectCampusError.invalidResponse
        }
        guard let decryptedRepresentation = SecKeyCreateDecryptedData(
            privateKey,
            .rsaEncryptionPKCS1,
            encryptedData as CFData,
            &error
        ) else {
            throw PerfectCampusError.crypto
        }
        let decrypted = decryptedRepresentation as Data
        let info = try jsonObject(decrypted)
        let sessionId = string(info, "session")
        let appKey = String(string(info, "key").prefix(24))
        guard !sessionId.isEmpty, appKey.utf8.count == 24 else {
            throw PerfectCampusError.invalidResponse
        }
        return PendingCampusLogin(
            deviceId: deviceId,
            sessionId: sessionId,
            appKey: appKey,
            privateKey: privateKey
        )
    }

    func sendCode(pending: PendingCampusLogin, phone: String) async throws {
        let payload: [String: Any] = [
            "action": "registAndLogin",
            "deviceId": pending.deviceId,
            "mobile": phone,
            "requestMethod": "cam_iface46/gainMatrixCaptcha.action",
            "type": "sms"
        ]
        let response = try await postEncrypted(
            path: "gainMatrixCaptcha.action",
            payload: payload,
            pending: pending
        )
        try requireSuccess(response, fallback: L10n.text("验证码发送失败"))
    }

    func loginWithSms(
        pending: PendingCampusLogin,
        phone: String,
        code: String
    ) async throws -> PerfectCampusSession {
        let payload: [String: Any] = [
            "appCode": "M002",
            "deviceId": pending.deviceId,
            "netWork": "wifi",
            "qudao": "guanwang",
            "requestMethod": "cam_iface46/registerUsersByTelAndLoginNew.action",
            "shebeixinghao": "sues-campus",
            "sms": code,
            "systemType": "android",
            "telephoneInfo": "14",
            "telephoneModel": "SUES Campus",
            "mobile": phone,
            "type": "2",
            "wanxiaoVersion": 10558101
        ]
        let response = try await postEncrypted(
            path: "registerUsersByTelAndLoginNew.action",
            payload: payload,
            pending: pending
        )
        try requireSuccess(response, fallback: L10n.text("短信登录失败"))
        let user = try sessionUser(response, pending: pending)
        return PerfectCampusSession(
            deviceId: pending.deviceId,
            sessionId: pending.sessionId,
            appKey: pending.appKey,
            phone: phone,
            studentNo: firstNonEmpty(
                string(user, "authStuNo"),
                string(user, "studentNo")
            ),
            customerId: firstNonEmpty(
                string(user, "customId"),
                string(user, "customerId")
            ),
            savedAt: Date()
        )
    }

    func fetchCard(session auth: PerfectCampusSession) async throws -> CampusCardFetchResult {
        let root = try await cardRequest(session: auth, method: "XYK_BASE_INFO", param: [:])
        try requireCampusSuccess(root, fallback: L10n.text("校园卡查询失败"))
        guard let body = cardBody(root) else {
            throw PerfectCampusError.invalidResponse
        }
        let main = decimal(body, "mainFare") ?? 0
        let subsidy = decimal(body, "subsidyFare") ?? 0
        // 余额缺失时不能静默回落成 0 元：那是“查询成功但没数据”的假象。
        guard let balance = decimal(body, "balance", "cardBalance", "money")
            ?? (decimal(body, "mainFare") == nil && decimal(body, "subsidyFare") == nil
                ? nil : main + subsidy) else {
            throw PerfectCampusError.invalidResponse
        }
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        let today = Date()
        let monthStart = Calendar.current.date(
            from: Calendar.current.dateComponents([.year, .month], from: today)
        ) ?? today
        let param: [String: Any] = [
            "beginDate": formatter.string(from: monthStart),
            "endDate": formatter.string(from: today),
            "beginIndex": 0,
            "count": 100
        ]
        var transactions: [CardTransaction] = []
        var transactionsConfirmed = true
        do {
            let transactionRoot = try await cardRequest(
                session: auth,
                method: "XYK_TRADE_DETAIL",
                param: param
            )
            transactions = try parseTransactions(transactionRoot)
        } catch {
            if Task.isCancelled { throw error }
            if let campus = error as? PerfectCampusError, campus == .unauthorized {
                throw campus
            }
            // 余额与交易是两个独立调用：明细失败只降级为部分成功，不能丢掉余额或清空旧账单。
            NSLog(
                "[PerfectCampus] transaction detail unavailable (%@)",
                String(describing: type(of: error))
            )
            transactionsConfirmed = false
        }
        let cardNumber = firstNonEmpty(
            string(body, "outid"),
            string(body, "cardNo"),
            string(body, "cardNumber")
        )
        return CampusCardFetchResult(
            card: CampusCardSnapshot(
                balance: balance,
                cardNumber: cardNumber.isEmpty ? nil : cardNumber,
                transactions: transactions,
                fetchedAt: Date(),
                needsLogin: false
            ),
            transactionsConfirmed: transactionsConfirmed
        )
    }

    private func postEncrypted(
        path: String,
        payload: [String: Any],
        pending: PendingCampusLogin
    ) async throws -> [String: Any] {
        let payloadData = try JSONSerialization.data(withJSONObject: payload)
        let protected = try tripleDES(payloadData, key: Data(pending.appKey.utf8), encrypt: true)
        let upload: [String: Any] = [
            "session": pending.sessionId,
            "data": protected.base64EncodedString()
        ]
        let body = try JSONSerialization.data(withJSONObject: upload)
        var request = URLRequest(url: loginBase.appendingPathComponent(path))
        request.httpMethod = "POST"
        request.httpBody = body
        request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        request.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue(sha256(body), forHTTPHeaderField: "campusSign")
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode) else {
            throw PerfectCampusError.failed(L10n.text("完美校园服务暂不可用"))
        }
        return try jsonObject(data)
    }

    /// 密钥交换接口返回的是纯文本 Base64，不是 JSON；解析成 JSON 会在发送验证码前就报“无法识别的数据”。
    private func postText(url: URL, payload: [String: Any]) async throws -> String {
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.httpBody = try JSONSerialization.data(withJSONObject: payload)
        request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        request.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode) else {
            throw PerfectCampusError.failed(L10n.text("完美校园服务暂不可用"))
        }
        guard let text = String(data: data, encoding: .utf8) else {
            Self.logBody(data, where: "postText \(url.path)")
            throw PerfectCampusError.invalidResponse
        }
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw PerfectCampusError.failed(L10n.text("完美校园返回了空响应")) }
        return trimmed
    }

    private func cardRequest(
        session auth: PerfectCampusSession,
        method: String,
        param: [String: Any]
    ) async throws -> [String: Any] {
        let paramData = try JSONSerialization.data(withJSONObject: param)
        let paramText = String(data: paramData, encoding: .utf8) ?? "{}"
        let body = [
            ("token", auth.sessionId),
            ("method", method),
            ("param", paramText)
        ]
        .map { "\($0.0)=\(formEncode($0.1))" }
        .joined(separator: "&")
        var request = URLRequest(url: cardURL)
        request.httpMethod = "POST"
        request.httpBody = Data(body.utf8)
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        request.setValue(Self.webUserAgent, forHTTPHeaderField: "User-Agent")
        request.setValue(
            "https://server.17wanxiao.com/YKT_Interface/v2/index.html?utm_source=app&utm_medium=card&UAinfo=wanxiao",
            forHTTPHeaderField: "Referer"
        )
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw PerfectCampusError.invalidResponse
        }
        guard (200..<300).contains(http.statusCode) else {
            if http.statusCode == 401 || http.statusCode == 403 {
                throw PerfectCampusError.unauthorized
            }
            throw PerfectCampusError.failed(L10n.text("校园卡服务暂不可用"))
        }
        return try jsonObject(data)
    }

    private func sessionUser(
        _ response: [String: Any],
        pending: PendingCampusLogin
    ) throws -> [String: Any] {
        guard let encrypted = response["data"] as? String,
              let cipher = Data(
                base64Encoded: encrypted
                    .replacingOccurrences(of: "\r", with: "")
                    .replacingOccurrences(of: "\n", with: "")
              ) else {
            return response
        }
        let plain = try tripleDES(cipher, key: Data(pending.appKey.utf8), encrypt: false)
        let root = try jsonObject(plain)
        return root["user"] as? [String: Any] ?? root
    }

    /// 业务失败或结构无法识别时抛错；只有服务端明确给出空列表才算“没有交易”。
    func parseTransactions(_ root: [String: Any]) throws -> [CardTransaction] {
        try requireCampusSuccess(root, fallback: L10n.text("校园卡交易明细查询失败"))
        let body = root["body"] ?? root["data"]
        let resolved: Any
        if let text = body as? String {
            guard let data = text.data(using: .utf8),
                  let decoded = try? JSONSerialization.jsonObject(with: data) else {
                throw PerfectCampusError.invalidResponse
            }
            resolved = decoded
        } else if let body {
            resolved = body
        } else {
            resolved = root
        }
        let rows: [[String: Any]]
        if let list = resolved as? [[String: Any]] {
            rows = list
        } else if let object = resolved as? [String: Any] {
            let keys = ["items", "list", "rows", "data", "details"]
            if let key = keys.first(where: { object[$0] != nil }) {
                guard let list = object[key] as? [[String: Any]] else {
                    throw PerfectCampusError.invalidResponse
                }
                rows = list
            } else {
                throw PerfectCampusError.invalidResponse
            }
        } else {
            throw PerfectCampusError.invalidResponse
        }
        let parsed = try rows.map { row -> CardTransaction in
            let place = firstNonEmpty(
                string(row, "accdscrp"),
                string(row, "description"),
                string(row, "termName"),
                string(row, "dscrp"),
                string(row, "merchant")
            )
            let description = place.isEmpty ? L10n.text("校园卡交易") : place
            let rawAmount = decimal(
                row,
                "tranamt", "tranAmt", "transAmount", "amount", "money",
                "paymoney", "tradeMoney", "tradeAmount", "opfare"
            )
            let isExpense = rawAmount.map { $0 < 0 } ?? false
            let time = firstNonEmpty(
                string(row, "businessopdt"),
                string(row, "opdt"),
                string(row, "tradeTime"),
                string(row, "time"),
                string(row, "date")
            )
            guard !time.isEmpty || !place.isEmpty || rawAmount != nil else {
                throw PerfectCampusError.invalidResponse
            }
            return CardTransaction(
                time: time,
                place: description,
                amount: rawAmount.map { isExpense ? -abs($0) : abs($0) },
                category: classify(description, isExpense: isExpense),
                isExpense: isExpense
            )
        }
        return parsed
    }

    private func cardBody(_ root: [String: Any]) -> [String: Any]? {
        let raw = root["body"] ?? root["data"]
        if let text = raw as? String,
           let data = text.data(using: .utf8),
           let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            return object
        }
        return raw as? [String: Any] ?? root
    }

    private func requireSuccess(_ root: [String: Any], fallback: String) throws {
        let result: Bool
        if let boolean = root["result_"] as? Bool {
            result = boolean
        } else {
            result = string(root, "result_").lowercased() == "true"
        }
        if !result {
            throw PerfectCampusError.failed(
                firstNonEmpty(string(root, "message_"), string(root, "message"), fallback)
            )
        }
    }

    private func requireCampusSuccess(_ root: [String: Any], fallback: String) throws {
        guard let rawValue = root["result_"] else { return }
        if let boolean = rawValue as? Bool {
            if !boolean { throw campusFailure(root, fallback: fallback) }
            return
        }
        let raw = string(root, "result_").lowercased()
        let ok = raw == "true" || raw == "1"
        if !ok {
            throw campusFailure(root, fallback: fallback)
        }
    }

    private func campusFailure(_ root: [String: Any], fallback: String) -> PerfectCampusError {
        let message = firstNonEmpty(string(root, "message_"), string(root, "message"), fallback)
        return AuthSessionExpiry.isExpiredMessage(message)
            ? .unauthorized
            : .failed(message)
    }

    private func tripleDES(_ input: Data, key: Data, encrypt: Bool) throws -> Data {
        var output = Data(count: input.count + kCCBlockSize3DES)
        let outputCapacity = output.count
        var outputLength = 0
        let status = output.withUnsafeMutableBytes { outputBytes in
            input.withUnsafeBytes { inputBytes in
                key.withUnsafeBytes { keyBytes in
                    Self.tripleDesIV.withUnsafeBytes { ivBytes in
                        CCCrypt(
                            CCOperation(encrypt ? kCCEncrypt : kCCDecrypt),
                            CCAlgorithm(kCCAlgorithm3DES),
                            CCOptions(kCCOptionPKCS7Padding),
                            keyBytes.baseAddress,
                            key.count,
                            ivBytes.baseAddress,
                            inputBytes.baseAddress,
                            input.count,
                            outputBytes.baseAddress,
                            outputCapacity,
                            &outputLength
                        )
                    }
                }
            }
        }
        guard status == kCCSuccess else { throw PerfectCampusError.crypto }
        return output.prefix(outputLength)
    }

    private func sha256(_ data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
    }

    private func jsonObject(_ data: Data) throws -> [String: Any] {
        guard let raw = try? JSONSerialization.jsonObject(with: data),
              let object = raw as? [String: Any] else {
            Self.logBody(data, where: "jsonObject")
            throw PerfectCampusError.invalidResponse
        }
        return object
    }

    /// 解析失败只记录上下文和字节数；响应体可能含账号、token 或账单，禁止写入系统日志。
    private static func logBody(_ data: Data, where context: String) {
        NSLog("[PerfectCampus] %@ parse failed: %ld bytes", context, data.count)
    }

    private func formEncode(_ value: String) -> String {
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: "-._~")
        return value.addingPercentEncoding(withAllowedCharacters: allowed) ?? value
    }

    private func decimal(_ row: [String: Any], _ keys: String...) -> Double? {
        for key in keys {
            if let value = row[key] as? NSNumber { return value.doubleValue }
            if let value = row[key] as? String,
               let match = value.replacingOccurrences(of: ",", with: "").range(
                of: #"-?\d+(?:\.\d+)?"#,
                options: .regularExpression
               ) {
                return Double(value[match])
            }
        }
        return nil
    }

    private func classify(_ description: String, isExpense: Bool) -> String {
        let text = description
        // 存储稳定分类标识，不要在持久化模型中写入已本地化的显示文案；
        // 否则切换语言后旧缓存的分类会停留在旧语言，并与新记录拆成两组。
        if ["电费", "购电", "电控", "电表"].contains(where: text.contains) { return "电费" }
        if ["水费", "热水", "开水", "饮水", "洗浴"].contains(where: text.contains) { return "水费" }
        if ["食堂", "餐厅", "餐饮", "食品", "饭", "面", "粉", "奶茶", "咖啡", "水果"].contains(where: text.contains) {
            return "饮食"
        }
        return isExpense ? "其他" : "充值"
    }

    private func string(_ dict: [String: Any], _ key: String) -> String {
        guard let value = dict[key], !(value is NSNull) else { return "" }
        return String(describing: value).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func firstNonEmpty(_ values: String...) -> String {
        values.first { !$0.isEmpty } ?? ""
    }

    private static let userAgent = "Dalvik/2.1.0 (Linux; U; Android 14; SUES Campus)"
    private static let webUserAgent =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
}
