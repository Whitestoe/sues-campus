package com.sues.campusassistant

import com.sues.campusassistant.model.ScoreRecord
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicWebLogicTest {
    // ---------- 浏览 / 自动登录信任域 ----------

    @Test
    fun allowedAcademicUrlsKeepWholeSuesDomainOnHttps() {
        assertTrue(AcademicWebLogic.isAllowedAcademicUrl("https://jxfw.sues.edu.cn/student/login"))
        assertTrue(AcademicWebLogic.isAllowedAcademicUrl("https://sues.edu.cn/"))
        assertTrue(AcademicWebLogic.isAllowedAcademicUrl("https://jxgl.sues.edu.cn/student/home"))
        assertTrue(AcademicWebLogic.isAllowedAcademicUrl("https://JXFW.SUES.EDU.CN/student/home"))

        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("http://jxfw.sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("https://sues.edu.cn.evil.example/student/login"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("https://evilsues.edu.cn/"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("https://example.com/?next=jxfw.sues.edu.cn"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("javascript:alert(1)"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl("not a url"))
        assertFalse(AcademicWebLogic.isAllowedAcademicUrl(""))
    }

    @Test
    fun autoLoginOnlyForExactJxfwHttpsLoginPath() {
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login"))
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login/"))
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login?redirect=%2Fstudent%2Fhome"))
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login#captcha"))
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://JXFW.SUES.EDU.CN/student/login"))
        assertTrue(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn:443/student/login"))

        // 同属 sues.edu.cn 的其他子域可浏览，但绝不自动填充。
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxgl.sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn.evil.example/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://evil.example/jxfw.sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn@evil.example/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://user@jxfw.sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("http://jxfw.sues.edu.cn/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn:8443/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/home"))

        // 路径是精确匹配：前后缀、更深路径和点段归一化后非登录页都不算。
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login2"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login/extra"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/x/student/login"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/login/../home"))
        assertFalse(AcademicWebLogic.isAutoLoginPage("https://jxfw.sues.edu.cn/student/Login"))
    }

    @Test
    fun autoLoginRequiresMainFrame() {
        val login = "https://jxfw.sues.edu.cn/student/login"
        assertTrue(AcademicWebLogic.isAutoLoginUrl(login, isMainFrame = true))
        assertFalse(AcademicWebLogic.isAutoLoginUrl(login, isMainFrame = false))
        assertFalse(
            AcademicWebLogic.isAutoLoginUrl(
                "https://jxgl.sues.edu.cn/student/login",
                isMainFrame = true,
            )
        )
    }

    // ---------- 多学期成绩合并 ----------

    private fun score(
        course: String,
        semester: String,
        grade: String = "90",
        credit: Double = 2.0,
    ) = ScoreRecord(
        course = course,
        credit = credit,
        gradePoint = 3.0,
        grade = grade,
        semester = semester,
        evaluated = true,
    )

    private fun gradeResponse(
        termId: String,
        semesterName: String,
        vararg grades: Pair<String, String>,
    ): JSONObject {
        val list = JSONArray()
        grades.forEach { (course, grade) ->
            list.put(
                JSONObject()
                    .put("courseName", course)
                    .put("credits", 2.0)
                    .put("gp", 3.0)
                    .put("gaGrade", grade)
                    .put("semesterName", semesterName)
            )
        }
        return JSONObject()
            .put("id2semesters", JSONObject().put(termId, JSONObject().put("nameZh", semesterName)))
            .put("semesterId2studentGrades", JSONObject().put(termId, list))
    }

    private fun payload(
        student: JSONObject? = null,
        statuses: Map<String, String>? = null,
        responses: Map<String, JSONObject> = emptyMap(),
    ): String {
        val root = JSONObject()
        root.put("student", student ?: JSONObject.NULL)
        val scores = JSONObject()
        responses.forEach { (id, response) -> scores.put(id, response) }
        root.put("scores", scores)
        if (statuses != null) {
            root.put("scoreStatus", JSONObject(statuses as Map<*, *>))
        }
        return root.toString()
    }

    @Test
    fun successfulTermReplacesOnlyItsOwnScoresAndKeepsFailedAndUncoveredTerms() {
        val sCurrent = "2025-2026学年第一学期"
        val sFailed = "2024-2025学年第二学期"
        val sUncovered = "2024-2025学年第一学期"
        val previous = listOf(
            score("旧高等数学", sCurrent, "60"),
            score("线性代数", sFailed, "70"),
            score("大学英语", sUncovered, "80"),
        )
        val raw = payload(
            student = JSONObject()
                .put("name", "张三")
                .put("code", "23000001")
                .put("id", "internal-1"),
            statuses = mapOf("term-current" to "ok", "term-failed" to "error"),
            responses = mapOf(
                "term-current" to gradeResponse(
                    "term-current",
                    sCurrent,
                    "高等数学" to "95",
                    "大学物理" to "88",
                )
            ),
        )

        val result = AcademicWebLogic.mergeProfileScores(
            rawJson = raw,
            previousScores = previous,
            termNames = mapOf("term-current" to sCurrent, "term-failed" to sFailed),
        )

        assertNotNull(result.student)
        assertEquals("张三", result.student?.name)
        assertEquals("internal-1", result.student?.internalId)
        assertEquals(
            setOf(
                "高等数学" to sCurrent,
                "大学物理" to sCurrent,
                "线性代数" to sFailed,
                "大学英语" to sUncovered,
            ),
            result.scores.map { it.course to it.semester }.toSet(),
        )
        assertEquals(4, result.scores.size)
        assertFalse(result.scores.any { it.course == "旧高等数学" })
    }

    @Test
    fun explicitSuccessfulEmptyObjectClearsOnlyThatTerm() {
        val sCleared = "2025-2026学年第二学期"
        val sKept = "2024-2025学年第二学期"
        val previous = listOf(
            score("要清空的课", sCleared, "90"),
            score("保留的课", sKept, "80"),
        )
        // 成功响应本身是 {}，只能靠 snapshot 的学期名映射定位旧成绩。
        val raw = payload(
            statuses = mapOf("term-cleared" to "ok", "term-failed" to "error"),
            responses = mapOf("term-cleared" to JSONObject()),
        )

        val result = AcademicWebLogic.mergeProfileScores(
            rawJson = raw,
            previousScores = previous,
            termNames = mapOf("term-cleared" to sCleared, "term-failed" to sKept),
        )

        assertEquals(
            listOf("保留的课" to sKept),
            result.scores.map { it.course to it.semester },
        )
    }

    @Test
    fun explicitEmptyGradeListClearsTermUsingResponseSemesterName() {
        val sCleared = "2025-2026学年第二学期"
        val sKept = "2024-2025学年第二学期"
        val previous = listOf(
            score("旧课", sCleared, "90"),
            score("保留课", sKept, "80"),
        )
        val raw = payload(
            statuses = mapOf("term-cleared" to "ok"),
            responses = mapOf("term-cleared" to gradeResponse("term-cleared", sCleared)),
        )

        // 不传 termNames，只凭响应里的 id2semesters/nameZh 也能清空该学期。
        val result = AcademicWebLogic.mergeProfileScores(raw, previous)

        assertEquals(listOf("保留课" to sKept), result.scores.map { it.course to it.semester })
    }

    @Test
    fun errorStatusNeverReplacesPreviousScoresEvenWhenBodyHasData() {
        val s1 = "2025-2026学年第一学期"
        val previous = listOf(score("旧课", s1, "60"))
        val raw = payload(
            statuses = mapOf("t1" to "error"),
            responses = mapOf("t1" to gradeResponse("t1", s1, "新课" to "99")),
        )

        val result = AcademicWebLogic.mergeProfileScores(raw, previous, mapOf("t1" to s1))

        assertEquals(listOf("旧课" to s1), result.scores.map { it.course to it.semester })
    }

    @Test
    fun missingStatusInNewPayloadIsTreatedAsNotSuccessful() {
        val s1 = "2025-2026学年第一学期"
        val previous = listOf(score("旧课", s1, "60"))
        val raw = payload(
            statuses = mapOf("some-other-term" to "ok"),
            responses = mapOf("t1" to gradeResponse("t1", s1, "新课" to "99")),
        )

        val result = AcademicWebLogic.mergeProfileScores(raw, previous, mapOf("t1" to s1))

        assertEquals(listOf("旧课" to s1), result.scores.map { it.course to it.semester })
    }

    @Test
    fun allFailedFetchKeepsEveryPreviousScoreAndNullStudentIsReportedAsNull() {
        val s1 = "2025-2026学年第一学期"
        val s2 = "2024-2025学年第二学期"
        val previous = listOf(score("课程A", s1, "90"), score("课程B", s2, "80"))
        val raw = payload(
            student = null,
            statuses = mapOf("t1" to "error", "t2" to "error"),
            responses = emptyMap(),
        )

        val result = AcademicWebLogic.mergeProfileScores(raw, previous, mapOf("t1" to s1, "t2" to s2))

        assertNull(result.student)
        assertEquals(previous.toSet(), result.scores.toSet())
        assertEquals(2, result.scores.size)
    }

    @Test
    fun legacyPayloadWithoutStatusReplacesNonEmptyTermsAndKeepsEmptyOrUncoveredTerms() {
        val s1 = "2025-2026学年第一学期"
        val s2 = "2024-2025学年第二学期"
        val sUncovered = "2023-2024学年第二学期"
        val previous = listOf(
            score("旧高数", s1, "60"),
            score("旧线代", s2, "70"),
            score("旧英语", sUncovered, "80"),
        )
        val raw = payload(
            student = null,
            statuses = null,
            responses = mapOf(
                "t1" to gradeResponse("t1", s1, "新高数" to "95"),
                "t2" to JSONObject(), // 旧版 JS 的失败占位
            ),
        )

        val result = AcademicWebLogic.mergeProfileScores(
            raw,
            previous,
            mapOf("t1" to s1, "t2" to s2, "t3" to sUncovered),
        )

        assertEquals(
            setOf(
                "新高数" to s1,
                "旧线代" to s2,
                "旧英语" to sUncovered,
            ),
            result.scores.map { it.course to it.semester }.toSet(),
        )
        assertEquals(3, result.scores.size)
        assertFalse(result.scores.any { it.course == "旧高数" })
    }

    @Test
    fun newTermWithoutPreviousScoresIsAddedAndDuplicatesAreCollapsed() {
        val sNew = "2025-2026学年第二学期"
        val previous = listOf(score("已有课", sNew, "80"))
        val response = gradeResponse("t", sNew, "已有课" to "80", "新增课" to "90")
        val raw = payload(statuses = mapOf("t" to "ok"), responses = mapOf("t" to response))

        val result = AcademicWebLogic.mergeProfileScores(raw, previous, mapOf("t" to sNew))

        assertEquals(2, result.scores.size)
        assertEquals(setOf("已有课", "新增课"), result.scores.map { it.course }.toSet())
        // 同 key 的旧记录先被按学期移除，不会与重抓结果叠加成重复行。
        assertEquals(1, result.scores.count { it.course == "已有课" })
    }

    // ---------- JS 脚本回归保护 ----------

    @Test
    fun profileScoresScriptReportsPerTermStatusInsteadOfEmptyFailureObject() {
        val script = AcademicWebLogic.profileScoresScript(
            studentIdJson = "\"student-1\"",
            semesterIdsJson = "[\"t1\",\"t2\"]",
        )

        assertTrue(script.contains("const studentId = \"student-1\";"))
        assertTrue(script.contains("let semesterIds = [\"t1\",\"t2\"];"))
        assertTrue(script.contains("const scoreStatus = {};"))
        assertTrue(script.contains("scoreStatus[id] = 'ok';"))
        assertTrue(script.contains("scoreStatus[id] = 'error';"))
        assertTrue(script.contains("JSON.stringify({ student, scores, scoreStatus })"))
        assertFalse(script.contains("scores[id] = {}"))
        assertFalse(script.contains("__STUDENT_ID__"))
        assertFalse(script.contains("__SEMESTER_IDS__"))
    }

    @Test
    fun courseScriptUsesEachLessonsOwnSemesterNameBeforeBatchFallback() {
        val script = AcademicWebLogic.courseScript()

        assertTrue(script.contains("const ownName = (lesson.semester?.nameZh || '').trim();"))
        assertTrue(script.contains("semesterName: ownName || fallbackName"))
        assertTrue(script.contains("const uniqueLessons = lessons.filter"))
        assertTrue(script.contains("semester: lesson.semesterName || ''"))
        assertTrue(script.contains("term.name || other.lessons[0]?.semester?.nameZh || ''"))
        // 初始批次不再把首条 lesson 的学期名强塞给所有 lesson。
        assertFalse(script.contains("semesterName: data.lessons[0]?.semester?.nameZh"))
        assertFalse(script.contains("semesterName: name"))
    }
}
