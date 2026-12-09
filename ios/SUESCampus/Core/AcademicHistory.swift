import Foundation

/// 历史学期快照。教务一次同步会把「课表页学期下拉框」里的每个学期都取一遍，
/// 因此这里按学期保存课程和考试，供课表、考试页切换查看。
struct AcademicTermSnapshot: Identifiable, Codable, Hashable {
    var id: String
    var name: String
    var startDate: Date
    var courses: [CourseEntry]
    var exams: [ExamEntry]
}

enum AcademicHistoryStore {
    private static var fileURL: URL? {
        FileManager.default
            .urls(for: .applicationSupportDirectory, in: .userDomainMask)
            .first?
            .appendingPathComponent("SuesCampus", isDirectory: true)
            .appendingPathComponent("academic-history.json")
    }

    static func load() -> [AcademicTermSnapshot] {
        guard let url = fileURL, let data = try? Data(contentsOf: url) else { return [] }
        return (try? JSONDecoder().decode([AcademicTermSnapshot].self, from: data)) ?? []
    }

    static func save(_ terms: [AcademicTermSnapshot]) {
        guard let url = fileURL else { return }
        try? FileManager.default.createDirectory(
            at: url.deletingLastPathComponent(),
            withIntermediateDirectories: true
        )
        guard let data = try? JSONEncoder().encode(terms) else { return }
        try? data.write(to: url, options: .atomic)
    }

    static func clear() {
        guard let url = fileURL else { return }
        try? FileManager.default.removeItem(at: url)
    }
}
