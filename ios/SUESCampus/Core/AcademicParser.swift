import Foundation

struct AcademicSyncResult {
    var semester: String
    var semesterStart: Date
    var currentWeek: Int
    var courses: [CourseEntry]
    var exams: [ExamEntry]
    var scores: [ScoreEntry]
    var semesterIds: [String] = []
    var studentInternalId: String = ""
    var semesterId: String = ""
    var history: [AcademicTermSnapshot] = []
    /// 教务 print-data 里的学生信息（与 Android `StudentProfile` 字段一致）。
    var student: StudentProfile?
    /// 课程详情（key = 课程代码或课程名），与 Android `CourseCatalogEntry` 字段一致。
    var courseDetails: [String: CourseDetail] = [:]
    /// 本次解析的结构化/文本来源与丢弃行计数，用于真机核对漏课。
    var diagnostics: String = ""
}

enum AcademicParserError: LocalizedError {
    case invalidData
    case empty

    var errorDescription: String? {
        switch self {
        case .invalidData: L10n.text("教务返回的数据格式无法识别")
        case .empty: L10n.text("教务页面未返回课程或考试数据")
        }
    }
}

enum AcademicParser {
    static func parseCourses(base64: String) throws -> AcademicSyncResult {
        guard let data = Data(base64Encoded: base64),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw AcademicParserError.invalidData
        }
        let lessons = root["lessons"] as? [[String: Any]] ?? []
        let semester = string(root["semester"])
        let startText = string(root["startDate"])
        // 解析不到开学日时用“不可信”的下限值（AppSnapshot.semesterStartFloor），
        // 而不是伪造“一周前”——伪锚点会让周次计算稳定错一周。
        let date = parseStartDate(startText) ?? AppSnapshot.semesterStartFloor
        let currentWeek = int(root["currentWeek"])
        let semesterIds = (root["semesterIds"] as? [String]) ?? []
        let studentInternalId = string(root["studentInternalId"])
        let semesterId = string(root["termId"])
        let student = (root["student"] as? [String: Any]).map { value in
            StudentProfile(
                name: string(value["name"]),
                studentNo: string(value["code"]),
                grade: string(value["grade"]),
                department: string(value["department"]),
                major: string(value["major"]),
                adminClass: string(value["adminclass"])
            )
        }
        let details = parseCourseDetails(root)
        let activityCourses = parseActivities(root["activities"] as? [[String: Any]] ?? [])
        var textCourses: [CourseEntry] = []
        var textLineCount = 0
        var droppedSamples: [String] = []

        for lesson in lessons {
            let courseObject = lesson["course"] as? [String: Any] ?? [:]
            let courseName = string(courseObject["nameZh"]).trimmingCharacters(in: .whitespacesAndNewlines)
            guard !courseName.isEmpty else { continue }
            let courseCode = string(courseObject["code"])
                .trimmingCharacters(in: .whitespacesAndNewlines)
            let teacher = string(lesson["teacherAssignmentString"])
            let schedule = (lesson["scheduleText"] as? [String: Any])?["dateTimePlacePersonText"] as? [String: Any]
            let text = string(schedule?["text"])
            for line in scheduleLines(text) {
                textLineCount += 1
                if let entry = parseCourseLine(
                    line,
                    course: courseName,
                    courseCode: courseCode,
                    teacher: teacher,
                    semester: semester
                ) {
                    textCourses.append(entry)
                } else if droppedSamples.count < 5 {
                    droppedSamples.append(String(line.prefix(60)))
                }
            }
        }

        let droppedCount = max(0, textLineCount - textCourses.count)
        let diagnostics = activityCourses.isEmpty
            ? L10n.format("文本解析 %lld 行：成功 %lld，丢弃 %lld", textLineCount, textCourses.count, droppedCount)
            : L10n.format("结构化 %lld 条", activityCourses.count)
        if !droppedSamples.isEmpty {
            NSLog("[Academic] 未识别课表行：%@", droppedSamples.joined(separator: " || "))
        }

        let courses = (activityCourses.isEmpty ? uniqueCourses(textCourses) : activityCourses).map { entry in
            // 课程详情来自 print-data；缺失时保持「未提供」。
            guard let detail = details[entry.courseCode ?? ""] ?? details[entry.name] else {
                return entry
            }
            var merged = entry
            merged.courseType = detail.courseType
            merged.examMode = detail.examMode
            merged.openDepartment = detail.openDepartment
            merged.teachingFormat = detail.teachingFormat
            merged.credit = detail.credit
            merged.totalHours = detail.totalHours
            return merged
        }
        guard !courses.isEmpty else { throw AcademicParserError.empty }
        return AcademicSyncResult(
            semester: semester,
            semesterStart: date,
            currentWeek: currentWeek,
            courses: courses,
            exams: [],
            scores: [],
            semesterIds: semesterIds,
            studentInternalId: studentInternalId,
            semesterId: semesterId,
            history: [],
            student: student,
            diagnostics: diagnostics
        )
    }

    /// 解析历史学期脚本的返回：每个学期一段 `print-data` 原始 JSON。
    static func parseHistory(base64: String) throws -> [AcademicTermSnapshot] {
        guard let data = Data(base64Encoded: base64),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let rawTerms = root["terms"] as? [[String: Any]] else {
            throw AcademicParserError.invalidData
        }
        var snapshots: [AcademicTermSnapshot] = []
        for raw in rawTerms {
            let termId = string(raw["id"])
            guard !termId.isEmpty else { continue }
            let name = string(raw["name"])
            let start = parseStartDate(string(raw["startDate"])) ?? Date()
            let printData = raw["printData"] as? [String: Any] ?? [:]
            let courses = parsePrintDataCourses(printData)
            guard !courses.isEmpty else { continue }
            snapshots.append(
                AcademicTermSnapshot(
                    id: termId,
                    name: name.isEmpty ? termId : name,
                    startDate: start,
                    courses: courses,
                    exams: []
                )
            )
        }
        return snapshots
    }

    /// `print-data` 的 activities 是结构化数据，不依赖 scheduleText 文本解析，
    /// 历史学期的课程用它比逐行解析更稳（参考 MySUES 的 parseCourseData）。
    static func parsePrintDataCourses(_ root: [String: Any]) -> [CourseEntry] {
        let vms = root["studentTableVms"] as? [[String: Any]] ?? []
        var courses: [CourseEntry] = []
        for vm in vms {
            let activities = vm["activities"] as? [[String: Any]] ?? []
            courses.append(contentsOf: parseActivityRows(activities))
        }
        return uniqueCourses(courses)
    }

    /// 教务 `activities` 是结构化数据（weekIndexes/weekday/startUnit），不依赖文本行，
    /// 因此比 `scheduleText` 文本解析更稳；当前学期也优先走这里。
    static func parseActivities(_ activities: [[String: Any]]) -> [CourseEntry] {
        uniqueCourses(parseActivityRows(activities))
    }

    private static func parseActivityRows(_ activities: [[String: Any]]) -> [CourseEntry] {
        var courses: [CourseEntry] = []
        for activity in activities {
                let name = string(activity["courseName"])
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                guard !name.isEmpty else { continue }
                let weekday = int(activity["weekday"])
                guard (1...7).contains(weekday) else { continue }
                let startUnit = max(1, int(activity["startUnit"]))
                let endUnit = max(startUnit, int(activity["endUnit"]))
                let weekIndexes = (activity["weekIndexes"] as? [Any] ?? [])
                    .compactMap { Int(string($0)) }
                    .sorted()
                guard !weekIndexes.isEmpty else { continue }
                let teacher = (activity["teachers"] as? [Any] ?? [])
                    .map { string($0).trimmingCharacters(in: .whitespaces) }
                    .filter { !$0.isEmpty }
                    .joined(separator: "、")
                let room = string(activity["room"])
                let course = activity["course"] as? [String: Any]
                let code = string(course?["code"])
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                let time = classTime(periods: "\(startUnit)-\(endUnit)节", room: room)
                let periodInfo = activity["periodInfo"] as? [String: Any] ?? [:]
                let courseType = string(course?["courseType"]).trimmingCharacters(in: .whitespaces)
                let examMode = string(course?["defaultExamMode"]).trimmingCharacters(in: .whitespaces)
                let openDepartment = string(course?["defaultOpenDepart"]).trimmingCharacters(in: .whitespaces)
                let lessonType = string(course?["lessonType"]).trimmingCharacters(in: .whitespaces)
                courses.append(
                    CourseEntry(
                        name: name,
                        teacher: teacher,
                        room: room,
                        weekday: weekday,
                        startPeriod: startUnit,
                        endPeriod: endUnit,
                        weeks: weeksText(weekIndexes),
                        startTime: time.0,
                        endTime: time.1,
                        courseCode: code.isEmpty ? nil : code,
                        courseType: courseType.isEmpty ? nil : courseType,
                        examMode: examMode.isEmpty ? nil : examMode,
                        openDepartment: openDepartment.isEmpty ? nil : openDepartment,
                        teachingFormat: lessonType.isEmpty ? nil : lessonType,
                        credit: course?["credits"] == nil ? nil : number(course?["credits"]),
                        totalHours: periodInfo["total"] == nil ? nil : number(periodInfo["total"])
                    )
                )
            }
        return courses
    }

    /// 把 weekIndexes 折成 `1-16周` / `1-15单周` 这类文本；
    /// 不连续也不等差的周次退化为逗号列表，避免被 `occurs(inWeek:)` 误读成整段。
    private static func parseCourseDetails(_ root: [String: Any]) -> [String: CourseDetail] {
        guard let raw = root["courseDetails"] as? [String: Any] else { return [:] }
        var result: [String: CourseDetail] = [:]
        for (key, value) in raw {
            guard let dict = value as? [String: Any] else { continue }
            let courseType = string(dict["courseType"]).trimmingCharacters(in: .whitespaces)
            let examMode = string(dict["examMode"]).trimmingCharacters(in: .whitespaces)
            let openDepartment = string(dict["openDepartment"]).trimmingCharacters(in: .whitespaces)
            let teachingFormat = string(dict["teachingFormat"]).trimmingCharacters(in: .whitespaces)
            result[key] = CourseDetail(
                name: string(dict["name"]),
                code: string(dict["code"]),
                courseType: courseType.isEmpty ? nil : courseType,
                examMode: examMode.isEmpty ? nil : examMode,
                openDepartment: openDepartment.isEmpty ? nil : openDepartment,
                teachingFormat: teachingFormat.isEmpty ? nil : teachingFormat,
                credit: dict["credit"] == nil ? nil : number(dict["credit"]),
                totalHours: dict["totalHours"] == nil ? nil : number(dict["totalHours"])
            )
        }
        return result
    }

    private static func weeksText(_ values: [Int]) -> String {
        let weeks = Array(Set(values)).sorted()
        guard let first = weeks.first, let last = weeks.last else { return "" }
        if weeks.count == 1 { return "\(first)周" }

        let step = weeks[1] - first
        let uniform = zip(weeks, weeks.dropFirst()).allSatisfy { $1 - $0 == step }
        if uniform, step == 1 { return "\(first)-\(last)周" }
        if uniform, step == 2 {
            if weeks.allSatisfy({ $0 % 2 == 1 }) { return "\(first)-\(last)单周" }
            if weeks.allSatisfy({ $0 % 2 == 0 }) { return "\(first)-\(last)双周" }
        }

        var parts: [String] = []
        var runStart = first
        var previous = first
        for value in weeks.dropFirst() {
            if value == previous + 1 {
                previous = value
                continue
            }
            parts.append(runStart == previous ? "\(runStart)" : "\(runStart)-\(previous)")
            runStart = value
            previous = value
        }
        parts.append(runStart == previous ? "\(runStart)" : "\(runStart)-\(previous)")
        return parts.joined(separator: ",") + "周"
    }

    static func parseScores(base64: String) throws -> [ScoreEntry] {
        guard let data = Data(base64Encoded: base64),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw AcademicParserError.invalidData
        }
        var rows: [[String: Any]] = []
        var scores: [ScoreEntry] = []
        // 与 Android `AcademicParser.parseScores` 对齐：先按学期上下文解析
        // Android `{semesterId: response}` 根结构，以及 iOS 抓取脚本的
        // `{student, scores: {semesterId: response}}` 包装结构。
        // 响应内 `id2semesters[semesterId].nameZh` 作为学期名回退，
        // 找不到时用请求的 semesterId；行内 `semesterName` 优先。
        let scopedMap: [String: Any]?
        if let wrapped = root["scores"] as? [String: Any] {
            scopedMap = wrapped
        } else if root["scores"] == nil {
            scopedMap = root
        } else {
            scopedMap = nil
        }
        let usedScoped = parseScopedScores(scopedMap, into: &scores)
        if !usedScoped {
            collectGradeRows(root, into: &rows)
            for row in rows {
                appendScore(row, fallbackSemester: firstNonEmpty(
                    string(row["semesterName"]),
                    string(row["semester"]),
                    L10n.text("当前学期")
                ), into: &scores)
            }
        }
        var seen = Set<String>()
        return scores
            .filter {
                seen.insert("\($0.course)|\($0.semester)|\($0.grade)|\($0.credit)").inserted
            }
            .sorted {
                $0.semester == $1.semester
                    ? $0.course < $1.course
                    : $0.semester > $1.semester
            }
    }

    /// 解析 Android/iOS 共同的按学期成绩响应；返回是否识别到该结构。
    private static func parseScopedScores(_ map: [String: Any]?, into scores: inout [ScoreEntry]) -> Bool {
        guard let map else { return false }
        var recognized = false
        let keys = map.keys.sorted()
        for semesterId in keys {
            guard let response = map[semesterId] as? [String: Any],
                  let gradesMap = response["semesterId2studentGrades"] as? [String: Any] else {
                continue
            }
            recognized = true
            let semesterMap = response["id2semesters"] as? [String: Any]
            let mappedName = string((semesterMap?[semesterId] as? [String: Any])?["nameZh"])
            let semesterName = mappedName.isEmpty ? semesterId : mappedName
            let gradeList: [Any]
            if let direct = gradesMap[semesterId] as? [Any] {
                gradeList = direct
            } else if let firstKey = gradesMap.keys.sorted().first(where: {
                gradesMap[$0] is [Any]
            }), let first = gradesMap[firstKey] as? [Any] {
                gradeList = first
            } else {
                continue
            }
            for item in gradeList {
                guard let row = item as? [String: Any] else { continue }
                appendScore(
                    row,
                    fallbackSemester: firstNonEmpty(string(row["semesterName"]), semesterName),
                    into: &scores
                )
            }
        }
        return recognized
    }

    private static func appendScore(
        _ row: [String: Any],
        fallbackSemester: String,
        into scores: inout [ScoreEntry]
    ) {
        let course = string(row["courseName"]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !course.isEmpty else { return }
        let grade = cleanHTML(string(row["gaGrade"]))
        scores.append(ScoreEntry(
            course: course,
            credit: number(row["credits"]),
            gradePoint: number(row["gp"]),
            grade: grade,
            semester: fallbackSemester,
            // 与 Android 一致：只有“评教”占位成绩不算已出分；空成绩视为可参与统计。
            evaluated: !grade.contains("评教")
        ))
    }

    static func parseExams(html: String) throws -> [ExamEntry] {
        let rowRegex = try NSRegularExpression(
            pattern: #"<tr\b[^>]*data-finished="(true|false)"[^>]*>(.*?)</tr>"#,
            options: [.caseInsensitive, .dotMatchesLineSeparators]
        )
        let cellRegex = try NSRegularExpression(
            pattern: #"<td\b[^>]*>(.*?)</td>"#,
            options: [.caseInsensitive, .dotMatchesLineSeparators]
        )
        let range = NSRange(html.startIndex..., in: html)
        var exams: [ExamEntry] = []
        for match in rowRegex.matches(in: html, range: range) {
            guard let bodyRange = Range(match.range(at: 2), in: html) else { continue }
            let body = String(html[bodyRange])
            let bodyNSRange = NSRange(body.startIndex..., in: body)
            let cells = cellRegex.matches(in: body, range: bodyNSRange).compactMap { cell -> String? in
                guard let cellRange = Range(cell.range(at: 1), in: body) else { return nil }
                return cleanHTML(String(body[cellRange]))
            }
            guard cells.count >= 2 else { continue }
            let date = parseExamDate(cells.joined(separator: " "))
            guard let date else { continue }
            let type = cells.first { ["考试", "考查", "闭卷", "开卷", "机考", "口试"].contains(where: $0.contains) } ?? L10n.text("考试")
            let location = cells.first {
                $0.contains("教学楼") || $0.contains("教室") || $0.contains("校区") ||
                    $0.range(of: #"[A-Za-z]\d{3,}"#, options: .regularExpression) != nil
            } ?? ""
            let course = cells.first {
                $0 != type && $0 != location && !containsDate($0) && !$0.isEmpty && $0.count > 1
            } ?? L10n.text("考试")
            exams.append(ExamEntry(course: course, type: type, startAt: date, location: location))
        }
        return uniqueExams(exams)
    }

    private static func parseCourseLine(
        _ raw: String,
        course: String,
        courseCode: String,
        teacher: String,
        semester: String
    ) -> CourseEntry? {
        let line = raw.replacingOccurrences(of: "&nbsp;", with: " ")
        guard let weekdayRange = line.range(
            of: #"星期[一二三四五六日天]"#,
            options: .regularExpression
        ) else { return nil }
        let weekdayText = String(line[weekdayRange])
        guard let periodRange = line.range(
            of: #"第?\s*\d{1,2}\s*(?:[~～\-至]\s*\d{1,2})?\s*节"#,
            options: .regularExpression
        ) else { return nil }
        let periodText = String(line[periodRange])
        let numbers = regexNumbers(periodText)
        guard let startPeriod = numbers.first else { return nil }
        let endPeriod = numbers.dropFirst().first ?? startPeriod
        let weeks = String(line[..<weekdayRange.lowerBound]).trimmingCharacters(in: .whitespaces)
        let remaining = String(line[periodRange.upperBound...])
            .split(whereSeparator: { $0.isWhitespace })
            .map(String.init)
            .filter { !$0.hasSuffix("校区") }
        let teacherNames = teacher
            .split(whereSeparator: { $0 == "," || $0 == "，" })
            .map { $0.trimmingCharacters(in: .whitespaces) }
        let scheduledTeacher = remaining.last.flatMap { value in
            teacherNames.contains(value) ? value : nil
        } ?? teacher
        let room = remaining
            .filter { $0 != scheduledTeacher }
            .joined(separator: " ")
        let time = classTime(periods: periodText, room: room)
        return CourseEntry(
            name: course,
            teacher: scheduledTeacher,
            room: room,
            weekday: weekdayNumber(weekdayText),
            startPeriod: startPeriod,
            endPeriod: endPeriod,
            weeks: weeks,
            startTime: time.0,
            endTime: time.1,
            courseCode: courseCode.isEmpty ? nil : courseCode
        )
    }

    private static func classTime(periods: String, room: String) -> (String, String) {
        let values = regexNumbers(periods)
        let start = values.first ?? 1
        let category = roomCategory(room)
        switch start {
        case 1, 2: return ("08:15", "09:35")
        case 3: return ("10:15", category == .d ? "11:35" : "11:15")
        case 4: return (category == .d ? "11:40" : "11:20", category == .d ? "12:20" : "12:00")
        case 5: return (category == .d ? "11:40" : "11:20", category == .d ? "12:20" : "12:00")
        case 6, 7: return ("13:20", "14:40")
        case 8, 9: return ("15:00", "16:20")
        case 10, 11: return ("16:35", "17:55")
        case 12, 13: return ("18:10", "19:30")
        case 14: return ("19:35", "20:15")
        case 15: return ("20:20", "21:00")
        default: return ("", "")
        }
    }

    private static func roomCategory(_ room: String) -> RoomCategory {
        let value = room.uppercased()
        if value.contains("J303") || value.range(of: #"(?:^|[^0-9])(?:D|E)(?:[0-9]|楼|座|$)"#, options: .regularExpression) != nil {
            return .d
        }
        if value.contains("J301") ||
            value.range(of: #"(?:^|[^0-9])(?:A|F)(?:[0-9]|楼|座|$)"#, options: .regularExpression) != nil {
            return .a
        }
        return .b
    }

    private enum RoomCategory {
        case a
        case b
        case d
    }

    private static func weekdayNumber(_ value: String) -> Int {
        switch value {
        case "星期一": 1
        case "星期二": 2
        case "星期三": 3
        case "星期四": 4
        case "星期五": 5
        case "星期六": 6
        default: 7
        }
    }

    private static func scheduleLines(_ value: String) -> [String] {
        value
            .replacingOccurrences(of: #"<[^>]+>"#, with: "\n", options: .regularExpression)
            .components(separatedBy: CharacterSet(charactersIn: "\n;；"))
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
    }

    private static func uniqueCourses(_ courses: [CourseEntry]) -> [CourseEntry] {
        var seen = Set<String>()
        return courses.filter { course in
            let key = [
                course.courseCode ?? "",
                course.name,
                course.weeks,
                "\(course.weekday)",
                "\(course.startPeriod)",
                "\(course.endPeriod)",
                course.teacher,
                course.startTime,
                course.room,
            ].joined(separator: "|")
            return seen.insert(key).inserted
        }
    }

    private static func uniqueExams(_ exams: [ExamEntry]) -> [ExamEntry] {
        var seen = Set<String>()
        return exams.filter { exam in
            let key = "\(exam.course)|\(exam.startAt.timeIntervalSince1970)|\(exam.location)"
            return seen.insert(key).inserted
        }
    }

    private static func parseStartDate(_ value: String) -> Date? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.date(from: value.prefix(10).description)
    }

    private static func parseExamDate(_ value: String) -> Date? {
        let datePattern = #"\d{4}[-/年]\d{1,2}[-/月]\d{1,2}"#
        guard let dateRange = value.range(of: datePattern, options: .regularExpression) else { return nil }
        let dateText = String(value[dateRange])
            .replacingOccurrences(of: "年", with: "-")
            .replacingOccurrences(of: "月", with: "-")
            .replacingOccurrences(of: "日", with: "")
            .replacingOccurrences(of: "/", with: "-")
        let timeRange = value.range(of: #"\d{1,2}:\d{2}"#, options: .regularExpression)
        let timeText = timeRange.map { String(value[$0]) } ?? "00:00"
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-M-d H:mm"
        return formatter.date(from: "\(dateText) \(timeText)")
    }

    private static func containsDate(_ value: String) -> Bool {
        value.range(of: #"\d{4}[-/年]\d{1,2}[-/月]\d{1,2}"#, options: .regularExpression) != nil
    }

    private static func cleanHTML(_ value: String) -> String {
        value
            .replacingOccurrences(of: #"<[^>]+>"#, with: " ", options: .regularExpression)
            .replacingOccurrences(of: "&nbsp;", with: " ")
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func regexNumbers(_ value: String) -> [Int] {
        guard let regex = try? NSRegularExpression(pattern: #"\d{1,2}"#) else { return [] }
        let range = NSRange(value.startIndex..., in: value)
        return regex.matches(in: value, range: range).compactMap { match in
            guard let range = Range(match.range, in: value) else { return nil }
            return Int(value[range])
        }
    }

    private static func string(_ value: Any?) -> String {
        guard let value, !(value is NSNull) else { return "" }
        return String(describing: value)
    }

    private static func int(_ value: Any?) -> Int {
        if let number = value as? NSNumber { return number.intValue }
        return Int(string(value)) ?? 0
    }

    private static func number(_ value: Any?) -> Double {
        if let number = value as? NSNumber { return number.doubleValue }
        return Double(string(value)) ?? 0
    }

    private static func firstNonEmpty(_ values: String...) -> String {
        values.first { !$0.isEmpty } ?? ""
    }

    private static func collectGradeRows(_ value: Any, into result: inout [[String: Any]]) {
        if let dictionary = value as? [String: Any] {
            if dictionary["courseName"] != nil &&
                (dictionary["gaGrade"] != nil || dictionary["gp"] != nil) {
                result.append(dictionary)
            }
            dictionary.values.forEach { collectGradeRows($0, into: &result) }
        } else if let array = value as? [Any] {
            array.forEach { collectGradeRows($0, into: &result) }
        }
    }
}
