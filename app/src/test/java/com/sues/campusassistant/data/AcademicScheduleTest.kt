package com.sues.campusassistant.data

import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class AcademicScheduleTest {
    private val snapshot = AcademicSnapshot(
        semester = "2026-2027学年第1学期",
        currentWeek = 1,
        courses = listOf(
            CourseScheduleEntry(
                course = "操作系统",
                teacher = "张老师",
                semester = "2026-2027学年第1学期",
                weeks = "1-2周",
                weekday = "星期一",
                periods = "1-2节",
                room = "F102",
                startTime = "08:15",
                endTime = "09:35",
            )
        ),
        exams = listOf(
            ExamItem(
                time = "2026-09-20 09:00~11:00",
                location = "C202",
                course = "计算机网络",
                type = "期末",
                status = "待考试",
            )
        ),
        fetchedAt = 1L,
        semesterStartDate = "2026-09-14",
    )

    @Test
    fun findsNextCourseAndExam() {
        val now = LocalDateTime.of(2026, 9, 14, 7, 0)
        val next = AcademicSchedule.nextCourse(snapshot, now)
        val exam = AcademicSchedule.nextExam(snapshot, now)

        assertEquals("操作系统", next?.entry?.course)
        assertEquals(LocalDateTime.of(2026, 9, 14, 8, 15), next?.startsAt)
        assertEquals("计算机网络", exam?.entry?.course)
        assertEquals(LocalDateTime.of(2026, 9, 20, 9, 0), exam?.startsAt)
    }
}
