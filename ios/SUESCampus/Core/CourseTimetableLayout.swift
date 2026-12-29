import Foundation

enum CourseScheduleScope: String, CaseIterable, Identifiable {
    case currentWeek
    case wholeSemester

    var id: String { rawValue }

    var title: String {
        switch self {
        case .currentWeek: L10n.text("本周")
        case .wholeSemester: L10n.text("全学期")
        }
    }
}

struct CourseTimetableBlock: Identifiable {
    let id: String
    let weekday: Int
    let startPeriod: Int
    let endPeriod: Int
    let entries: [CourseEntry]
}

enum CourseTimetableLayout {
    static func coursesForWeek(_ courses: [CourseEntry], week: Int) -> [CourseEntry] {
        guard week > 0 else { return courses }
        return courses.filter { $0.occurs(inWeek: week) }
    }

    static func blocks(for courses: [CourseEntry]) -> [CourseTimetableBlock] {
        // 同一门课（同一课程代码 + 同一节次 + 同一周次）只合并教室/周次；
        // 不同课程即使时间重叠也必须保持独立 block，交给渲染层分道，
        // 否则重叠课程会被合成一块、只剩第一门课名可见。
        Dictionary(grouping: courses.filter { (1...7).contains($0.weekday) }, by: \.weekday)
            .flatMap { weekday, entries -> [CourseTimetableBlock] in
                let groups = Dictionary(grouping: entries) { entry in
                    let code = entry.courseCode?
                        .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                    if !code.isEmpty {
                        return "code:\(code)|\(entry.startPeriod)|\(entry.endPeriod)|\(entry.weeks)"
                    }
                    return [
                        "missing",
                        entry.name,
                        entry.teacher,
                        entry.weeks,
                        "\(entry.startPeriod)",
                        "\(entry.endPeriod)",
                    ].joined(separator: "|")
                }
                return groups.values.compactMap { grouped -> CourseTimetableBlock? in
                    guard let first = grouped.first else { return nil }
                    var merged = first
                    merged.room = grouped.map(\.room)
                        .filter { !$0.isEmpty }
                        .uniqued()
                        .joined(separator: " / ")
                    merged.weeks = grouped.map(\.weeks)
                        .filter { !$0.isEmpty }
                        .uniqued()
                        .joined(separator: " / ")
                    let id = [
                        "\(weekday)",
                        "\(first.startPeriod)",
                        "\(first.endPeriod)",
                        merged.id.uuidString,
                    ].joined(separator: ":")
                    return CourseTimetableBlock(
                        id: id,
                        weekday: weekday,
                        startPeriod: first.startPeriod,
                        endPeriod: first.endPeriod,
                        entries: [merged]
                    )
                }
            }
            .sorted {
                if $0.weekday != $1.weekday {
                    return $0.weekday < $1.weekday
                }
                return $0.startPeriod < $1.startPeriod
            }
    }
}

private extension Array where Element: Hashable {
    func uniqued() -> [Element] {
        var seen = Set<Element>()
        return filter { seen.insert($0).inserted }
    }
}
