package com.sues.campusassistant.data

import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ExamStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class CourseOccurrence(
    val entry: CourseScheduleEntry,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime?,
) {
    val startsAt: LocalDateTime = LocalDateTime.of(date, startTime)
}

data class ExamOccurrence(
    val entry: ExamItem,
    val startsAt: LocalDateTime,
)

object AcademicSchedule {
    private val weekdays = listOf(
        "星期一",
        "星期二",
        "星期三",
        "星期四",
        "星期五",
        "星期六",
        "星期日",
        "星期天",
    )

    fun occurrences(
        snapshot: AcademicSnapshot,
        fromDate: LocalDate,
        toDate: LocalDate,
    ): List<CourseOccurrence> = buildList {
        var date = fromDate
        while (!date.isAfter(toDate)) {
            val weekday = weekdays[date.dayOfWeek.value - 1]
            val week = AcademicRules.currentWeek(
                snapshot.semesterStartDate,
                snapshot.currentWeek,
                date,
            )
            if (week > 0) {
                snapshot.courses.asSequence()
                    .filter {
                        it.weekday == weekday &&
                            AcademicRules.occursInWeek(it.weeks, week)
                    }
                    .mapNotNull { entry -> occurrence(snapshot, entry, date) }
                    .forEach(::add)
            }
            date = date.plusDays(1)
        }
    }.distinctBy { listOf(it.entry.course, it.date, it.entry.periods, it.entry.room) }
        .sortedBy(CourseOccurrence::startsAt)

    fun courseRange(snapshot: AcademicSnapshot): Pair<LocalDate, LocalDate>? {
        val start = runCatching { LocalDate.parse(snapshot.semesterStartDate) }.getOrNull()
            ?: return null
        val monday = start.minusDays((start.dayOfWeek.value - 1).toLong())
        val maxWeek = snapshot.courses.asSequence()
            .flatMap { course ->
                Regex("""\d{1,2}""").findAll(course.weeks).mapNotNull { it.value.toIntOrNull() }
            }
            .maxOrNull()
            ?.coerceIn(1, 30)
            ?: return null
        return monday to monday.plusWeeks(maxWeek.toLong()).minusDays(1)
    }

    fun nextCourse(snapshot: AcademicSnapshot?, now: LocalDateTime): CourseOccurrence? {
        snapshot ?: return null
        repeat(21) { offset ->
            val date = now.toLocalDate().plusDays(offset.toLong())
            occurrences(snapshot, date, date)
                .firstOrNull { it.startsAt >= now }
                ?.let { return it }
        }
        return null
    }

    fun nextExam(snapshot: AcademicSnapshot?, now: LocalDateTime): ExamOccurrence? =
        snapshot?.exams.orEmpty()
            .asSequence()
            .filter { !ExamStatus.isFinished(it.status) }
            .mapNotNull(::examOccurrence)
            .filter { it.startsAt >= now }
            .minByOrNull(ExamOccurrence::startsAt)

    fun examOccurrence(exam: ExamItem): ExamOccurrence? {
        val dateText = Regex("""\d{4}[-/]\d{1,2}[-/]\d{1,2}""")
            .find(exam.time)
            ?.value
            ?.replace('/', '-')
            ?: return null
        val date = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: return null
        val time = Regex("""\d{1,2}:\d{2}""").find(exam.time)?.value
        val start = time?.let {
            runCatching { LocalTime.parse(it.padStart(5, '0')) }.getOrNull()
        } ?: LocalTime.MIN
        return ExamOccurrence(exam, LocalDateTime.of(date, start))
    }

    private fun occurrence(
        snapshot: AcademicSnapshot,
        entry: CourseScheduleEntry,
        date: LocalDate,
    ): CourseOccurrence? {
        val week = AcademicRules.currentWeek(
            snapshot.semesterStartDate,
            snapshot.currentWeek,
            date,
        )
        if (week <= 0 || !AcademicRules.occursInWeek(entry.weeks, week)) return null
        val classTime = ClassTimeTable.forPeriods(entry.periods, entry.room)
        val startText = classTime?.start ?: entry.startTime ?: return null
        val endText = classTime?.end ?: entry.endTime
        val start = runCatching { LocalTime.parse(startText) }.getOrNull() ?: return null
        val end = endText?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
        return CourseOccurrence(entry, date, start, end)
    }
}
