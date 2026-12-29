package com.sues.campusassistant.data

import android.content.Context
import android.util.Log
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

    fun readResult(): CacheReadResult<AcademicSnapshot> = synchronized(lock) {
        val stored = preferences.getString(KEY_SNAPSHOT, null)
        val encrypted = stored?.let(LocalCacheCrypto::isEncrypted) == true
        val result = cacheRead(stored != null) {
            val raw = if (encrypted) LocalCacheCrypto.decrypt(stored!!) else stored!!
            parseAcademicSnapshot(raw)
        }
        if (result is CacheReadResult.Corrupt) {
            Log.w(TAG, "Ignoring unreadable academic cache", result.cause)
        } else if (result is CacheReadResult.Ok && stored != null && !encrypted) {
            // 旧版本明文缓存：解析成功后立即加密覆盖，避免个人课表/成绩长期明文落盘。
            runCatching {
                preferences.edit()
                    .putString(KEY_SNAPSHOT, LocalCacheCrypto.encrypt(stored))
                    .apply()
            }.onFailure { Log.w(TAG, "Failed to encrypt academic cache", it) }
        }
        result
    }

    fun read(): AcademicSnapshot? = synchronized(lock) { readResult().valueOrNull() }

    fun write(snapshot: AcademicSnapshot) = synchronized(lock) {
        val safe = snapshot.sanitizedForStorage()
        val root = JSONObject()
            .put("semester", safe.semester)
            .put("currentWeek", safe.currentWeek)
            .put("semesterStartDate", safe.semesterStartDate)
            .put("courses", JSONArray().apply {
                safe.courses.forEach { put(courseToJson(it)) }
            })
            .put("exams", JSONArray().apply {
                safe.exams.forEach { put(examToJson(it)) }
            })
            .put("student", safe.student?.let(::studentToJson) ?: JSONObject.NULL)
            .put("scores", JSONArray().apply {
                safe.scores.forEach { put(scoreToJson(it)) }
            })
            .put("courseDetails", JSONArray().apply {
                safe.courseDetails.forEach { put(courseDetailToJson(it)) }
            })
            .put("fetchedAt", safe.fetchedAt)
            .put("terms", JSONArray().apply {
                safe.terms.forEach { put(termToJson(it)) }
            })
            .put("coursesByTerm", JSONObject().apply {
                safe.coursesByTerm.forEach { (termId, entries) ->
                    put(termId, JSONArray().apply { entries.forEach { put(courseToJson(it)) } })
                }
            })
            .put("currentTermId", safe.currentTermId)
            .put("examsByTerm", JSONObject().apply {
                safe.examsByTerm.forEach { (termId, entries) ->
                    put(termId, JSONArray().apply { entries.forEach { put(examToJson(it)) } })
                }
            })
        preferences.edit()
            .putString(KEY_SNAPSHOT, LocalCacheCrypto.encrypt(root.toString()))
            .apply()
    }

    fun clear() = synchronized(lock) {
        preferences.edit().clear().apply()
    }

    private fun termToJson(value: AcademicTerm) = JSONObject()
        .put("id", value.id)
        .put("name", value.name)
        .put("startDate", value.startDate)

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

    private fun examToJson(value: ExamItem) = JSONObject()
        .put("time", value.time)
        .put("location", value.location)
        .put("course", value.course)
        .put("type", value.type)
        .put("status", value.status)

    private fun studentToJson(value: StudentProfile) = JSONObject()
        .put("name", value.name)
        .put("studentNo", value.studentNo)
        .put("internalId", value.internalId)
        .put("grade", value.grade)
        .put("department", value.department)
        .put("major", value.major)
        .put("adminClass", value.adminClass)

    private fun scoreToJson(value: ScoreRecord): JSONObject {
        val safe = value.sanitizedAcademic()
        return JSONObject()
            .put("course", safe.course)
            .put("credit", safe.credit)
            .put("gradePoint", safe.gradePoint)
            .put("grade", safe.grade)
            .put("semester", safe.semester)
            .put("evaluated", safe.evaluated)
    }

    private fun courseDetailToJson(value: CourseCatalogEntry): JSONObject {
        val safe = value.sanitizedAcademic()
        return JSONObject()
            .put("courseName", safe.courseName)
            .put("courseCode", safe.courseCode)
            .put("courseType", safe.courseType)
            .put("examMode", safe.examMode)
            .put("openDepartment", safe.openDepartment)
            .put("teachingFormat", safe.teachingFormat)
            .put("credits", safe.credits)
            .put("totalHours", safe.totalHours ?: JSONObject.NULL)
            .put("teachingWeeks", safe.teachingWeeks ?: JSONObject.NULL)
            .put("theoryHours", safe.theoryHours ?: JSONObject.NULL)
            .put("practiceHours", safe.practiceHours ?: JSONObject.NULL)
            .put("focusedPracticeHours", safe.focusedPracticeHours ?: JSONObject.NULL)
            .put("dispersedPracticeHours", safe.dispersedPracticeHours ?: JSONObject.NULL)
            .put("testHours", safe.testHours ?: JSONObject.NULL)
            .put("experimentHours", safe.experimentHours ?: JSONObject.NULL)
            .put("machineHours", safe.machineHours ?: JSONObject.NULL)
            .put("designHours", safe.designHours ?: JSONObject.NULL)
            .put("extraHours", safe.extraHours ?: JSONObject.NULL)
    }

    companion object {
        private const val TAG = "AcademicStore"
        private const val KEY_SNAPSHOT = "snapshot-v1"
        // 进程内所有实例共享锁：ViewModel 与 WebView Activity 会同时持有不同的 AcademicStore。
        private val lock = Any()
    }
}

internal fun parseAcademicSnapshot(raw: String): AcademicSnapshot {
    val root = JSONObject(raw)
    return AcademicSnapshot(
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
}

private fun termFromJson(value: JSONObject) = AcademicTerm(
    id = value.optString("id"),
    name = value.optString("name"),
    startDate = value.optString("startDate"),
)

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

private fun examFromJson(value: JSONObject) = ExamItem(
    time = value.optString("time"),
    location = value.optString("location"),
    course = value.optString("course"),
    type = value.optString("type"),
    status = value.optString("status"),
)

private fun studentFromJson(value: JSONObject) = StudentProfile(
    name = value.optString("name"),
    studentNo = value.optString("studentNo"),
    internalId = value.optString("internalId"),
    grade = value.optString("grade"),
    department = value.optString("department"),
    major = value.optString("major"),
    adminClass = value.optString("adminClass"),
)

private fun scoreFromJson(value: JSONObject) = ScoreRecord(
    course = value.optString("course"),
    credit = value.optDouble("credit"),
    gradePoint = value.optDouble("gradePoint"),
    grade = value.optString("grade"),
    semester = value.optString("semester"),
    evaluated = value.optBoolean("evaluated", true),
).sanitizedAcademic()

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
).sanitizedAcademic()

private fun JSONObject.nullableDouble(key: String): Double? =
    if (!has(key) || isNull(key)) null else
        opt(key)?.toString()?.toDoubleOrNull()?.finiteAcademicOrNull()

private fun JSONObject.nullableInt(key: String): Int? =
    if (!has(key) || isNull(key)) null else opt(key)?.toString()?.toIntOrNull()

private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
    buildList {
        for (index in 0 until length()) optJSONObject(index)?.let { add(transform(it)) }
    }

internal fun Double.finiteAcademicOrZero(): Double = if (isFinite()) this else 0.0

internal fun Double?.finiteAcademicOrNull(): Double? = this?.takeIf(Double::isFinite)

internal fun ScoreRecord.sanitizedAcademic(): ScoreRecord = copy(
    credit = credit.finiteAcademicOrZero(),
    gradePoint = gradePoint.finiteAcademicOrZero(),
)

internal fun CourseCatalogEntry.sanitizedAcademic(): CourseCatalogEntry = copy(
    credits = credits.finiteAcademicOrZero(),
    totalHours = totalHours.finiteAcademicOrNull(),
    theoryHours = theoryHours.finiteAcademicOrNull(),
    practiceHours = practiceHours.finiteAcademicOrNull(),
    focusedPracticeHours = focusedPracticeHours.finiteAcademicOrNull(),
    dispersedPracticeHours = dispersedPracticeHours.finiteAcademicOrNull(),
    testHours = testHours.finiteAcademicOrNull(),
    experimentHours = experimentHours.finiteAcademicOrNull(),
    machineHours = machineHours.finiteAcademicOrNull(),
    designHours = designHours.finiteAcademicOrNull(),
    extraHours = extraHours.finiteAcademicOrNull(),
)

/** 落盘前再兜底一次：即使调用方构造了含 NaN/Infinity 的模型也不让整包 JSON 写入失败。 */
internal fun AcademicSnapshot.sanitizedForStorage(): AcademicSnapshot = copy(
    scores = scores.map { it.sanitizedAcademic() },
    courseDetails = courseDetails.map { it.sanitizedAcademic() },
)
