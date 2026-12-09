package com.sues.campusassistant.ui.schedule

import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.model.CourseScheduleEntry

data class TimetableBlock(
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val entries: List<CourseScheduleEntry>,
    /** 同一天里第几条并行的课程列；只有时间真正重叠才会 >0。 */
    val lane: Int = 0,
    /** 当天同时并行的课程列数，用来把格子按列等分。 */
    val laneCount: Int = 1,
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
                // 先合并「同一时段 + 同一门课」的记录（例如同一门课换了教室），
                // 再按开始时间贪心分列：能塞进已有的列就并进去，塞不下才新开一列。
                // 这样时间只有部分重叠时，短课保持自己的时段，不会被拉长到最长那门课的结束时间。
                val prepared = dayEntries
                    .groupBy { block ->
                        Triple(block.startPeriod, block.endPeriod, block.identityKey())
                    }
                    .map { (key, group) ->
                        TimedBlock(
                            day = dayEntries.first().day,
                            startPeriod = key.first,
                            endPeriod = key.second,
                            entries = group.flatMap(TimedBlock::entries),
                        )
                    }
                val lanes = mutableListOf<MutableList<TimedBlock>>()
                prepared
                    .sortedWith(
                        compareBy<TimedBlock>(TimedBlock::startPeriod)
                            .thenBy { it.endPeriod }
                            .thenBy { it.entries.first().course },
                    )
                    .forEach { next ->
                        val fit = lanes.indexOfFirst { lane ->
                            lane.none { it.startPeriod <= next.endPeriod && next.startPeriod <= it.endPeriod }
                        }
                        if (fit >= 0) {
                            lanes[fit] += next
                        } else {
                            lanes += mutableListOf(next)
                        }
                    }
                val laneCount = lanes.size.coerceAtLeast(1)
                lanes.flatMapIndexed { lane, laneBlocks ->
                    laneBlocks.map { block ->
                        TimetableBlock(
                            day = block.day,
                            startPeriod = block.startPeriod,
                            endPeriod = block.endPeriod,
                            entries = collapseSameCourse(block.entries),
                            lane = lane,
                            laneCount = laneCount,
                        )
                    }
                }
            }
            .sortedWith(
                compareBy<TimetableBlock>(TimetableBlock::day)
                    .thenBy { it.startPeriod }
                    .thenBy { it.lane },
            )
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
    ) {
        /** 同一门课的判定键：优先用课程代码，没有代码时退化成课程名等字段。 */
        fun identityKey(): String {
            val entry = entries.first()
            val code = entry.courseCode.trim()
            return if (code.isNotBlank()) {
                "code:$code"
            } else {
                listOf("missing", entry.course, entry.teacher, entry.weeks, entry.periods, entry.room)
                    .joinToString("|")
            }
        }
    }
}
