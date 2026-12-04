import Foundation

enum CourseScheduleScope: String, CaseIterable, Identifiable {
    case currentWeek
    case wholeSemester

    var id: String { rawValue }

    var title: String {
        switch self {
        case .currentWeek: "本周"
        case .wholeSemester: "全学期"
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
        Dictionary(grouping: courses, by: \.weekday)
            .flatMap { weekday, entries -> [CourseTimetableBlock] in
                let sorted = entries
                    .filter { (1...7).contains($0.weekday) }
                    .sorted {
                        if $0.startPeriod != $1.startPeriod {
                            return $0.startPeriod < $1.startPeriod
                        }
                        if $0.endPeriod != $1.endPeriod {
                            return $0.endPeriod < $1.endPeriod
                        }
                        return $0.name.localizedStandardCompare($1.name) == .orderedAscending
                    }
                var merged: [(start: Int, end: Int, entries: [CourseEntry])] = []
                for entry in sorted {
                    if let current = merged.last, entry.startPeriod <= current.end {
                        merged[merged.count - 1] = (
                            current.start,
                            max(current.end, entry.endPeriod),
                            current.entries + [entry]
                        )
                    } else {
                        merged.append((entry.startPeriod, entry.endPeriod, [entry]))
                    }
                }
                return merged.map { value in
                    var seen = Set<String>()
                    let entries = value.entries.filter { entry in
                        let key = [
                            entry.name,
                            entry.teacher,
                            entry.weeks,
                            "\(entry.startPeriod)-\(entry.endPeriod)",
                            entry.room,
                        ].joined(separator: "|")
                        return seen.insert(key).inserted
                    }
                    let id = [
                        "\(weekday)",
                        "\(value.start)",
                        "\(value.end)",
                        entries.map { $0.id.uuidString }.joined(separator: "-"),
                    ].joined(separator: ":")
                    return CourseTimetableBlock(
                        id: id,
                        weekday: weekday,
                        startPeriod: value.start,
                        endPeriod: value.end,
                        entries: entries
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
