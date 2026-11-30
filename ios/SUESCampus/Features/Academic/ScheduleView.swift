import SwiftUI

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    private let periods = [
        "08:15", "08:55", "09:55", "10:35", "11:15",
        "13:20", "14:00", "15:00", "15:40", "16:20",
        "18:00", "18:40"
    ]

    var body: some View {
        ScrollView([.horizontal, .vertical]) {
            VStack(spacing: 1) {
                header
                ForEach(Array(periods.enumerated()), id: \.offset) { index, time in
                    HStack(spacing: 1) {
                        VStack(spacing: 1) {
                            Text("\(index + 1)")
                                .font(.caption2.weight(.semibold))
                            Text(time)
                                .font(.system(size: 8))
                                .foregroundStyle(AppTheme.textTertiary)
                        }
                        .frame(width: 46, height: 58)
                        .background(AppTheme.surface)

                        ForEach(1...7, id: \.self) { weekday in
                            cell(weekday: weekday, period: index + 1)
                                .frame(width: 78, height: 58)
                        }
                    }
                }
            }
            .padding(12)
        }
        .appScreen()
        .navigationTitle("课程表")
    }

    private var header: some View {
        HStack(spacing: 1) {
            Text("节次")
                .font(.caption2)
                .foregroundStyle(AppTheme.textTertiary)
                .frame(width: 46, height: 38)
                .background(AppTheme.surface)
            ForEach(Array(["一", "二", "三", "四", "五", "六", "日"].enumerated()), id: \.offset) { index, day in
                VStack(spacing: 1) {
                    Text("周\(day)")
                        .font(.caption2.weight(.semibold))
                    Text(dateLabel(weekday: index + 1))
                        .font(.system(size: 8))
                        .foregroundStyle(AppTheme.textTertiary)
                }
                .frame(width: 78, height: 38)
                .background(
                    index + 1 == currentWeekday ? AppTheme.accent.opacity(0.15) : AppTheme.surface
                )
            }
        }
    }

    @ViewBuilder
    private func cell(weekday: Int, period: Int) -> some View {
        let courses = store.snapshot.courses(on: mondayOfCurrentWeek.addingTimeInterval(TimeInterval((weekday - 1) * 86_400)))
        let starting = courses.filter { $0.startPeriod == period }
        let covered = courses.contains { period > $0.startPeriod && period <= $0.endPeriod }

        if let course = starting.first {
            VStack(alignment: .leading, spacing: 2) {
                Text(course.name)
                    .font(.system(size: 10, weight: .semibold))
                    .lineLimit(2)
                Text(course.room)
                    .font(.system(size: 8))
                    .foregroundStyle(AppTheme.accent)
                    .lineLimit(1)
            }
            .foregroundStyle(AppTheme.textPrimary)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(6)
            .background(AppTheme.accent.opacity(0.16))
        } else if covered {
            AppTheme.accent.opacity(0.08)
        } else {
            AppTheme.surface.opacity(0.55)
        }
    }

    private var mondayOfCurrentWeek: Date {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let weekday = calendar.component(.weekday, from: today)
        let offset = weekday == 1 ? -6 : 2 - weekday
        return calendar.date(byAdding: .day, value: offset, to: today) ?? today
    }

    private var currentWeekday: Int {
        let weekday = Calendar.current.component(.weekday, from: Date())
        return weekday == 1 ? 7 : weekday - 1
    }

    private func dateLabel(weekday: Int) -> String {
        let date = Calendar.current.date(byAdding: .day, value: weekday - 1, to: mondayOfCurrentWeek) ?? Date()
        let formatter = DateFormatter()
        formatter.dateFormat = "M/d"
        return formatter.string(from: date)
    }
}
