package com.sues.campusassistant.data

import android.content.Context
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.AcademicTerm
import com.sues.campusassistant.model.CourseCatalogEntry
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.StudentProfile
import org.json.JSONArray
import org.json.JSONObject

class AcademicStore(context: Context) {
    private val preferences = context.getSharedPreferences("academic", Context.MODE_PRIVATE)

    @Synchronized
    fun read(): AcademicSnapshot? {
        val raw = preferences.getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            AcademicSnapshot(
                semester = root.optString("semester"),
                currentWeek = root.optInt("currentWeek"),
                courses = root.optJSONArray("courses")?.mapObjects(::courseFromJson).orEmpty(),
                exams = root.optJSONArray("exams")?.mapObjects(::examFromJson).orEmpty(),
                fetchedAt = root.optLong("fetchedAt"),
                semesterStartDate = root.optString("semesterStartDate"),
                student = root.optJSONObject("student")?.let(::studentFromJson),
                scores = root.optJSONArray("scores")?.mapObjects(::scoreFromJson).orEmpty(),
                courseDetails = root.optJSONArray("courseDetails")
                    ?.mapObjects(::courseDetailFromJson)
                    .orEmpty(),
                terms = root.optJSONArray("terms")?.mapObjects(::termFromJson).orEmpty(),
                coursesByTerm = root.optJSONObject("coursesByTerm").let { map ->
                    if (map == null) {
                        emptyMap()
                    } else {
                        map.keys().asSequence().associateWith { key ->
                            map.optJSONArray(key)?.mapObjects(::courseFromJson).orEmpty()
                        }
                    }
                },
                currentTermId = root.optString("currentTermId"),
                examsByTerm = root.optJSONObject("examsByTerm").let { map ->
                    if (map == null) {
                        emptyMap()
                    } else {
                        map.keys().asSequence().associateWith { key ->
                            map.optJSONArray(key)?.mapObjects(::examFromJson).orEmpty()
                        }
                    }
                },
            )
        }.getOrNull()
    }

    @Synchronized
    fun write(snapshot: AcademicSnapshot) {
        val root = JSONObject()
            .put("semester", snapshot.semester)
            .put("currentWeek", snapshot.currentWeek)
            .put("semesterStartDate", snapshot.semesterStartDate)
            .put("courses", JSONArray().apply {
                snapshot.courses.forEach { put(courseToJson(it)) }
            })
            .put("exams", JSONArray().apply {
                snapshot.exams.forEach { put(examToJson(it)) }
            })
            .put("student", snapshot.student?.let(::studentToJson) ?: JSONObject.NULL)
            .put("scores", JSONArray().apply {
                snapshot.scores.forEach { put(scoreToJson(it)) }
            })
            .put("courseDetails", JSONArray().apply {
                snapshot.courseDetails.forEach { put(courseDetailToJson(it)) }
            })
            .put("fetchedAt", snapshot.fetchedAt)
            .put("terms", JSONArray().apply {
                snapshot.terms.forEach { put(termToJson(it)) }
            })
            .put("coursesByTerm", JSONObject().apply {
                snapshot.coursesByTerm.forEach { (termId, entries) ->
                    put(termId, JSONArray().apply { entries.forEach { put(courseToJson(it)) } })
                }
            })
            .put("currentTermId", snapshot.currentTermId)
            .put("examsByTerm", JSONObject().apply {
                snapshot.examsByTerm.forEach { (termId, entries) ->
                    put(termId, JSONArray().apply { entries.forEach { put(examToJson(it)) } })
                }
            })
        preferences.edit().putString(KEY_SNAPSHOT, root.toString()).apply()
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().apply()
    }

    private fun termToJson(value: AcademicTerm) = JSONObject()
        .put("id", value.id)
        .put("name", value.name)
        .put("startDate", value.startDate)

    private fun termFromJson(value: JSONObject) = AcademicTerm(
        id = value.optString("id"),
        name = value.optString("name"),
        startDate = value.optString("startDate"),
    )

    private fun courseToJson(value: CourseScheduleEntry) = JSONObject()        .put("course", value.course)
        .put("teacher", value.teacher)
        .put("semester", value.semester)
        .put("weeks", value.weeks)
        .put("weekday", value.weekday)
        .put("periods", value.periods)
        .put("room", value.room)
        .put("startTime", value.startTime ?: "")
        .put("endTime", value.endTime ?: "")
        .put("courseCode", value.courseCode)

    private fun courseFromJson(value: JSONObject) = CourseScheduleEntry(
        course = value.optString("course"),
        teacher = value.optString("teacher"),
        semester = value.optString("semester"),
        weeks = value.optString("weeks"),
        weekday = value.optString("weekday"),
        periods = value.optString("periods"),
        room = value.optString("room"),
        startTime = value.optString("startTime").takeIf(String::isNotBlank),
        endTime = value.optString("endTime").takeIf(String::isNotBlank),
        courseCode = value.optString("courseCode"),
    )

    private fun examToJson(value: ExamItem) = JSONObject()
        .put("time", value.time)
        .put("location", value.location)
        .put("course", value.course)
        .put("type", value.type)
        .put("status", value.status)

    private fun examFromJson(value: JSONObject) = ExamItem(
        time = value.optString("time"),
        location = value.optString("location"),
        course = value.optString("course"),
        type = value.optString("type"),
        status = value.optString("status"),
    )

    private fun studentToJson(value: StudentProfile) = JSONObject()
        .put("name", value.name)
        .put("studentNo", value.studentNo)
        .put("internalId", value.internalId)
        .put("grade", value.grade)
        .put("department", value.department)
        .put("major", value.major)
        .put("adminClass", value.adminClass)

    private fun studentFromJson(value: JSONObject) = StudentProfile(
        name = value.optString("name"),
        studentNo = value.optString("studentNo"),
        internalId = value.optString("internalId"),
        grade = value.optString("grade"),
        department = value.optString("department"),
        major = value.optString("major"),
        adminClass = value.optString("adminClass"),
    )

    private fun scoreToJson(value: ScoreRecord) = JSONObject()
        .put("course", value.course)
        .put("credit", value.credit)
        .put("gradePoint", value.gradePoint)
        .put("grade", value.grade)
        .put("semester", value.semester)
        .put("evaluated", value.evaluated)

    private fun scoreFromJson(value: JSONObject) = ScoreRecord(
        course = value.optString("course"),
        credit = value.optDouble("credit"),
        gradePoint = value.optDouble("gradePoint"),
        grade = value.optString("grade"),
        semester = value.optString("semester"),
        evaluated = value.optBoolean("evaluated", true),
    )

    private fun courseDetailToJson(value: CourseCatalogEntry) = JSONObject()
        .put("courseName", value.courseName)
        .put("courseCode", value.courseCode)
        .put("courseType", value.courseType)
        .put("examMode", value.examMode)
        .put("openDepartment", value.openDepartment)
        .put("teachingFormat", value.teachingFormat)
        .put("credits", value.credits)
        .put("totalHours", value.totalHours ?: JSONObject.NULL)
        .put("teachingWeeks", value.teachingWeeks ?: JSONObject.NULL)
        .put("theoryHours", value.theoryHours ?: JSONObject.NULL)
        .put("practiceHours", value.practiceHours ?: JSONObject.NULL)
        .put("focusedPracticeHours", value.focusedPracticeHours ?: JSONObject.NULL)
        .put("dispersedPracticeHours", value.dispersedPracticeHours ?: JSONObject.NULL)
        .put("testHours", value.testHours ?: JSONObject.NULL)
        .put("experimentHours", value.experimentHours ?: JSONObject.NULL)
        .put("machineHours", value.machineHours ?: JSONObject.NULL)
        .put("designHours", value.designHours ?: JSONObject.NULL)
        .put("extraHours", value.extraHours ?: JSONObject.NULL)

    private fun courseDetailFromJson(value: JSONObject) = CourseCatalogEntry(
        courseName = value.optString("courseName"),
        courseCode = value.optString("courseCode"),
        courseType = value.optString("courseType"),
        examMode = value.optString("examMode"),
        openDepartment = value.optString("openDepartment"),
        teachingFormat = value.optString("teachingFormat"),
        credits = value.optDouble("credits"),
        totalHours = value.nullableDouble("totalHours"),
        teachingWeeks = value.nullableInt("teachingWeeks"),
        theoryHours = value.nullableDouble("theoryHours"),
        practiceHours = value.nullableDouble("practiceHours"),
        focusedPracticeHours = value.nullableDouble("focusedPracticeHours"),
        dispersedPracticeHours = value.nullableDouble("dispersedPracticeHours"),
        testHours = value.nullableDouble("testHours"),
        experimentHours = value.nullableDouble("experimentHours"),
        machineHours = value.nullableDouble("machineHours"),
        designHours = value.nullableDouble("designHours"),
        extraHours = value.nullableDouble("extraHours"),
    )

    private fun JSONObject.nullableDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else opt(key)?.toString()?.toDoubleOrNull()

    private fun JSONObject.nullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else opt(key)?.toString()?.toIntOrNull()

    private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        buildList {
            for (index in 0 until length()) optJSONObject(index)?.let { add(transform(it)) }
        }

    companion object {
        private const val KEY_SNAPSHOT = "snapshot-v1"
    }
}
