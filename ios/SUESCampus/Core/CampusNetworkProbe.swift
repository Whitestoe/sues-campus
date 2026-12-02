import Foundation

enum CampusNetworkProbe {
    private static let probeURL = URL(string: "https://jxfw.sues.edu.cn/student/login")!
    private static let probeHost = "jxfw.sues.edu.cn"

    private static let session: URLSession = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 4
        configuration.timeoutIntervalForResource = 5
        return URLSession(configuration: configuration)
    }()

    static func isAvailable() async -> Bool {
        let headStatus = await status(method: "HEAD")
        if let headStatus, (200..<400).contains(headStatus) {
            return true
        }
        if headStatus == 405 || headStatus == 501,
           let getStatus = await status(method: "GET") {
            return (200..<400).contains(getStatus)
        }
        return false
    }

    private static func status(method: String) async -> Int? {
        var request = URLRequest(url: probeURL)
        request.httpMethod = method
        request.timeoutInterval = 4
        request.setValue("SUES-Campus-Network-Probe/1.0", forHTTPHeaderField: "User-Agent")
        do {
            let (_, response) = try await session.data(for: request)
            guard let http = response as? HTTPURLResponse,
                  http.url?.host?.lowercased() == probeHost else {
                return nil
            }
            return http.statusCode
        } catch {
            return nil
        }
    }
}
