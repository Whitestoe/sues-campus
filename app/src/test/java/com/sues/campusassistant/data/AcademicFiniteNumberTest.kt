package com.sues.campusassistant.data

import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CourseCatalogEntry
import com.sues.campusassistant.model.ScoreRecord
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicFiniteNumberTest {
    @Test
    fun `parser normalizes missing non numeric and non finite scores and course numbers`() {
        val bundle = AcademicParser.parseAcademicBundle(bundleWithBadNumbers())

        assertEquals(5, bundle.scores.size)
        val scores = bundle.scores.associateBy { it.course }
        listOf("缺失数值", "非数字数值", "无穷数值", "溢出数值").forEach { course ->
            val score = scores.getValue(course)
            assertEquals(0.0, score.credit, 0.0)
            assertEquals(0.0, score.gradePoint, 0.0)
            assertTrue(score.credit.isFinite())
            assertTrue(score.gradePoint.isFinite())
        }
        val normalScore = scores.getValue("正常成绩")
        assertEquals(3.5, normalScore.credit, 0.0)
        assertEquals(4.2, normalScore.gradePoint, 0.0)
        assertEquals("2026 秋", normalScore.semester)

        assertEquals(4, bundle.courseDetails.size)
        val details = bundle.courseDetails.associateBy { it.courseName }
        listOf("缺失学分", "非有限学分", "溢出学分").forEach { course ->
            val detail = details.getValue(course)
            assertEquals(0.0, detail.credits, 0.0)
            assertTrue(detail.credits.isFinite())
            listOf(
                detail.totalHours,
                detail.theoryHours,
                detail.practiceHours,
                detail.focusedPracticeHours,
                detail.dispersedPracticeHours,
                detail.testHours,
                detail.experimentHours,
                detail.machineHours,
                detail.designHours,
                detail.extraHours,
            ).filterNotNull().forEach { value ->
                assertTrue("课程 $course 的学时应为有限值或 null", value.isFinite())
            }
        }
        val missing = details.getValue("缺失学分")
        assertNull(missing.totalHours)
        assertNull(missing.theoryHours)
        assertNull(missing.practiceHours)
        assertNull(missing.teachingWeeks)
        val nonFinite = details.getValue("非有限学分")
        assertNull(nonFinite.totalHours)
        assertNull(nonFinite.theoryHours)
        assertNull(nonFinite.practiceHours)
        assertNull(nonFinite.experimentHours)

        val normal = details.getValue("正常课程")
        assertEquals(3.5, normal.credits, 0.0)
        assertEquals(48.5, normal.totalHours ?: 0.0, 0.0)
        assertEquals(16, normal.teachingWeeks)
        assertEquals(32.25, normal.theoryHours ?: 0.0, 0.0)
        assertEquals(8.0, normal.practiceHours ?: 0.0, 0.0)
        assertEquals(1.0, normal.focusedPracticeHours ?: 0.0, 0.0)
        assertEquals(2.0, normal.dispersedPracticeHours ?: 0.0, 0.0)
        assertEquals(3.0, normal.testHours ?: 0.0, 0.0)
        assertEquals(4.0, normal.experimentHours ?: 0.0, 0.0)
        assertEquals(5.0, normal.machineHours ?: 0.0, 0.0)
        assertEquals(6.0, normal.designHours ?: 0.0, 0.0)
        assertEquals(7.0, normal.extraHours ?: 0.0, 0.0)
    }

    @Test
    fun `storage sanitizer removes non finite model values without touching valid ones`() {
        val brokenScore = ScoreRecord(
            course = "坏成绩",
            credit = Double.NaN,
            gradePoint = Double.POSITIVE_INFINITY,
            grade = "90",
            semester = "2026 秋",
            evaluated = true,
        )
        val normalScore = ScoreRecord(
            course = "正常成绩",
            credit = 3.5,
            gradePoint = 4.2,
            grade = "90",
            semester = "2026 秋",
            evaluated = true,
        )
        val brokenCourse = CourseCatalogEntry(
            courseName = "坏课程",
            credits = Double.NEGATIVE_INFINITY,
            totalHours = Double.NaN,
            teachingWeeks = 16,
            theoryHours = Double.POSITIVE_INFINITY,
            practiceHours = Double.NaN,
            focusedPracticeHours = Double.POSITIVE_INFINITY,
            dispersedPracticeHours = Double.NEGATIVE_INFINITY,
            testHours = Double.NaN,
            experimentHours = Double.POSITIVE_INFINITY,
            machineHours = Double.NaN,
            designHours = Double.POSITIVE_INFINITY,
            extraHours = Double.NEGATIVE_INFINITY,
        )
        val normalCourse = CourseCatalogEntry(
            courseName = "正常课程",
            credits = 2.5,
            totalHours = 40.0,
            teachingWeeks = 12,
            theoryHours = 24.0,
            practiceHours = 16.0,
            focusedPracticeHours = 1.0,
            dispersedPracticeHours = 2.0,
            testHours = 3.0,
            experimentHours = 4.0,
            machineHours = 5.0,
            designHours = 6.0,
            extraHours = 7.0,
        )
        val snapshot = AcademicSnapshot(
            semester = "2026 秋",
            currentWeek = 3,
            courses = emptyList(),
            exams = emptyList(),
            fetchedAt = 123L,
            scores = listOf(brokenScore, normalScore),
            courseDetails = listOf(brokenCourse, normalCourse),
        )

        val safe = snapshot.sanitizedForStorage()

        assertEquals("2026 秋", safe.semester)
        assertEquals(3, safe.currentWeek)
        assertEquals(123L, safe.fetchedAt)
        val safeScore = safe.scores.first()
        assertEquals(0.0, safeScore.credit, 0.0)
        assertEquals(0.0, safeScore.gradePoint, 0.0)
        assertEquals("坏成绩", safeScore.course)
        assertEquals(normalScore, safe.scores.last())
        val safeCourse = safe.courseDetails.first()
        assertEquals(0.0, safeCourse.credits, 0.0)
        assertNull(safeCourse.totalHours)
        assertNull(safeCourse.theoryHours)
        assertNull(safeCourse.practiceHours)
        assertNull(safeCourse.focusedPracticeHours)
        assertNull(safeCourse.dispersedPracticeHours)
        assertNull(safeCourse.testHours)
        assertNull(safeCourse.experimentHours)
        assertNull(safeCourse.machineHours)
        assertNull(safeCourse.designHours)
        assertNull(safeCourse.extraHours)
        assertEquals(16, safeCourse.teachingWeeks)
        assertEquals(normalCourse, safe.courseDetails.last())

        // 与 AcademicStore 落盘时相同的 JSONObject.put 路径：净化后的值必须可写且有限。
        val json = JSONObject()
            .put("credit", safeScore.credit)
            .put("gradePoint", safeScore.gradePoint)
            .put("credits", safeCourse.credits)
            .put("totalHours", safeCourse.totalHours ?: JSONObject.NULL)
        assertEquals(0.0, json.getDouble("credit"), 0.0)
        assertEquals(0.0, json.getDouble("gradePoint"), 0.0)
        assertEquals(0.0, json.getDouble("credits"), 0.0)
        assertTrue(json.isNull("totalHours"))

        // 净化返回副本，不修改调用方仍持有的原始模型。
        assertTrue(snapshot.scores.first().credit.isNaN())
        assertEquals(Double.POSITIVE_INFINITY, snapshot.scores.first().gradePoint, 0.0)
        assertEquals(Double.NEGATIVE_INFINITY, snapshot.courseDetails.first().credits, 0.0)
    }

    private fun bundleWithBadNumbers(): String =
        """
        {
          "semesterInfo": {"nameZh": "2026 秋"},
          "courseData": {
            "studentTableVms": [{
              "arrangedLessonSearchVms": [
                {
                  "course": {
                    "nameZh": "缺失学分",
                    "credits": null,
                    "periodInfo": {"total": null, "weeks": "abc", "theory": "abc"}
                  }
                },
                {
                  "course": {
                    "nameZh": "非有限学分",
                    "credits": "Infinity",
                    "periodInfo": {
                      "total": "NaN",
                      "theory": "-Infinity",
                      "practice": "abc",
                      "experiment": "1e400"
                    }
                  }
                },
                {
                  "course": {
                    "nameZh": "溢出学分",
                    "credits": "1e400",
                    "periodInfo": {"total": "1e400", "experiment": "NaN"}
                  }
                },
                {
                  "course": {
                    "nameZh": "正常课程",
                    "code": "CS1",
                    "credits": "3.5",
                    "periodInfo": {
                      "total": "48.5",
                      "weeks": 16,
                      "theory": "32.25",
                      "practice": 8,
                      "focusPractice": "1",
                      "dispersedPractice": "2",
                      "test": 3,
                      "experiment": "4",
                      "machine": 5,
                      "design": "6",
                      "extra": "7"
                    }
                  }
                }
              ]
            }]
          },
          "scores": {
            "term-1": {
              "id2semesters": {"term-1": {"nameZh": "2026 秋"}},
              "semesterId2studentGrades": {
                "term-1": [
                  {"courseName": "缺失数值", "gaGrade": "82"},
                  {"courseName": "非数字数值", "credits": "abc", "gp": "not-a-number", "gaGrade": "83"},
                  {"courseName": "无穷数值", "credits": "Infinity", "gp": "-Infinity", "gaGrade": "84"},
                  {"courseName": "溢出数值", "credits": "1e400", "gp": "NaN", "gaGrade": "85"},
                  {"courseName": "正常成绩", "credits": 3.5, "gp": "4.2", "gaGrade": "90"}
                ]
              }
            }
          }
        }
        """.trimIndent()
}
