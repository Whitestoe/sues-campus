package com.sues.campusassistant.ui.schedule

import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.model.CourseScheduleEntry

data class TimetableBlock(
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val entries: List<CourseScheduleEntry>,
)

object CourseTimetableLayout {
    fun coursesForWeek(
        courses: List<CourseScheduleEntry>,
        currentWeek: Int,
    ): List<CourseScheduleEntry> {
        if (currentWeek <= 0) return courses
        return courses.filter { AcademicRules.occursInWeek(it.weeks, currentWeek) }
    }

    fun blocks(courses: List<CourseScheduleEntry>): List<TimetableBlock> {
        return courses.mapNotNull(::timedBlock)
            .groupBy(TimedBlock::day)
            .flatMap { (_, dayEntries) ->
                val sorted = dayEntries.sortedWith(
                    compareBy<TimedBlock>(TimedBlock::startPeriod)
                        .thenBy(TimedBlock::endPeriod)
                        .thenBy { it.entries.single().course }
                )
                val merged = mutableListOf<TimedBlock>()
                sorted.forEach { next ->
                    val current = merged.lastOrNull()
                    if (current == null || next.startPeriod > current.endPeriod) {
                        merged += next
                    } else {
                        merged[merged.lastIndex] = current.copy(
                            endPeriod = maxOf(current.endPeriod, next.endPeriod),
                            entries = current.entries + next.entries,
                        )
                    }
                }
                merged.map { block ->
                    TimetableBlock(
                        day = block.day,
                        startPeriod = block.startPeriod,
                        endPeriod = block.endPeriod,
                        entries = collapseSameCourse(block.entries),
                    )
                }
            }
            .sortedWith(compareBy<TimetableBlock>(TimetableBlock::day).thenBy {
                it.startPeriod
            })
    }

    private fun collapseSameCourse(entries: List<CourseScheduleEntry>): List<CourseScheduleEntry> {
        return entries.groupBy { entry ->
            val code = entry.courseCode.trim()
            if (code.isNotBlank()) {
                "code:$code"
            } else {
                listOf(
                    "missing",
                    entry.course,
                    entry.teacher,
                    entry.weeks,
                    entry.periods,
                    entry.room,
                ).joinToString("|")
            }
        }.values.map { grouped ->
            val first = grouped.first()
            first.copy(
                room = grouped.map(CourseScheduleEntry::room)
                    .filter(String::isNotBlank)
                    .distinct()
                    .joinToString(" / "),
                weeks = grouped.map(CourseScheduleEntry::weeks)
                    .filter(String::isNotBlank)
                    .distinct()
                    .joinToString(" / "),
            )
        }.sortedWith(compareBy<CourseScheduleEntry>(CourseScheduleEntry::course).thenBy {
            it.room
        })
    }

    private fun timedBlock(entry: CourseScheduleEntry): TimedBlock? {
        val day = weekdayOrder(entry.weekday).takeIf { it in 0..6 } ?: return null
        val span = AcademicRules.periodSpan(entry.periods) ?: return null
        return TimedBlock(day, span.first, span.last, listOf(entry))
    }

    private fun weekdayOrder(value: String): Int = when (value.trim()) {
        "星期一", "周一", "一" -> 0
        "星期二", "周二", "二" -> 1
        "星期三", "周三", "三" -> 2
        "星期四", "周四", "四" -> 3
        "星期五", "周五", "五" -> 4
        "星期六", "周六", "六" -> 5
        "星期日", "星期天", "周日", "周天", "日", "天" -> 6
        else -> -1
    }

    private data class TimedBlock(
        val day: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val entries: List<CourseScheduleEntry>,
    )
}
