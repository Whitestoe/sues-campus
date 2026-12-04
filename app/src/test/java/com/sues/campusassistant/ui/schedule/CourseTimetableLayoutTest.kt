package com.sues.campusassistant.ui.schedule

import com.sues.campusassistant.model.CourseScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class CourseTimetableLayoutTest {
    @Test
    fun filtersCoursesToTheRequestedWeek() {
        val courses = listOf(
            course("持续课程", weeks = "1-16周"),
            course("只在第一周", weeks = "1周"),
            course("第三周开始", weeks = "3-16周"),
            course("双周课程", weeks = "2-16周(双)"),
        )

        assertEquals(
            listOf("持续课程", "双周课程"),
            CourseTimetableLayout.coursesForWeek(courses, currentWeek = 2)
                .map(CourseScheduleEntry::course),
        )
    }

    @Test
    fun mergesOverlappingRangesAndKeepsAdjacentRangesSeparate() {
        val courses = listOf(
            course("课程 A", periods = "1-2"),
            course("课程 B", periods = "2-3"),
            course("课程 C", periods = "4-5"),
        )

        val blocks = CourseTimetableLayout.blocks(courses)

        assertEquals(2, blocks.size)
        assertEquals(1, blocks[0].startPeriod)
        assertEquals(3, blocks[0].endPeriod)
        assertEquals(listOf("课程 A", "课程 B"), blocks[0].entries.map { it.course })
        assertEquals(4, blocks[1].startPeriod)
        assertEquals(5, blocks[1].endPeriod)
        assertEquals(listOf("课程 C"), blocks[1].entries.map { it.course })
    }

    @Test
    fun separatesDifferentWeekdaysAndDeduplicatesIdenticalEntries() {
        val monday = course("课程 A", weekday = "星期一", periods = "1-2")
        val duplicate = monday.copy()
        val tuesday = course("课程 B", weekday = "星期二", periods = "1-2")

        val blocks = CourseTimetableLayout.blocks(listOf(monday, duplicate, tuesday))

        assertEquals(2, blocks.size)
        assertEquals(0, blocks[0].day)
        assertEquals(1, blocks[0].entries.size)
        assertEquals(1, blocks[1].day)
    }

    @Test
    fun sameCourseCodeWithDifferentRoomsCountsAsOneCourse() {
        val blocks = CourseTimetableLayout.blocks(
            listOf(
                course("操作系统", periods = "1-2", courseCode = "CS301")
                    .copy(room = "A101", teacher = "教师甲"),
                course("操作系统实验", periods = "1-2", courseCode = "CS301")
                    .copy(room = "B202", teacher = "教师乙"),
            )
        )

        assertEquals(1, blocks.size)
        assertEquals(1, blocks.single().entries.size)
        assertEquals("A101 / B202", blocks.single().entries.single().room)
    }

    @Test
    fun differentCourseCodesRemainSeparateEvenWhenNamesMatch() {
        val blocks = CourseTimetableLayout.blocks(
            listOf(
                course("同名课程", courseCode = "CS001"),
                course("同名课程", courseCode = "CS002"),
            )
        )

        assertEquals(1, blocks.size)
        assertEquals(
            listOf("CS001", "CS002"),
            blocks.single().entries.map(CourseScheduleEntry::courseCode),
        )
    }

    private fun course(
        name: String,
        weekday: String = "星期一",
        weeks: String = "1-16周",
        periods: String = "1-2",
        courseCode: String = name,
        teacher: String = "教师",
    ) = CourseScheduleEntry(
        course = name,
        courseCode = courseCode,
        teacher = teacher,
        semester = "2026-2027-1",
        weeks = weeks,
        weekday = weekday,
        periods = periods,
        room = "A101",
        startTime = null,
        endTime = null,
    )
}
