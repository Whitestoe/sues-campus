import Foundation

/// 与 Android `CampusNetworkProbe` 等价：发起不带 Cookie 的只读请求，
/// 判断当前网络能否直接访问校内教务入口。
///
/// 用途：教务页加载失败时区分“没连校园网/VPN”和“登录/解析出错”，
/// 否则用户只会看到笼统的 `NSURLError` 文案。
enum AcademicNetworkProbe {
    static let probeURL = URL(string: "https://jxfw.sues.edu.cn/student/login")!
    private static let probeHost = "jxfw.sues.edu.cn"
    private static let userAgent = "SUES-Campus-Network-Probe/1.0"

    static func isAvailable() async -> Bool {
        if await probe(method: "HEAD") {
            return true
        }
        return await probe(method: "GET")
    }

    private static func probe(method: String) async -> Bool {
        var request = URLRequest(url: probeURL)
        request.httpMethod = method
        request.timeoutInterval = 4
        request.cachePolicy = .reloadIgnoringLocalCacheData
        request.setValue(userAgent, forHTTPHeaderField: "User-Agent")

        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 4
        configuration.timeoutIntervalForResource = 4
        configuration.httpShouldSetCookies = false
        configuration.httpCookieAcceptPolicy = .never
        let session = URLSession(configuration: configuration)
        defer { session.invalidateAndCancel() }

        do {
            let (_, response) = try await session.data(for: request)
            guard let http = response as? HTTPURLResponse,
                  let host = response.url?.host?.lowercased() else {
                return false
            }
            // 与 Android 一致：必须仍是 jxfw 主机，且 2xx/3xx 才算可达。
            return host == probeHost && (200...399).contains(http.statusCode)
        } catch {
            return false
        }
    }
}
