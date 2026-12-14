package com.sues.campusassistant.data

import com.sues.campusassistant.model.AcademicTerm
import com.sues.campusassistant.model.CourseCatalogEntry
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.StudentProfile
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

data class ParsedCourses(
    val semester: String,
    val currentWeek: Int,
    val entries: List<CourseScheduleEntry>,
    val semesterStartDate: String,
    val courseDetails: List<CourseCatalogEntry> = emptyList(),
    val studentInternalId: String = "",
    /** 本次抓取归属的学期 id；空表示教务页面未给出。 */
    val termId: String = "",
    /** 教务系统给出的全部学期。 */
    val terms: List<AcademicTerm> = emptyList(),
)

data class ParsedExams(
    val loaded: Boolean,
    val entries: List<ExamItem>,
)

data class ParsedAcademicBundle(
    val semester: String,
    val semesterStartDate: String,
    val currentWeek: Int,
    val courses: List<CourseScheduleEntry>,
    val exams: List<ExamItem>,
    val scores: List<ScoreRecord>,
    val student: StudentProfile?,
    val courseDetails: List<CourseCatalogEntry> = emptyList(),
)

data class ParsedProfileScores(
    val student: StudentProfile?,
    val scores: List<ScoreRecord>,
)

object AcademicParser {
    private val lineBreak = Regex("""<br\s*/?>|\r?\n|[;；]""", RegexOption.IGNORE_CASE)
    private val weekday = Regex("""星期[一二三四五六日天]""")
    private val periodRange = Regex("""第?\s*(\d{1,2})\s*(?:[~～\-至]\s*(\d{1,2}))?\s*节""")
    private val dateTime = Regex("""\d{4}[-/年]\d{1,2}[-/月]\d{1,2}""")
    private val examType = Regex("""考试|考查|闭卷|开卷|机考|口试""")

    fun parseCourses(rawJson: String, fallbackSemester: String = ""): ParsedCourses {
        val root = JSONObject(rawJson)
        val lessons = findArray(root, "lessons") ?: JSONArray()
        val semesterObject = findObject(root, "semester")
        val semester = (root.opt("semester") as? String).orEmpty().ifBlank {
            semesterObject?.optString("nameZh").orEmpty()
        }
            .ifBlank { fallbackSemester }
        val semesterStartDate = root.optString("startDate").ifBlank {
            semesterObject?.optString("startDate").orEmpty()
        }
        val currentWeek = findInt(root, "currentWeek")
        val entries = buildList {
            for (index in 0 until lessons.length()) {
                val lesson = lessons.optJSONObject(index) ?: continue
                val courseObject = lesson.optJSONObject("course")
                val course = courseObject?.optString("nameZh").orEmpty().trim()
                if (course.isBlank()) continue
                val courseCode = courseObject?.optString("code").orEmpty().trim()
                val teacher = lesson.optString("teacherAssignmentString").trim()
                val scheduleText = lesson.optJSONObject("scheduleText")
                    ?.optJSONObject("dateTimePlacePersonText")
                    ?.optString("text")
                    .orEmpty()
                // 一次抓取会带回多个学期的课，每条 lesson 自带学期名。
                val lessonSemester = lesson.optString("semester").trim()
                    .ifBlank { semester }
                splitScheduleLines(scheduleText).forEach { line ->
                    parseCourseLine(line, course, courseCode, teacher, lessonSemester)?.let(::add)
                }
            }
        }.distinctBy {
            listOf(it.courseCode, it.course, it.weeks, it.weekday, it.periods, it.room, it.teacher)
        }
        val courseDetails = root.optJSONObject("courseData")
            ?.let(::parseCourseCatalog)
            .orEmpty()
        val courseCodes = courseCodeLookup(courseDetails)
        val entriesWithCodes = entries.map { entry ->
            if (entry.courseCode.isBlank()) {
                entry.copy(courseCode = courseCodes[entry.course.trim()].orEmpty())
            } else {
                entry
            }
        }
        val studentInternalId = root.optJSONObject("courseData")
            ?.optJSONArray("studentTableVms")
            ?.optJSONObject(0)
            ?.optString("id")
            .orEmpty()
        return ParsedCourses(
            semester = semester,
            currentWeek = currentWeek,
            entries = entriesWithCodes,
            semesterStartDate = semesterStartDate,
            courseDetails = courseDetails,
            studentInternalId = studentInternalId,
            termId = root.optString("termId").trim(),
            terms = parseTerms(root.optJSONArray("semesters")),
        )
    }

    /** 学期列表来自教务页面的学期下拉框，顺序即教务给出的新到旧。 */
    private fun parseTerms(array: JSONArray?): List<AcademicTerm> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                if (id.isBlank() || name.isBlank()) continue
                add(
                    AcademicTerm(
                        id = id,
                        name = name,
                        startDate = item.optString("startDate").trim(),
                    )
                )
            }
        }
    }

    fun parseExams(rawRows: String): ParsedExams {
        val root = JSONObject(rawRows)
        val rows = root.optJSONArray("rows") ?: JSONArray()
        val entries = buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val cells = row.optJSONArray("cells").toStringList()
                val finished = row.optBoolean("finished")
                val explicitCourse = row.optString("course").trim()
                val explicitLocation = row.optString("location").trim()
                val time = row.optString("time").trim()
                    .ifBlank { cells.firstOrNull(dateTime::containsMatchIn).orEmpty() }
                val type = row.optString("type").trim()
                    .ifBlank { cells.firstOrNull(examType::containsMatchIn).orEmpty() }
                val course = explicitCourse.ifBlank {
                    cells.firstOrNull {
                        it.length > 1 &&
                            !dateTime.containsMatchIn(it) &&
                            !examType.containsMatchIn(it) &&
                            !looksLikeLocation(it) &&
                            !it.matches(Regex("""\d+"""))
                    }.orEmpty()
                }
                val location = explicitLocation.ifBlank {
                    cells.filter(::looksLikeLocation).distinct().joinToString(" ")
                }
                if (course.isBlank() && time.isBlank()) continue
                add(
                    ExamItem(
                        time = time,
                        location = location,
                        course = course,
                        type = type,
                        status = if (finished) "已结束" else "待考试",
                    )
                )
            }
        }.distinctBy { listOf(it.course, it.time, it.location, it.type) }
        return ParsedExams(root.optBoolean("loaded", true), entries)
    }

    fun parseAcademicBundle(rawJson: String): ParsedAcademicBundle {
        val root = JSONObject(rawJson)
        val semesterInfo = root.optJSONObject("semesterInfo") ?: JSONObject()
        val courseData = root.optJSONObject("courseData") ?: JSONObject()
        val semester = sequenceOf(
            semesterInfo.optString("nameZh"),
            semesterInfo.optString("name"),
            findObject(courseData, "semester")?.optString("nameZh").orEmpty(),
        ).firstOrNull(String::isNotBlank).orEmpty()
        val semesterStartDate = sequenceOf(
            semesterInfo.optString("startDate"),
            findObject(courseData, "semester")?.optString("startDate").orEmpty(),
        ).firstOrNull(String::isNotBlank).orEmpty()
        val currentWeek = AcademicRules.currentWeek(semesterStartDate, 0)
        val studentTable = courseData.optJSONArray("studentTableVms")?.optJSONObject(0)
        val student = studentTable?.let(::parseStudent)
        val courseDetails = parseCourseCatalog(courseData)
        val courseCodes = courseCodeLookup(courseDetails)
        val courses = parseDirectCourses(courseData, semester, courseCodes)
        val examHtml = root.optString("examHtml")
        val exams = if (examHtml.isBlank() || examHtml == "ERROR") {
            emptyList()
        } else {
            parseExamHtml(examHtml).entries
        }
        val scores = parseScores(root.optJSONObject("scores"))
        return ParsedAcademicBundle(
            semester = semester,
            semesterStartDate = semesterStartDate,
            currentWeek = currentWeek,
            courses = courses,
            exams = exams,
            scores = scores,
            student = student,
            courseDetails = courseDetails,
        )
    }

    fun parseProfileScores(rawJson: String): ParsedProfileScores {
        val root = JSONObject(rawJson)
        return ParsedProfileScores(
            student = root.optJSONObject("student")?.let(::parseStudent),
            scores = parseScores(root.optJSONObject("scores")),
        )
    }

    fun parseCourseCatalog(value: JSONObject): List<CourseCatalogEntry> {
        val studentTable = value.optJSONArray("studentTableVms")?.optJSONObject(0)
            ?: return emptyList()
        val details = linkedMapOf<String, CourseCatalogEntry>()
        for (listName in listOf("arrangedLessonSearchVms", "lessonSearchVms")) {
            val rows = studentTable.optJSONArray(listName) ?: continue
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val course = row.optJSONObject("course") ?: JSONObject()
                val courseName = course.optString("nameZh").trim()
                if (courseName.isBlank()) continue
                val period = course.optJSONObject("periodInfo")
                    ?: row.optJSONObject("requiredPeriodInfo")
                    ?: JSONObject()
                val parsed = CourseCatalogEntry(
                    courseName = courseName,
                    courseCode = course.optString("code").trim(),
                    courseType = namedValue(course.opt("courseType")),
                    examMode = namedValue(course.opt("defaultExamMode")),
                    openDepartment = namedValue(course.opt("defaultOpenDepart")),
                    teachingFormat = course.optString("lessonType").trim()
                        .split(Regex("""\s+"""))
                        .filter(String::isNotBlank)
                        .joinToString("、"),
                    credits = course.opt("credits").toFiniteDoubleOrZero(),
                    totalHours = period.optionalDouble("total"),
                    teachingWeeks = period.optionalInt("weeks"),
                    theoryHours = period.optionalDouble("theory"),
                    practiceHours = period.optionalDouble("practice"),
                    focusedPracticeHours = period.optionalDouble("focusPractice"),
                    dispersedPracticeHours = period.optionalDouble("dispersedPractice"),
                    testHours = period.optionalDouble("test"),
                    experimentHours = period.optionalDouble("experiment"),
                    machineHours = period.optionalDouble("machine"),
                    designHours = period.optionalDouble("design"),
                    extraHours = period.optionalDouble("extra"),
                )
                details[courseName] = details[courseName]?.mergeMissing(parsed) ?: parsed
            }
        }
        return details.values.toList()
    }

    private fun parseStudent(value: JSONObject) = StudentProfile(
        name = value.optString("name"),
        studentNo = value.optString("code"),
        internalId = value.optString("id"),
        grade = value.optString("grade"),
        department = value.optString("department"),
        major = value.optString("major"),
        adminClass = value.optString("adminclass"),
    )

    private fun parseDirectCourses(
        root: JSONObject,
        semester: String,
        courseCodes: Map<String, String>,
    ): List<CourseScheduleEntry> {
        val studentTable = root.optJSONArray("studentTableVms")?.optJSONObject(0) ?: return emptyList()
        val activities = studentTable.optJSONArray("activities") ?: return emptyList()
        return buildList {
            for (index in 0 until activities.length()) {
                val activity = activities.optJSONObject(index) ?: continue
                val course = activity.optString("courseName").trim()
                if (course.isBlank()) continue
                val courseCode = activity.optString("courseCode").trim()
                    .ifBlank { activity.optJSONObject("course")?.optString("code").orEmpty().trim() }
                    .ifBlank { courseCodes[course].orEmpty() }
                val weekdayNumber = activity.optInt("weekday", 1)
                val startUnit = activity.optInt("startUnit", 1)
                val endUnit = activity.optInt("endUnit", startUnit)
                val room = activity.optString("room").trim()
                val teacher = activity.optJSONArray("teachers")?.toStringList().orEmpty()
                    .joinToString(",")
                val weeks = activity.optJSONArray("weekIndexes")?.toIntList().orEmpty()
                if (weeks.isEmpty()) continue
                val periods = if (startUnit == endUnit) {
                    "${startUnit}节"
                } else {
                    "${startUnit}-${endUnit}节"
                }
                val time = ClassTimeTable.forPeriods(periods, room)
                add(
                    CourseScheduleEntry(
                        course = course,
                        courseCode = courseCode,
                        teacher = teacher,
                        semester = semester,
                        weeks = formatWeeks(weeks),
                        weekday = weekdayLabel(weekdayNumber),
                        periods = periods,
                        room = room,
                        startTime = time?.start,
                        endTime = time?.end,
                    )
                )
            }
        }.distinctBy {
            listOf(it.courseCode, it.course, it.weeks, it.weekday, it.periods, it.room, it.teacher)
        }
    }

    private fun namedValue(value: Any?): String {
        val objectValue = value as? JSONObject ?: return ""
        return objectValue.optString("nameZh")
            .ifBlank { objectValue.optString("name") }
            .trim()
    }

    private fun courseCodeLookup(
        courseDetails: List<CourseCatalogEntry>,
    ): Map<String, String> = courseDetails
        .filter { it.courseName.isNotBlank() && it.courseCode.isNotBlank() }
        .groupBy { it.courseName.trim() }
        .mapNotNull { (courseName, entries) ->
            entries.map { it.courseCode.trim() }
                .distinct()
                .singleOrNull()
                ?.let { courseName to it }
        }
        .toMap()

    private fun JSONObject.optionalDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else opt(key).toFiniteDoubleOrNull()

    private fun JSONObject.optionalInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else opt(key)?.toString()?.toIntOrNull()

    private fun Any?.toFiniteDoubleOrNull(): Double? =
        toString().toDoubleOrNull()?.takeIf(Double::isFinite)

    private fun Any?.toFiniteDoubleOrZero(): Double = toFiniteDoubleOrNull() ?: 0.0

    private fun CourseCatalogEntry.mergeMissing(fallback: CourseCatalogEntry) = copy(
        courseCode = courseCode.ifBlank { fallback.courseCode },
        courseType = courseType.ifBlank { fallback.courseType },
        examMode = examMode.ifBlank { fallback.examMode },
        openDepartment = openDepartment.ifBlank { fallback.openDepartment },
        teachingFormat = teachingFormat.ifBlank { fallback.teachingFormat },
        credits = credits.takeIf { it > 0.0 } ?: fallback.credits,
        totalHours = totalHours ?: fallback.totalHours,
        teachingWeeks = teachingWeeks ?: fallback.teachingWeeks,
        theoryHours = theoryHours ?: fallback.theoryHours,
        practiceHours = practiceHours ?: fallback.practiceHours,
        focusedPracticeHours = focusedPracticeHours ?: fallback.focusedPracticeHours,
        dispersedPracticeHours = dispersedPracticeHours ?: fallback.dispersedPracticeHours,
        testHours = testHours ?: fallback.testHours,
        experimentHours = experimentHours ?: fallback.experimentHours,
        machineHours = machineHours ?: fallback.machineHours,
        designHours = designHours ?: fallback.designHours,
        extraHours = extraHours ?: fallback.extraHours,
    )

    private fun parseScores(root: JSONObject?): List<ScoreRecord> {
        if (root == null) return emptyList()
        return buildList {
            val semesterIds = root.keys()
            while (semesterIds.hasNext()) {
                val semesterId = semesterIds.next()
                val response = root.optJSONObject(semesterId) ?: continue
                val semesterMap = response.optJSONObject("id2semesters")
                val semesterName = semesterMap?.optJSONObject(semesterId)?.optString("nameZh")
                    .orEmpty()
                    .ifBlank { semesterId }
                val gradesMap = response.optJSONObject("semesterId2studentGrades") ?: continue
                val gradeList = gradesMap.optJSONArray(semesterId) ?: gradesMap.optJSONArray(
                    gradesMap.keys().asSequence().firstOrNull().orEmpty()
                ) ?: continue
                for (index in 0 until gradeList.length()) {
                    val item = gradeList.optJSONObject(index) ?: continue
                    val grade = cleanHtml(item.optString("gaGrade"))
                    add(
                        ScoreRecord(
                            course = item.optString("courseName").trim(),
                            credit = item.optDouble("credits").finiteOrZero(),
                            gradePoint = item.optDouble("gp").finiteOrZero(),
                            grade = grade,
                            semester = item.optString("semesterName").ifBlank { semesterName },
                            evaluated = !grade.contains("评教"),
                        )
                    )
                }
            }
        }.filter { it.course.isNotBlank() }
            .distinctBy { listOf(it.course, it.semester, it.grade, it.credit) }
            .sortedWith(compareByDescending<ScoreRecord> { it.semester }.thenBy { it.course })
    }

    private fun formatWeeks(values: List<Int>): String {
        val weeks = values.distinct().sorted()
        if (weeks.isEmpty()) return ""
        if (weeks.size == 1) return "${weeks.first()}周"
        val consecutive = weeks.zipWithNext().all { (left, right) -> right == left + 1 }
        if (consecutive) return "${weeks.first()}-${weeks.last()}周"
        val stepTwo = weeks.zipWithNext().all { (left, right) -> right == left + 2 }
        if (stepTwo) {
            val parity = if (weeks.first() % 2 == 1) "单" else "双"
            return "${weeks.first()}-${weeks.last()}周($parity)"
        }
        return weeks.joinToString(",") { "${it}周" }
    }

    private fun weekdayLabel(value: Int): String =
        listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
            .getOrElse(value - 1) { "星期一" }

    fun parseExamHtml(html: String): ParsedExams {
        val rowPattern = Regex(
            """<tr\b[^>]*data-finished="(true|false)"[^>]*>(.*?)</tr>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        val cellPattern = Regex("""<td\b[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
        val entries = rowPattern.findAll(html).mapNotNull { match ->
            val finished = match.groupValues[1].equals("true", ignoreCase = true)
            // 已结束的考试同样保留：考试页需要展示历史记录，提醒侧会自行过滤。
            val cells = cellPattern.findAll(match.groupValues[2])
                .map { cleanHtml(it.groupValues[1]) }
                .toList()
            if (cells.size < 2) return@mapNotNull null
            val type = Regex("""class="tag-span[^"]*"[^>]*>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
                .find(match.groupValues[2])
                ?.groupValues
                ?.get(1)
                ?.let(::cleanHtml)
                .orEmpty()
            val time = Regex("""class="time[^"]*"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
                .find(match.groupValues[2])
                ?.groupValues
                ?.get(1)
                ?.let(::cleanHtml)
                .orEmpty()
            val course = cells[1].removeSuffix(type).trim()
            ExamItem(
                time = time.ifBlank { cells[0] },
                location = cells[0].removePrefix(time).trim(),
                course = course,
                type = type,
                status = cells.getOrNull(2).orEmpty()
                    .ifBlank { if (finished) "已结束" else "待考试" },
            )
        }.toList()
        return ParsedExams(html.contains("""id="exams""""), entries)
    }

    private fun parseCourseLine(
        rawLine: String,
        course: String,
        courseCode: String,
        teacher: String,
        semester: String,
    ): CourseScheduleEntry? {
        val line = rawLine.replace("&nbsp;", " ").trim()
        val dayMatch = weekday.find(line) ?: return null
        val periodMatch = periodRange.find(line, dayMatch.range.last + 1) ?: return null
        val periods = periodMatch.value.trim()
        val weeks = line.substring(0, dayMatch.range.first).trim()
        val rest = line.substring(periodMatch.range.last + 1)
            .trim()
            .split(Regex("""\s+"""))
            .filter(String::isNotBlank)
            .filterNot { it.endsWith("校区") }
            .toMutableList()
        val teacherNames = teacher.split(',', '，')
            .map(String::trim)
            .filter(String::isNotBlank)
        val scheduledTeacher = rest.lastOrNull()?.takeIf { candidate ->
            candidate in teacherNames ||
                (teacherNames.isEmpty() && Regex("""[\p{IsHan}·]{2,8}""").matches(candidate))
        }
        if (scheduledTeacher != null && rest.size > 1) {
            rest.removeAt(rest.lastIndex)
        }
        val actualTeacher = scheduledTeacher ?: teacher
        val actualRoom = rest.joinToString(" ").trim()
        val time = ClassTimeTable.forPeriods(periods, actualRoom)
        return CourseScheduleEntry(
            course = course,
            courseCode = courseCode,
            teacher = actualTeacher,
            semester = semester,
            weeks = weeks,
            weekday = dayMatch.value,
            periods = periods,
            room = actualRoom,
            startTime = time?.start,
            endTime = time?.end,
        )
    }

    private fun splitScheduleLines(value: String): List<String> =
        value.replace(Regex("""<[^>]+>"""), "\n")
            .split(lineBreak)
            .map(String::trim)
            .filter(String::isNotBlank)

    private fun looksLikeLocation(value: String): Boolean =
        Regex("""校区|教学楼|教室|楼|[A-Za-z]\d{3,}|座位""").containsMatchIn(value)

    private fun cleanHtml(value: String): String = value
        .replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), " ")
        .replace("<!--", " ")
        .replace("-->", " ")
        .replace(Regex("""<[^>]+>"""), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) add(optString(index).replace(Regex("""\s+"""), " ").trim())
        }.filter(String::isNotBlank)
    }

    private fun JSONArray.toIntList(): List<Int> = buildList {
        for (index in 0 until length()) {
            optInt(index, -1).takeIf { it > 0 }?.let(::add)
        }
    }

    private fun findArray(root: JSONObject, key: String): JSONArray? =
        findValue(root, key) as? JSONArray

    private fun findObject(root: JSONObject, key: String): JSONObject? =
        findValue(root, key) as? JSONObject

    private fun findInt(root: JSONObject, key: String): Int =
        when (val value = findValue(root, key)) {
            is Number -> value.toDouble().takeIf(Double::isFinite)?.toInt() ?: 0
            is String -> value.toIntOrNull() ?: 0
            else -> 0
        }

    private fun findValue(value: Any, key: String, depth: Int = 0): Any? {
        if (depth > 5) return null
        val objectValue = value as? JSONObject ?: return null
        if (objectValue.has(key) && !objectValue.isNull(key)) return objectValue.get(key)
        val keys = objectValue.keys()
        while (keys.hasNext()) {
            val nested = objectValue.optJSONObject(keys.next()) ?: continue
            findValue(nested, key, depth + 1)?.let { return it }
        }
        return null
    }
}

private fun Double.finiteOrZero(): Double = if (isFinite()) this else 0.0

object AcademicRules {
    fun currentWeek(
        semesterStartDate: String?,
        fallbackWeek: Int,
        today: LocalDate = LocalDate.now(),
    ): Int {
        val start = semesterStartDate?.takeIf(String::isNotBlank)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return fallbackWeek
        if (today.isBefore(start)) return 0
        return (ChronoUnit.DAYS.between(start, today) / 7 + 1).toInt()
    }

    fun occursInWeek(weeks: String, currentWeek: Int): Boolean {
        if (currentWeek <= 0) return true
        return weeks.split(',', '，').any { rawToken ->
            val token = rawToken.trim()
            val numbers = Regex("""\d{1,2}""").findAll(token)
                .mapNotNull { it.value.toIntOrNull() }
                .toList()
            if (numbers.isEmpty()) return@any false
            val start = numbers.first()
            val end = numbers.getOrElse(1) { start }
            val parityMatches = when {
                token.contains('单') -> currentWeek % 2 == 1
                token.contains('双') -> currentWeek % 2 == 0
                else -> true
            }
            currentWeek in start..end && parityMatches
        }
    }

    fun periodSpan(periods: String): IntRange? {
        val numbers = Regex("""\d{1,2}""").findAll(periods)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
        val start = numbers.firstOrNull() ?: return null
        val end = numbers.getOrElse(1) { start }
        if (start !in 1..15 || end !in start..15) return null
        return start..end
    }
}

data class ClassTime(val start: String, val end: String)

object ClassTimeTable {
    fun forPeriods(periods: String, room: String): ClassTime? {
        val match = Regex("""(\d{1,2})(?:\s*[~～\-至]\s*(\d{1,2}))?""").find(periods)
            ?: return null
        val from = match.groupValues[1].toIntOrNull() ?: return null
        val to = match.groupValues[2].toIntOrNull() ?: from
        if (from !in 1..15 || to !in from..15) return null
        val category = if (from <= 5 || to <= 5) roomCategory(room) else null
        if ((from <= 5 || to <= 5) && category == null) return null
        val start = when (from) {
            1, 2 -> "08:15"
            3 -> if (category == RoomTimeCategory.D) "10:15" else "09:55"
            4, 5 -> category?.block45Start
            6, 7 -> "13:20"
            8, 9 -> "15:00"
            10, 11 -> "16:35"
            12, 13 -> "18:10"
            14, 15 -> if (from == 14) "19:35" else "20:20"
            else -> null
        } ?: return null
        val end = when (to) {
            1, 2 -> "09:35"
            3 -> category?.period3End
            4 -> category?.period3End
            5 -> category?.block45End
            6, 7 -> "14:40"
            8, 9 -> "16:20"
            10, 11 -> "17:55"
            12, 13 -> "19:30"
            14, 15 -> if (to == 14) "20:15" else "21:00"
            else -> null
        } ?: return null
        return ClassTime(start, end)
    }

    private fun roomCategory(room: String): RoomTimeCategory? {
        val normalized = room.uppercase(Locale.ROOT).replace(" ", "")
        if (normalized.isBlank()) return null
        return when {
            normalized.contains("J301") -> RoomTimeCategory.A
            normalized.contains("J302") -> RoomTimeCategory.B
            normalized.contains("J303") -> RoomTimeCategory.D
            Regex("""(?:^|[^\d])(?:A|F)(?:\d|楼|座|$)""").containsMatchIn(normalized) ->
                RoomTimeCategory.A
            Regex("""(?:^|[^\d])(?:B|C)(?:\d|楼|座|$)""").containsMatchIn(normalized) ->
                RoomTimeCategory.B
            Regex("""(?:^|[^\d])(?:D|E)(?:\d|楼|座|$)""").containsMatchIn(normalized) ->
                RoomTimeCategory.D
            else -> RoomTimeCategory.B
        }
    }

    private enum class RoomTimeCategory(
        val period3End: String,
        val block45Start: String,
        val block45End: String,
    ) {
        A("10:35", "10:40", "12:00"),
        B("11:15", "11:20", "12:00"),
        D("11:35", "11:40", "12:20"),
    }
}
