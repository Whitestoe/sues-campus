import Foundation

enum AppPage: String, CaseIterable, Identifiable {
    case home
    case campusCard
    case schedule
    case exams
    case grades
    case learning
    case ujing
    case quickLinks
    case toolbox
    case account

    var id: String { rawValue }

    var title: String {
        switch self {
        case .home: "首页"
        case .campusCard: "校园卡"
        case .schedule: "课表"
        case .grades: "成绩"
        case .exams: "考试"
        case .learning: "学习通"
        case .ujing: "U净"
        case .quickLinks: "便捷入口"
        case .toolbox: "工具箱"
        case .account: "账户"
        }
    }

    var icon: String {
        switch self {
        case .home: "house.fill"
        case .schedule: "calendar"
        case .grades: "chart.bar.fill"
        case .exams: "doc.text.fill"
        case .learning: "graduationcap.fill"
        case .quickLinks: "square.grid.2x2.fill"
        case .ujing: "washer.fill"
        case .campusCard: "creditcard.fill"
        case .toolbox: "wrench.and.screwdriver.fill"
        case .account: "person.crop.circle.fill"
        }
    }
}

enum HomeWidgetSpan: String, Codable {
    case compact
    case wide
}

enum HomeWidgetKind: String, Codable, CaseIterable, Identifiable {
    case nextClassCompact
    case nextClassWide
    case campusCardCompact
    case campusCardWide
    case learningCompact
    case learningWide
    case examCompact
    case examWide
    case gradesCompact
    case gradesWide
    case ujingCompact
    case ujingWide

    var id: String { rawValue }

    var span: HomeWidgetSpan {
        rawValue.hasSuffix("Wide") ? .wide : .compact
    }

    var title: String {
        switch self {
        case .nextClassCompact, .nextClassWide: "下一节课"
        case .campusCardCompact, .campusCardWide: "校园卡"
        case .learningCompact, .learningWide: "学习通"
        case .examCompact, .examWide: "考试安排"
        case .gradesCompact, .gradesWide: "成绩"
        case .ujingCompact, .ujingWide: "U净"
        }
    }
}

struct CourseEntry: Identifiable, Codable, Hashable {
    var id = UUID()
    var name: String
    var teacher: String
    var room: String
    var weekday: Int
    var startPeriod: Int
    var endPeriod: Int
    var weeks: String
    var startTime: String
    var endTime: String
    var courseCode: String? = nil
    /// 教务课程详情字段（与 Android `CourseCatalogEntry` / 课程详情页一致），缺失时为 nil。
    var courseType: String? = nil
    var examMode: String? = nil
    var openDepartment: String? = nil
    var teachingFormat: String? = nil
    var credit: Double? = nil
    var totalHours: Double? = nil

    func occurs(inWeek week: Int) -> Bool {
        let normalized = weeks.replacingOccurrences(of: " ", with: "")
        guard !normalized.isEmpty, week > 0 else { return normalized.isEmpty }
        if normalized.contains("单") && week.isMultiple(of: 2) { return false }
        if normalized.contains("双") && !week.isMultiple(of: 2) { return false }

        let pattern = #"(\d{1,2})(?:-(\d{1,2}))?"#
        guard let regex = try? NSRegularExpression(pattern: pattern) else { return true }
        let range = NSRange(normalized.startIndex..., in: normalized)
        return regex.matches(in: normalized, range: range).contains { match in
            guard let startRange = Range(match.range(at: 1), in: normalized) else { return false }
            let start = Int(normalized[startRange]) ?? -1
            if match.range(at: 2).location == NSNotFound { return start == week }
            guard let endRange = Range(match.range(at: 2), in: normalized) else { return false }
            let end = Int(normalized[endRange]) ?? start
            return (start...max(start, end)).contains(week)
        }
    }
}

struct ExamEntry: Identifiable, Codable, Hashable {
    var id = UUID()
    var course: String
    var type: String
    var startAt: Date
    var location: String
}

struct ScoreEntry: Identifiable, Codable, Hashable {
    var id = UUID()
    var course: String
    var credit: Double
    var gradePoint: Double
    var grade: String
    var semester: String
    var evaluated: Bool
}

enum LearningKind: String, Codable, CaseIterable {
    case homework = "作业"
    case exam = "考试"
    case signIn = "签到"
}

struct LearningTask: Identifiable, Codable, Hashable {
    var id = UUID()
    var kind: LearningKind
    var title: String
    var course: String
    var status: String
    var dueAt: Date?
    var active: Bool
}

enum LaundryKind: String, Codable, CaseIterable {
    case wash = "洗衣"
    case dry = "烘干"
    case water = "饮水"
}

struct LaundryRecord: Identifiable, Codable, Hashable {
    var id = UUID()
    var kind: LaundryKind
    var title: String
    var location: String
    var createdAt: Date
    var amount: Double?
}

struct LaundryOrder: Codable, Hashable {
    var orderId: String
    var status: Int
    var remainSeconds: Int
    var workMinutes: Int
    var deviceNo: String
    var storeName: String
    var deviceTypeName: String
    var fetchedAt: Date

    var running: Bool {
        status == 40
    }

    var kind: LaundryKind {
        let value = deviceTypeName
        if value.contains("烘干") || value.contains("干衣") { return .dry }
        if value.contains("饮水") || value.contains("开水") { return .water }
        return .wash
    }

    var estimatedEnd: Date {
        fetchedAt.addingTimeInterval(TimeInterval(max(0, remainSeconds)))
    }
}

struct CampusCardSnapshot: Codable, Hashable {
    var balance: Double
    /// 与 Android `CampusCard.cardNumber` 一致，来自完美校园 XYK_BASE_INFO 的 outid/cardNo。
    var cardNumber: String?
    var transactions: [CardTransaction]
    var fetchedAt: Date
    var needsLogin: Bool
}

struct CardTransaction: Identifiable, Codable, Hashable {
    var id = UUID()
    var time: String
    var place: String
    var amount: Double?
    var category: String
    var isExpense: Bool
}

/// 与 Android `CourseCatalogEntry` 对齐的课程详情，来自 print-data 的 activities/lessonSearchVms。
struct CourseDetail: Codable, Hashable {
    var name: String
    var code: String
    var courseType: String?
    var examMode: String?
    var openDepartment: String?
    var teachingFormat: String?
    var credit: Double?
    var totalHours: Double?
}

/// 与 Android `model/StudentProfile.kt` 一致：来自教务 print-data 的 `studentTableVms[0]`。
struct StudentProfile: Codable, Hashable {
    var name: String
    var studentNo: String
    var grade: String
    var department: String
    var major: String
    var adminClass: String
}

struct AppSnapshot: Codable {
    var semester: String
    var semesterStart: Date
    /// 教务接口返回的当前教学周；学期开始日解析失败时用它兜底。
    var serverCurrentWeek: Int?
    /// 教务返回的学生信息（姓名/学号/年级/院系/专业/班级）。
    var student: StudentProfile?
    var courses: [CourseEntry]
    var exams: [ExamEntry]
    var scores: [ScoreEntry]
    var learning: [LearningTask]
    var laundry: [LaundryRecord]
    var runningLaundry: LaundryOrder?
    var card: CampusCardSnapshot

    /// 早于 2020 年的学期开始日视为占位值：首次启动或教务解析失败时不能按日期推算周次。
    static let semesterStartFloor = Date(timeIntervalSince1970: 1_577_836_800)

    var hasReliableSemesterStart: Bool {
        semesterStart > Self.semesterStartFloor
    }

    /// 学期开始日不可用时，用「本周一 −（服务端周次−1）周」反推锚点，
    /// 保证本周课程与「下一节课」仍能命中；两者都缺时返回 distantPast。
    var effectiveSemesterStart: Date {
        if hasReliableSemesterStart { return semesterStart }
        guard let serverCurrentWeek, serverCurrentWeek > 0 else { return .distantPast }
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let weekday = calendar.component(.weekday, from: today)
        let monday = calendar.date(byAdding: .day, value: weekday == 1 ? -6 : 2 - weekday, to: today) ?? today
        return calendar.date(byAdding: .weekOfYear, value: -(serverCurrentWeek - 1), to: monday) ?? monday
    }

    /// 周次未知时返回 0，由界面展示「周次未确定」而不是错误的第 1 周。
    var currentWeek: Int {
        if !hasReliableSemesterStart, let serverCurrentWeek, serverCurrentWeek > 0 {
            return serverCurrentWeek
        }
        guard effectiveSemesterStart > Self.semesterStartFloor else { return 0 }
        let days = Calendar.current.dateComponents(
            [.day],
            from: Calendar.current.startOfDay(for: effectiveSemesterStart),
            to: Calendar.current.startOfDay(for: Date())
        ).day ?? 0
        return max(1, days / 7 + 1)
    }

    static let empty = AppSnapshot(
        semester: "",
        semesterStart: Date(),
        serverCurrentWeek: nil,
        student: nil,
        courses: [],
        exams: [],
        scores: [],
        learning: [],
        laundry: [],
        runningLaundry: nil,
        card: CampusCardSnapshot(
            balance: 0,
            cardNumber: nil,
            transactions: [],
            fetchedAt: .distantPast,
            needsLogin: true
        )
    )

    static var demo: AppSnapshot {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let weekday = calendar.component(.weekday, from: today)
        let mondayOffset = weekday == 1 ? -6 : 2 - weekday
        let monday = calendar.date(byAdding: .day, value: mondayOffset, to: today) ?? today
        let semesterStart = calendar.date(byAdding: .weekOfYear, value: -9, to: monday) ?? monday
        let nextExam = calendar.date(byAdding: .day, value: 4, to: today) ?? today

        return AppSnapshot(
            semester: "2026-2027学年第1学期",
            semesterStart: semesterStart,
            serverCurrentWeek: nil,
            student: StudentProfile(
                name: "杨同学",
                studentNo: "2023012345",
                grade: "2023级",
                department: "计算机学院",
                major: "软件工程",
                adminClass: "软件2301"
            ),
            courses: [
                CourseEntry(
                    name: "高等数学A",
                    teacher: "李老师",
                    room: "B203",
                    weekday: 1,
                    startPeriod: 1,
                    endPeriod: 2,
                    weeks: "1-16周",
                    startTime: "08:15",
                    endTime: "09:35"
                ),
                CourseEntry(
                    name: "大学物理",
                    teacher: "王老师",
                    room: "F102",
                    weekday: 2,
                    startPeriod: 3,
                    endPeriod: 4,
                    weeks: "1-16周",
                    startTime: "09:55",
                    endTime: "11:15"
                ),
                CourseEntry(
                    name: "Java程序设计",
                    teacher: "陈老师",
                    room: "J303",
                    weekday: 3,
                    startPeriod: 6,
                    endPeriod: 7,
                    weeks: "1-15周",
                    startTime: "13:20",
                    endTime: "14:40"
                ),
                CourseEntry(
                    name: "大学英语",
                    teacher: "赵老师",
                    room: "C302",
                    weekday: 4,
                    startPeriod: 3,
                    endPeriod: 4,
                    weeks: "1-16周",
                    startTime: "09:55",
                    endTime: "11:15"
                ),
                CourseEntry(
                    name: "体育",
                    teacher: "周老师",
                    room: "东操场",
                    weekday: 5,
                    startPeriod: 8,
                    endPeriod: 9,
                    weeks: "1-16周",
                    startTime: "15:00",
                    endTime: "16:20"
                )
            ],
            exams: [
                ExamEntry(
                    course: "高等数学A",
                    type: "期末考试",
                    startAt: calendar.date(bySettingHour: 9, minute: 0, second: 0, of: nextExam) ?? nextExam,
                    location: "F102"
                ),
                ExamEntry(
                    course: "大学物理",
                    type: "期末考试",
                    startAt: calendar.date(byAdding: .day, value: 10, to: today) ?? today,
                    location: "B203"
                )
            ],
            scores: [
                ScoreEntry(course: "高等数学A", credit: 4, gradePoint: 4.0, grade: "96", semester: "2026-2027学年第1学期", evaluated: true),
                ScoreEntry(course: "大学物理", credit: 3, gradePoint: 3.7, grade: "87", semester: "2026-2027学年第1学期", evaluated: true),
                ScoreEntry(course: "Java程序设计", credit: 3, gradePoint: 3.8, grade: "89", semester: "2026-2027学年第1学期", evaluated: true)
            ],
            learning: [
                LearningTask(
                    kind: .homework,
                    title: "第三章习题",
                    course: "高等数学A",
                    status: "未提交",
                    dueAt: calendar.date(byAdding: .hour, value: 8, to: Date()),
                    active: true
                ),
                LearningTask(
                    kind: .signIn,
                    title: "课堂签到",
                    course: "大学物理",
                    status: "进行中",
                    dueAt: calendar.date(byAdding: .minute, value: 35, to: Date()),
                    active: true
                )
            ],
            laundry: [
                LaundryRecord(
                    kind: .wash,
                    title: "滚筒洗衣机",
                    location: "学生公寓洗衣房",
                    createdAt: calendar.date(byAdding: .day, value: -1, to: Date()) ?? Date(),
                    amount: 3.5
                ),
                LaundryRecord(
                    kind: .water,
                    title: "饮水机",
                    location: "教学楼",
                    createdAt: calendar.date(byAdding: .day, value: -2, to: Date()) ?? Date(),
                    amount: 0.3
                )
            ],
            runningLaundry: nil,
            card: CampusCardSnapshot(
                balance: 128.50,
                cardNumber: "6234567890123456",
                transactions: [
                    CardTransaction(
                        time: "今天 11:32",
                        place: "第二食堂",
                        amount: -15.5,
                        category: "饮食",
                        isExpense: true
                    ),
                    CardTransaction(
                        time: "昨天 18:20",
                        place: "校园卡充值",
                        amount: 50,
                        category: "充值",
                        isExpense: false
                    )
                ],
                fetchedAt: Date(),
                needsLogin: false
            )
        )
    }
}

extension AppSnapshot {
    var evaluatedScores: [ScoreEntry] {
        scores.filter(\.evaluated)
    }

    var gpa: Double {
        let credits = evaluatedScores.reduce(0) { $0 + $1.credit }
        guard credits > 0 else { return 0 }
        return evaluatedScores.reduce(0) { $0 + $1.credit * $1.gradePoint } / credits
    }

    var evaluatedCredits: Double {
        evaluatedScores.reduce(0) { $0 + $1.credit }
    }

    func nextCourse(after now: Date = Date()) -> (CourseEntry, Date)? {
        let calendar = Calendar.current
        for offset in 0...14 {
            guard let date = calendar.date(byAdding: .day, value: offset, to: calendar.startOfDay(for: now)) else {
                continue
            }
            let weekday = calendar.component(.weekday, from: date)
            let mondayWeekday = weekday == 1 ? 7 : weekday - 1
            let week = courseWeek(on: date)
            var earliest: (CourseEntry, Date)?
            for course in courses where course.weekday == mondayWeekday && course.occurs(inWeek: week) {
                guard let start = Self.combine(date: date, time: course.startTime), start >= now else { continue }
                if let current = earliest, start >= current.1 { continue }
                earliest = (course, start)
            }
            if let earliest { return earliest }
        }
        return nil
    }

    func courses(on date: Date) -> [CourseEntry] {
        let calendar = Calendar.current
        let weekday = calendar.component(.weekday, from: date)
        let mondayWeekday = weekday == 1 ? 7 : weekday - 1
        let week = courseWeek(on: date)
        return courses
            .filter { $0.weekday == mondayWeekday && $0.occurs(inWeek: week) }
            .sorted { $0.startPeriod < $1.startPeriod }
    }

    func courseWeek(on date: Date) -> Int {
        guard effectiveSemesterStart > Self.semesterStartFloor else { return 0 }
        let calendar = Calendar.current
        let days = calendar.dateComponents(
            [.day],
            from: calendar.startOfDay(for: effectiveSemesterStart),
            to: calendar.startOfDay(for: date)
        ).day ?? 0
        return max(0, days / 7 + 1)
    }

    static func combine(date: Date, time: String) -> Date? {
        let pieces = time.split(separator: ":").compactMap { Int($0) }
        guard pieces.count == 2 else { return nil }
        return Calendar.current.date(bySettingHour: pieces[0], minute: pieces[1], second: 0, of: date)
    }
}
