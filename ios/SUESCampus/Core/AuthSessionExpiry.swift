import Foundation

/// 服务端以成功 HTTP 状态返回业务失败时，只有明确的登录状态失效文案才允许清理会话。
enum AuthSessionExpiry {
    private static let markers = [
        "登录已失效",
        "登录失效",
        "登录已过期",
        "登录过期",
        "登录状态失效",
        "登录状态已失效",
        "未登录",
        "请重新登录",
        "会话已失效",
        "会话失效",
        "会话已过期",
        "会话过期",
        "token失效",
        "token过期",
        "token无效",
        "token已失效",
        "token已过期"
    ]

    static func isExpiredMessage(_ message: String) -> Bool {
        let normalized = message
            .lowercased()
            .replacingOccurrences(of: " ", with: "")
        guard !normalized.isEmpty else { return false }
        return markers.contains { normalized.contains($0) }
    }
}
