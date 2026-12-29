import Foundation
import WebKit

struct ChaoxingCourse {
    var courseId: String
    var classId: String
    var cpi: String
    var name: String

    var identity: String { "\(courseId)_\(classId)_\(cpi)" }

    var pageURL: String {
        "https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=\(courseId)&clazzid=\(classId)&cpi=\(cpi)&ismooc2=1&v=2"
    }
}

enum ChaoxingError: LocalizedError, Equatable {
    case signedOut
    case invalidData
    case partial
    case staleSession

    var errorDescription: String? {
        switch self {
        case .signedOut: L10n.text("学习通登录已失效，请重新登录")
        case .invalidData: L10n.text("学习通返回的数据无法识别")
        case .partial: L10n.text("学习通部分数据未能更新，已保留原有缓存")
        case .staleSession: L10n.text("学习通登录状态已变化，请重新同步")
        }
    }
}

/// 一次抓取的结构化结果：只有 `trustedScopes` 内的结果才允许替换旧缓存。
struct ChaoxingFetchResult {
    struct Scope: Hashable {
        let course: String
        let kind: LearningKind
    }

    /// 可信范围内的任务；空数组代表服务端明确返回“没有事项”，而不是解析失败。
    var tasks: [LearningTask]
    var trustedScopes: Set<Scope>
    /// 本次实际请求过的课程名（受前 20 门上限约束）。
    var attemptedCourses: Set<String>
    /// 课程列表是否已完整取回；为真时才可清理已不在列表里的旧课程任务。
    var isCourseListComplete: Bool
    /// 是否有范围无法确认（成功但解析为空、或子请求失败）。
    var hasUnknownScopes: Bool

    /// 只替换可信范围，未知/失败范围沿用旧任务；避免把“无法确认”当成“没有”。
    func merged(with existing: [LearningTask]) -> [LearningTask] {
        var result = existing.filter { task in
            if isCourseListComplete, !attemptedCourses.contains(task.course) { return false }
            return !trustedScopes.contains(Scope(course: task.course, kind: task.kind))
        }
        result += tasks
        var seen = Set<String>()
        return result
            .filter {
                seen.insert("\($0.kind.rawValue)|\($0.title)|\($0.course)|\($0.dueAt?.timeIntervalSince1970 ?? 0)")
                    .inserted
            }
            .sorted {
                if $0.active != $1.active { return $0.active }
                return ($0.dueAt ?? .distantFuture) < ($1.dueAt ?? .distantFuture)
            }
    }
}

struct ChaoxingClient {
    private let userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
    private let session: URLSession

    init() {
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 20
        configuration.timeoutIntervalForResource = 35
        session = URLSession(configuration: configuration)
    }

    static func cookieHeader() async -> String {
        let cookies = await withCheckedContinuation { continuation in
            WKWebsiteDataStore.default().httpCookieStore.getAllCookies {
                continuation.resume(returning: $0)
            }
        }
        return cookies
            .filter { $0.domain.contains("chaoxing.com") }
            .map { "\($0.name)=\($0.value)" }
            .joined(separator: "; ")
    }

    /// 与 Android `WebSessionCleaner.clearLearning()` 对齐：退出后清掉学习通网页会话，
    /// 下次打开登录页不会带着旧 Cookie 直接进入已登录状态。
    static func clearCookies() async {
        let store = WKWebsiteDataStore.default().httpCookieStore
        let cookies = await withCheckedContinuation { continuation in
            store.getAllCookies { continuation.resume(returning: $0) }
        }
        for cookie in cookies where cookie.domain.contains("chaoxing.com") {
            await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
                store.delete(cookie) { continuation.resume() }
            }
        }
    }

    func fetch(cookieHeader: String) async throws -> ChaoxingFetchResult {
        guard !cookieHeader.isEmpty else { throw ChaoxingError.signedOut }
        let courses = try await fetchCourses(cookieHeader: cookieHeader)
        let requested = Array(courses.prefix(20))
        var tasks: [LearningTask] = []
        var trustedScopes = Set<ChaoxingFetchResult.Scope>()
        var unknownCount = 0
        for course in requested {
            func record(_ items: [LearningTask]?, kind: LearningKind) {
                guard let items else {
                    unknownCount += 1
                    return
                }
                trustedScopes.insert(ChaoxingFetchResult.Scope(course: course.name, kind: kind))
                tasks += items
            }
            do {
                record(try await fetchHomework(course, cookieHeader: cookieHeader), kind: .homework)
            } catch let error as ChaoxingError where error == .signedOut {
                throw error
            } catch {
                if Task.isCancelled { throw CancellationError() }
                unknownCount += 1
            }
            do {
                record(try await fetchExams(course, cookieHeader: cookieHeader), kind: .exam)
            } catch let error as ChaoxingError where error == .signedOut {
                throw error
            } catch {
                if Task.isCancelled { throw CancellationError() }
                unknownCount += 1
            }
            do {
                record(try await fetchSignIns(course, cookieHeader: cookieHeader), kind: .signIn)
            } catch let error as ChaoxingError where error == .signedOut {
                throw error
            } catch {
                if Task.isCancelled { throw CancellationError() }
                unknownCount += 1
            }
        }
        // 没有任何可信范围（全部失败，或全部成功但无法解析）时按失败处理。
        if requested.isEmpty || trustedScopes.isEmpty {
            throw ChaoxingError.invalidData
        }
        return ChaoxingFetchResult(
            tasks: tasks,
            trustedScopes: trustedScopes,
            attemptedCourses: Set(requested.map(\.name)),
            isCourseListComplete: courses.count <= 20,
            hasUnknownScopes: unknownCount > 0
        )
    }

    /// 与 Android `ChaoxingClient.fetchDisplayName()`（`data/ChaoxingClient.kt:79-87`）一致：
    /// `sso.chaoxing.com/apis/login/userLogin4Uname.do` → `msg.name`。
    func fetchDisplayName(cookieHeader: String) async throws -> String {
        guard !cookieHeader.isEmpty else { throw ChaoxingError.signedOut }
        let data = try await request(
            url: "https://sso.chaoxing.com/apis/login/userLogin4Uname.do",
            cookieHeader: cookieHeader,
            referer: "https://i.chaoxing.com/base?ws=1"
        )
        guard
            let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
            (root["result"] as? Int) == 1,
            let msg = root["msg"] as? [String: Any],
            let name = msg["name"] as? String,
            !name.isEmpty
        else { throw ChaoxingError.invalidData }
        return name
    }

    private func fetchCourses(cookieHeader: String) async throws -> [ChaoxingCourse] {
        let url = "https://mooc1-api.chaoxing.com/mycourse/backclazzdata" +
            "?view=json&rss=1&pageSize=100&pageIndex=1"
        let data = try await request(
            url: url,
            cookieHeader: cookieHeader,
            referer: "https://i.chaoxing.com/base?ws=1"
        )
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let channels = root["channelList"] as? [[String: Any]] else {
            throw ChaoxingError.invalidData
        }
        var courses: [ChaoxingCourse] = []
        for channel in channels {
            guard let content = channel["content"] as? [String: Any],
                  let course = content["course"] as? [String: Any],
                  let values = course["data"] as? [[String: Any]],
                  let item = values.first else { continue }
            if int(content["isretire"]) == 1 { continue }
            let courseId = firstNonEmpty(
                string(item["courseId"]),
                string(item["id"]),
                string(channel["key"])
            )
            let classId = firstNonEmpty(
                string(content["id"]),
                string(channel["key"]),
                string(item["classId"])
            )
            guard !courseId.isEmpty, !classId.isEmpty else { continue }
            courses.append(ChaoxingCourse(
                courseId: courseId,
                classId: classId,
                cpi: firstNonEmpty(string(content["cpi"]), string(item["cpi"])),
                name: firstNonEmpty(
                    string(item["name"]),
                    string(item["courseName"]),
                    L10n.format("课程 %@", courseId)
                )
            ))
        }
        guard !courses.isEmpty else { throw ChaoxingError.invalidData }
        var seen = Set<String>()
        return courses.filter { seen.insert($0.identity).inserted }
    }

    private func fetchHomework(
        _ course: ChaoxingCourse,
        cookieHeader: String
    ) async throws -> [LearningTask]? {
        let url = "https://mooc1.chaoxing.com/mooc2/work/list" +
            "?courseId=\(course.courseId)&classId=\(course.classId)" +
            "&cpi=\(course.cpi)&ut=s"
        let data = try await request(
            url: url,
            cookieHeader: cookieHeader,
            referer: course.pageURL
        )
        return try parseList(html: text(data), kind: .homework, course: course.name)
    }

    private func fetchExams(
        _ course: ChaoxingCourse,
        cookieHeader: String
    ) async throws -> [LearningTask]? {
        let url = "https://mooc1.chaoxing.com/exam-ans/mooc2/exam/exam-list" +
            "?courseid=\(course.courseId)&clazzid=\(course.classId)" +
            "&cpi=\(course.cpi)&ut=s"
        let data = try await request(
            url: url,
            cookieHeader: cookieHeader,
            referer: course.pageURL
        )
        return try parseList(html: text(data), kind: .exam, course: course.name)
    }

    private func fetchSignIns(
        _ course: ChaoxingCourse,
        cookieHeader: String
    ) async throws -> [LearningTask]? {
        let timestamp = Int(Date().timeIntervalSince1970 * 1000)
        let url = "https://mobilelearn.chaoxing.com/v2/apis/active/student/activelist" +
            "?fid=0&courseId=\(course.courseId)&classId=\(course.classId)&_=\(timestamp)"
        let data = try await request(
            url: url,
            cookieHeader: cookieHeader,
            referer: course.pageURL
        )
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              int(root["result"]) == 1,
              let body = root["data"] as? [String: Any],
              let items = body["activeList"] as? [[String: Any]] else {
            // 结构不符/result!=1 时无法确认“没有签到”，返回 nil 让上层保留旧缓存。
            return nil
        }
        let cutoff = Date().addingTimeInterval(-7 * 86_400)
        return items.compactMap { item in
            guard int(item["activeType"]) == 2 else { return nil }
            let statusCode = int(item["status"])
            let start = epochDate(item["startTime"])
            let end = epochDate(item["endTime"])
            let reference = end ?? start
            if statusCode != 1 && (reference == nil || reference! < cutoff) { return nil }
            let active = statusCode == 1
            return LearningTask(
                kind: .signIn,
                title: firstNonEmpty(string(item["nameOne"]), string(item["name"]), "签到"),
                course: course.name,
                status: active ? "进行中" : "已结束",
                dueAt: reference,
                active: active
            )
        }
    }

    private func request(
        url: String,
        cookieHeader: String,
        referer: String
    ) async throws -> Data {
        guard let target = URL(string: url) else { throw ChaoxingError.invalidData }
        var request = URLRequest(url: target)
        request.setValue(cookieHeader, forHTTPHeaderField: "Cookie")
        request.setValue(userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue("application/json, text/html, */*", forHTTPHeaderField: "Accept")
        request.setValue(referer, forHTTPHeaderField: "Referer")
        request.setValue("XMLHttpRequest", forHTTPHeaderField: "X-Requested-With")
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw ChaoxingError.invalidData
        }
        if http.statusCode == 401 || http.statusCode == 403 {
            throw ChaoxingError.signedOut
        }
        guard (200..<300).contains(http.statusCode) else {
            throw ChaoxingError.invalidData
        }
        if let body = String(data: data, encoding: .utf8),
           body.contains("passport2.chaoxing.com"),
           body.contains("fanyalogin") {
            throw ChaoxingError.signedOut
        }
        return data
    }

    /// 返回 nil 表示响应成功但无法确认结果（空页面/结构不符），调用方必须保留旧缓存。
    private func parseList(html: String, kind: LearningKind, course: String) throws -> [LearningTask]? {
        if html.contains("passport2.chaoxing.com") { throw ChaoxingError.signedOut }
        guard !html.isEmpty else { return nil }
        guard let rowRegex = try? NSRegularExpression(
            pattern: #"<li\b([^>]*)>(.*?)</li>"#,
            options: [.caseInsensitive, .dotMatchesLineSeparators]
        ) else { return nil }
        let range = NSRange(html.startIndex..., in: html)
        let matches = rowRegex.matches(in: html, range: range)
        // 一行都没有匹配到时，无法区分“真的没有”与页面改版/风控页，按未知处理。
        guard !matches.isEmpty else { return nil }
        return matches.compactMap { match -> LearningTask? in
            guard let bodyRange = Range(match.range(at: 2), in: html) else { return nil }
            let rawBody = String(html[bodyRange])
            let body = cleanHTML(rawBody)
            guard !body.isEmpty else { return nil }
            let title = firstMatch(
                rawBody,
                pattern: #"class="[^"]*overHidden2[^"]*"[^>]*(?:title="([^"]+)")?"#
            ) ?? body.components(separatedBy: "   ").first ?? body
            let status = firstMatch(
                rawBody,
                pattern: #"class="[^"]*status[^"]*"[^>]*>(.*?)</"#
            ) ?? (kind == .homework ? "未交" : "待查看")
            if ["已完成", "已交", "已结束", "已过期", "已批阅"].contains(where: status.contains) {
                return nil
            }
            return LearningTask(
                kind: kind,
                title: title.trimmingCharacters(in: .whitespacesAndNewlines),
                course: course,
                status: status,
                dueAt: parseEventTime(body),
                active: true
            )
        }
        .prefix(40)
        .map { $0 }
    }

    private func cleanHTML(_ value: String) -> String {
        decodeEntities(
            value
                .replacingOccurrences(of: #"<br\s*/?>"#, with: " ", options: .regularExpression)
                .replacingOccurrences(of: #"<[^>]+>"#, with: " ", options: .regularExpression)
                .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
                .trimmingCharacters(in: .whitespacesAndNewlines)
        )
    }

    private func parseEventTime(_ value: String) -> Date? {
        if let regex = try? NSRegularExpression(
            pattern: #"剩余\s*(?:(\d+)\s*天)?\s*(?:(\d+)\s*小时)?\s*(?:(\d+)\s*分钟)?"#
        ), let match = regex.firstMatch(in: value, range: NSRange(value.startIndex..., in: value)) {
            func group(_ index: Int) -> Int {
                guard index < match.numberOfRanges,
                      let range = Range(match.range(at: index), in: value) else { return 0 }
                return Int(value[range]) ?? 0
            }
            let days = group(1)
            let hours = group(2)
            let minutes = group(3)
            let seconds = (days * 86_400) + (hours * 3_600) + (minutes * 60)
            if seconds > 0 { return Date().addingTimeInterval(TimeInterval(seconds)) }
        }
        guard let range = value.range(
            of: #"20\d{2}[-/年]\d{1,2}[-/月]\d{1,2}(?:日)?\s+\d{1,2}:\d{2}"#,
            options: .regularExpression
        ) else { return nil }
        let normalized = String(value[range])
            .replacingOccurrences(of: "年", with: "-")
            .replacingOccurrences(of: "月", with: "-")
            .replacingOccurrences(of: "日", with: "")
            .replacingOccurrences(of: "/", with: "-")
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        for pattern in ["yyyy-M-d H:mm", "yyyy-M-d HH:mm"] {
            formatter.dateFormat = pattern
            if let date = formatter.date(from: normalized) { return date }
        }
        return nil
    }

    private func regexNumbers(_ value: String) -> [Int] {
        guard let regex = try? NSRegularExpression(pattern: #"\d+"#) else { return [] }
        let range = NSRange(value.startIndex..., in: value)
        return regex.matches(in: value, range: range).compactMap { match in
            guard let range = Range(match.range, in: value) else { return nil }
            return Int(value[range])
        }
    }

    private func firstMatch(_ value: String, pattern: String) -> String? {
        guard let regex = try? NSRegularExpression(
            pattern: pattern,
            options: [.caseInsensitive, .dotMatchesLineSeparators]
        ) else { return nil }
        let range = NSRange(value.startIndex..., in: value)
        guard let match = regex.firstMatch(in: value, range: range) else { return nil }
        if match.numberOfRanges > 1,
           let capture = Range(match.range(at: 1), in: value) {
            return cleanHTML(String(value[capture]))
        }
        return nil
    }

    private func decodeEntities(_ value: String) -> String {
        value
            .replacingOccurrences(of: "&nbsp;", with: " ")
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: "&quot;", with: "\"")
            .replacingOccurrences(of: "&#39;", with: "'")
    }

    private func text(_ data: Data) -> String {
        String(data: data, encoding: .utf8) ??
            String(data: data, encoding: .isoLatin1) ??
            ""
    }

    private func epochDate(_ value: Any?) -> Date? {
        guard let raw = value as? NSNumber else { return nil }
        let seconds = raw.doubleValue > 10_000_000_000 ? raw.doubleValue / 1000 : raw.doubleValue
        guard seconds > 0 else { return nil }
        return Date(timeIntervalSince1970: seconds)
    }

    private func string(_ value: Any?) -> String {
        guard let value, !(value is NSNull) else { return "" }
        return String(describing: value).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func int(_ value: Any?) -> Int {
        if let number = value as? NSNumber { return number.intValue }
        return Int(string(value)) ?? 0
    }

    private func firstNonEmpty(_ values: String...) -> String {
        values.first { !$0.isEmpty } ?? ""
    }
}
