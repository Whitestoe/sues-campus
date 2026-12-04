package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicBundleParserTest {
    @Test
    fun parsesCoursesExamsScoresAndStudent() {
        val bundle = AcademicParser.parseAcademicBundle(
            """
            {
              "semesterInfo": {
                "nameZh": "2026-2027学年第一学期",
                "startDate": "2026-09-14"
              },
              "courseData": {
                "studentTableVms": [{
                  "id": "72188369",
                  "name": "测试学生",
                  "code": "202600001",
                  "grade": "2024",
                  "department": "测试学院",
                  "major": "测试专业",
                  "adminclass": "测试班",
                  "arrangedLessonSearchVms": [{
                    "id": 9,
                    "course": {
                      "nameZh": "操作系统",
                      "code": "CS301",
                      "credits": 3.0,
                      "courseType": { "nameZh": "专业必修" },
                      "defaultExamMode": { "nameZh": "闭卷" },
                      "defaultOpenDepart": { "nameZh": "计算机学院" },
                      "lessonType": "理论 实验",
                      "periodInfo": {
                        "total": 48,
                        "weeks": 16,
                        "theory": 32,
                        "experiment": 16
                      }
                    }
                  }],
                  "activities": [{
                    "courseName": "操作系统",
                    "room": "F102",
                    "teachers": ["尹玲"],
                    "weekday": 1,
                    "startUnit": 6,
                    "endUnit": 7,
                    "weekIndexes": [1, 2, 3]
                  }]
                }]
              },
              "examHtml": "<table id=\"exams\"><tr data-finished=\"false\"><td>2026-12-08 13:20~15:20 松江校区</td><td>计算机组成与结构 期末</td><td>待考试</td></tr></table>",
              "scores": {
                "123": {
                  "id2semesters": {
                    "123": { "nameZh": "2026-2027学年第一学期" }
                  },
                  "semesterId2studentGrades": {
                    "123": [{
                      "courseName": "操作系统",
                      "credits": 3.0,
                      "gp": 4.0,
                      "gaGrade": "90"
                    }]
                  }
                }
              }
            }
            """.trimIndent(),
        )

        assertEquals("2026-2027学年第一学期", bundle.semester)
        assertEquals("测试学生", bundle.student?.name)
        assertEquals(1, bundle.courses.size)
        assertEquals("星期一", bundle.courses.single().weekday)
        assertEquals("CS301", bundle.courses.single().courseCode)
        assertEquals(1, bundle.exams.size)
        assertEquals(1, bundle.scores.size)
        assertEquals("CS301", bundle.courseDetails.single().courseCode)
        assertEquals("专业必修", bundle.courseDetails.single().courseType)
        assertEquals(48.0, bundle.courseDetails.single().totalHours ?: 0.0, 0.001)
        assertEquals(4.0, AcademicMetrics.gpa(bundle.scores), 0.001)
        assertNotNull(bundle.student)
        assertTrue(bundle.scores.single().evaluated)
    }
}
