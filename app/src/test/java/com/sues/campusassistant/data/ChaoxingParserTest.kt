package com.sues.campusassistant.data

import com.sues.campusassistant.model.LearningItemKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChaoxingParserTest {
    @Test
    fun parsesCoursesHomeworkAndExams() {
        val courses = ChaoxingParser.parseCourses(
            JSONObject(
                """
                {
                  "result": 1,
                  "channelList": [{
                    "key": "100",
                    "content": {
                      "id": "200",
                      "cpi": "300",
                      "isretire": 0,
                      "course": {
                        "data": [{
                          "id": "100",
                          "courseId": "100",
                          "name": "计算机网络"
                        }]
                      }
                    }
                  }]
                }
                """.trimIndent()
            )
        )
        val homework = ChaoxingParser.parseHomework(
            """
            <div class="bottomList"><ul>
              <li aria-label="作业;未交" data="/work/doHomeWorkNew?courseId=100&workId=9001">
                <p class="overHidden2" title="实验一">实验一</p>
                <p class="status">未交</p>
                <span>剩余 47小时43分钟</span>
              </li>
            </ul></div>
            """.trimIndent(),
            "计算机网络",
            "https://mooc1.chaoxing.com/mooc2/work/list",
        )
        val exams = ChaoxingParser.parseExams(
            """
            <div class="bottomList"><ul>
              <li data="/exam/test?examId=8001">
                <div class="right-content"><p title="期末考试">期末考试</p></div>
                <p class="status">待考试</p>
                <span>2026-12-20 09:00</span>
              </li>
            </ul></div>
            """.trimIndent(),
            "计算机网络",
            "https://mooc1.chaoxing.com/exam-ans/mooc2/exam/exam-list",
        )

        assertEquals("计算机网络", courses.single().name)
        assertEquals("200", courses.single().classId)
        assertEquals(LearningItemKind.HOMEWORK, homework.single().kind)
        assertEquals("实验一", homework.single().title)
        assertTrue(homework.single().url.contains("workId=9001"))
        assertTrue((homework.single().eventAt ?: 0L) > System.currentTimeMillis())
        assertEquals(LearningItemKind.EXAM, exams.single().kind)
        assertEquals("期末考试", exams.single().title)
    }

    @Test
    fun parsesActiveSignInAndSkipsOldHistory() {
        val now = System.currentTimeMillis()
        val items = ChaoxingParser.parseSignIns(
            JSONObject(
                """
                {
                  "result": 1,
                  "data": {
                    "activeList": [
                      {
                        "id": "1",
                        "activeType": 2,
                        "status": 1,
                        "otherId": 4,
                        "nameOne": "课堂签到",
                        "startTime": ${now - 60_000},
                        "endTime": ${now + 600_000}
                      },
                      {
                        "id": "2",
                        "activeType": 2,
                        "status": 2,
                        "otherId": 0,
                        "nameOne": "近期签到",
                        "startTime": ${now - 172_800_000},
                        "endTime": ${now - 169_200_000}
                      },
                      {
                        "id": "3",
                        "activeType": 2,
                        "status": 2,
                        "otherId": 0,
                        "nameOne": "八天前签到",
                        "startTime": ${now - 691_200_000},
                        "endTime": ${now - 687_600_000}
                      }
                    ]
                  }
                }
                """.trimIndent()
            ),
            "操作系统",
        )

        assertEquals(2, items.size)
        assertEquals("课堂签到", items.first().title)
        assertTrue(items.first().active)
        assertTrue(items.first().detail.contains("位置签到"))
        assertTrue((items.first().eventAt ?: 0L) > now)
        assertEquals("近期签到", items.last().title)
    }

    @Test
    fun parsesCurrentCoursePageAndResolvesWorkUrl() {
        val courses = ChaoxingParser.parseCourseListHtml(
            """
            <div class="course clearfix">
              <a href="https://mooc2-ans.chaoxing.com/mooc2-ans/mycourse/stucoursemiddle?courseid=100&amp;clazzid=200&amp;cpi=300">
                <span class="course-name overHidden2" title="计算机网络">计算机网络</span>
              </a>
              <p>开课时间：2026-09-01～2027-01-15</p>
            </div>
            """.trimIndent(),
            java.time.LocalDate.of(2026, 11, 28),
        )
        val expired = ChaoxingParser.parseExams(
            """
            <div class="bottomList"><ul>
              <li><div class="right-content"><p class="overHidden2">旧考试</p></div><p class="status">已过期</p></li>
            </ul></div>
            """.trimIndent(),
            "计算机网络",
            "https://mooc1.chaoxing.com/exam-ans/mooc2/exam/exam-list",
        )

        assertEquals("计算机网络", courses.single().name)
        assertTrue(expired.isEmpty())
    }

    @Test
    fun parsesRelativeDeadlineFromCachedText() {
        val base = 1_800_000_000_000L
        assertEquals(
            base + ((47L * 60 + 43) * 60_000),
            ChaoxingParser.parseEventTime("剩余 47小时43分钟", base),
        )
    }

    @Test
    fun parsesGenericAbsoluteDeadlineWithoutPrefix() {
        val eventAt = ChaoxingParser.parseEventTime("提交时间 2026-12-01 23:59")
        assertTrue(eventAt != null && eventAt > 0L)
    }
}
