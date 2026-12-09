package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AcademicParserTest {
    @Test
    fun parsesStudentInternalIdFromCourseData() {
        val parsed = AcademicParser.parseCourses(
            """
            {
              "currentWeek": 12,
              "semester": {"nameZh": "2026-2027学年第一学期"},
              "lessons": [],
              "courseData": {
                "studentTableVms": [{"id": "student-internal-42"}]
              }
            }
            """.trimIndent()
        )

        assertEquals("student-internal-42", parsed.studentInternalId)
    }

    @Test
    fun parsesCoursesAndCombinesClassroomTimes() {
        val parsed = AcademicParser.parseCourses(
            """
            {
              "currentWeek": 12,
              "semester": {
                "nameZh": "2026-2027学年第一学期",
                "startDate": "2026-09-14"
              },
              "lessons": [
                {
                  "course": {"nameZh": "高等数学", "code": "MATH101"},
                  "teacherAssignmentString": "孔丽红, 黄勃",
                  "scheduleText": {
                    "dateTimePlacePersonText": {
                      "text": "1~8周 星期一 14~15节 松江校区 交7607 黄勃; \n9~16周 星期二 1~2节 松江校区 D210多 黄勃"
                    }
                  }
                },
                {
                  "course": {"nameZh": "大学英语", "code": "ENG101"},
                  "teacherAssignmentString": "孔丽红",
                  "scheduleText": {
                    "dateTimePlacePersonText": {
                      "text": "1~5(单),6~16周 星期三 12~13节 松江校区 E310多 孔丽红"
                    }
                  }
                }
              ]
            }
            """.trimIndent()
        )

        assertEquals("2026-2027学年第一学期", parsed.semester)
        assertEquals("2026-09-14", parsed.semesterStartDate)
        assertEquals(12, parsed.currentWeek)
        assertEquals(3, parsed.entries.size)
        assertEquals("MATH101", parsed.entries[0].courseCode)
        assertEquals("星期一", parsed.entries[0].weekday)
        assertEquals("14~15节", parsed.entries[0].periods)
        assertEquals("19:35", parsed.entries[0].startTime)
        assertEquals("21:00", parsed.entries[0].endTime)
        assertEquals("交7607", parsed.entries[0].room)
        assertEquals("黄勃", parsed.entries[0].teacher)
        assertEquals("星期二", parsed.entries[1].weekday)
        assertEquals("08:15", parsed.entries[1].startTime)
        assertEquals("09:35", parsed.entries[1].endTime)
        assertEquals("星期三", parsed.entries[2].weekday)
    }

    @Test
    fun appliesThreeClassroomTimeRules() {
        assertEquals(ClassTime("09:55", "10:35"), ClassTimeTable.forPeriods("3节", "A楼301"))
        assertEquals(ClassTime("10:40", "12:00"), ClassTimeTable.forPeriods("4~5节", "F101"))
        assertEquals(ClassTime("09:55", "11:15"), ClassTimeTable.forPeriods("3节", "B楼204"))
        assertEquals(ClassTime("11:20", "12:00"), ClassTimeTable.forPeriods("4~5节", "C204"))
        assertEquals(ClassTime("10:15", "11:35"), ClassTimeTable.forPeriods("3节", "D101"))
        assertEquals(ClassTime("11:40", "12:20"), ClassTimeTable.forPeriods("4~5节", "E201"))
        assertEquals(ClassTime("09:55", "11:15"), ClassTimeTable.forPeriods("3~4节", "J302"))
        assertEquals(ClassTime("10:15", "11:35"), ClassTimeTable.forPeriods("3~4节", "D202"))
        assertEquals(ClassTime("10:15", "12:20"), ClassTimeTable.forPeriods("3~5节", "J303"))
        assertEquals(ClassTime("13:20", "16:20"), ClassTimeTable.forPeriods("6~9节", "交7605"))
        assertEquals(ClassTime("13:20", "17:55"), ClassTimeTable.forPeriods("6~11节", "交7605"))
        assertNull(ClassTimeTable.forPeriods("3~4节", ""))
    }

    @Test
    fun parsesExamRowsAndStatus() {
        val parsed = AcademicParser.parseExams(
            """
            {
              "loaded": true,
              "rows": [
                {
                  "cells": ["1", "高等数学", "2027-01-10 09:00-11:00", "松江校区 教学楼A 101", "12", "闭卷考试"],
                  "time": "",
                  "course": "",
                  "location": "",
                  "type": "",
                  "finished": false
                },
                {
                  "cells": ["2", "大学英语", "2027-01-08 13:00-15:00", "松江校区 E310", "8", "考试"],
                  "time": "",
                  "course": "大学英语",
                  "location": "松江校区 E310",
                  "type": "考试",
                  "finished": true
                }
              ]
            }
            """.trimIndent()
        )

        assertTrue(parsed.loaded)
        assertEquals(2, parsed.entries.size)
        assertEquals("高等数学", parsed.entries[0].course)
        assertEquals("2027-01-10 09:00-11:00", parsed.entries[0].time)
        assertEquals("松江校区 教学楼A 101", parsed.entries[0].location)
        assertEquals("闭卷考试", parsed.entries[0].type)
        assertEquals("待考试", parsed.entries[0].status)
        assertEquals("已结束", parsed.entries[1].status)
    }

    @Test
    fun parsesExamTableHtml() {
        val parsed = AcademicParser.parseExamHtml(
            """
            <table id="exams">
              <tr data-finished="false" class="unfinished">
                <td>
                  <div class="time">2026-12-08 12:15~14:15</div>
                  <div>
                    <span>松江校区</span><span>教学楼C楼</span>
                    <span>C222多</span><span>R8</span>
                  </div>
                </td>
                <td>
                  <span style="font-weight:bold">计算机组成与结构</span>
                  <span class="tag-span type2">期末</span>
                  <!-- malformed export marker --></span>-->
                </td>
                <td>未结束</td>
              </tr>
              <tr data-finished="true" class="finished">
                <td>
                  <div class="time">2026-07-01 14:30~16:30</div>
                  <div><span>松江校区</span><span>E218多</span><span>R5</span></div>
                </td>
                <td>
                  <span>算法与数据结构</span>
                  <span class="tag-span type2">期末</span>
                </td>
                <td>已结束</td>
              </tr>
            </table>
            """.trimIndent()
        )

        assertTrue(parsed.loaded)
        // 教务 HTML 导出包含历史考试；考试页需要展示已结束记录，提醒侧自行过滤。
        assertEquals(2, parsed.entries.size)
        assertEquals("计算机组成与结构", parsed.entries[0].course)
        assertEquals("2026-12-08 12:15~14:15", parsed.entries[0].time)
        assertEquals("松江校区 教学楼C楼 C222多 R8", parsed.entries[0].location)
        assertEquals("期末", parsed.entries[0].type)
        assertEquals("未结束", parsed.entries[0].status)
        assertEquals("算法与数据结构", parsed.entries[1].course)
        assertEquals("已结束", parsed.entries[1].status)
    }

    @Test
    fun readsCurrentWeekParityAndPeriods() {
        assertEquals(
            11,
            AcademicRules.currentWeek("2026-09-14", 12, LocalDate.of(2026, 11, 28)),
        )
        assertEquals(
            0,
            AcademicRules.currentWeek("2026-09-14", 12, LocalDate.of(2026, 9, 1)),
        )
        assertFalse(AcademicRules.occursInWeek("1~8周", 11))
        assertTrue(AcademicRules.occursInWeek("1~5(单),6~16周", 11))
        assertTrue(AcademicRules.occursInWeek("2~16(双)周", 12))
        assertFalse(AcademicRules.occursInWeek("2~16(双)周", 11))
        assertEquals(6..7, AcademicRules.periodSpan("6~7节"))
    }
}
