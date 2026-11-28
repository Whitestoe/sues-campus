package com.sues.campusassistant.model

import java.math.BigDecimal

data class PerfectCampusSession(
    val deviceId: String,
    val sessionId: String,
    val appKey: String,
    val phone: String,
    val studentNo: String?,
    val schoolCustomerId: String?,
    val savedAt: Long,
)

enum class TransactionCategory(val label: String) {
    FOOD("饮食"),
    WATER("水费"),
    ELECTRICITY("充值电费"),
    RECHARGE("充值"),
    OTHER("其他"),
}

data class CardTransaction(
    val time: String,
    val place: String,
    val amount: BigDecimal?,
    val category: TransactionCategory,
    val isExpense: Boolean,
)

data class CampusCard(
    val balance: BigDecimal,
    val cardNumber: String?,
    val expiresOn: String?,
    val transactions: List<CardTransaction>,
    val fetchedAt: Long,
)

data class ElectricityReading(
    val roomName: String?,
    val remaining: String,
    val fetchedAt: Long,
)

data class ExpressParcel(
    val id: String,
    val courier: String,
    val pickupCode: String,
    val location: String,
    val deadline: String,
    val receivedAt: Long,
    val source: String,
    val picked: Boolean = false,
)

data class CourseScheduleEntry(
    val course: String,
    val teacher: String,
    val semester: String,
    val weeks: String,
    val weekday: String,
    val periods: String,
    val room: String,
    val startTime: String?,
    val endTime: String?,
)

data class ExamItem(
    val time: String,
    val location: String,
    val course: String,
    val type: String,
    val status: String,
)

data class StudentProfile(
    val name: String,
    val studentNo: String,
    val internalId: String,
    val grade: String,
    val department: String,
    val major: String,
    val adminClass: String,
)

data class ScoreRecord(
    val course: String,
    val credit: Double,
    val gradePoint: Double,
    val grade: String,
    val semester: String,
    val evaluated: Boolean,
)

data class CourseCatalogEntry(
    val courseName: String,
    val courseCode: String = "",
    val courseType: String = "",
    val examMode: String = "",
    val openDepartment: String = "",
    val teachingFormat: String = "",
    val credits: Double = 0.0,
    val totalHours: Double? = null,
    val teachingWeeks: Int? = null,
    val theoryHours: Double? = null,
    val practiceHours: Double? = null,
    val focusedPracticeHours: Double? = null,
    val dispersedPracticeHours: Double? = null,
    val testHours: Double? = null,
    val experimentHours: Double? = null,
    val machineHours: Double? = null,
    val designHours: Double? = null,
    val extraHours: Double? = null,
)

data class AcademicSnapshot(
    val semester: String,
    val currentWeek: Int,
    val courses: List<CourseScheduleEntry>,
    val exams: List<ExamItem>,
    val fetchedAt: Long,
    val semesterStartDate: String = "",
    val student: StudentProfile? = null,
    val scores: List<ScoreRecord> = emptyList(),
    val courseDetails: List<CourseCatalogEntry> = emptyList(),
)

enum class LearningItemKind(val label: String) {
    HOMEWORK("作业"),
    EXAM("考试"),
    SIGN_IN("签到"),
}

data class LearningItem(
    val id: String,
    val kind: LearningItemKind,
    val title: String,
    val course: String,
    val status: String,
    val detail: String = "",
    val url: String = "",
    val active: Boolean = false,
    val eventAt: Long? = null,
)

data class LearningSnapshot(
    val displayName: String = "",
    val items: List<LearningItem> = emptyList(),
    val fetchedAt: Long = 0L,
)
