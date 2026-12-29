package com.sues.campusassistant.model

import com.sues.campusassistant.L10n
import com.sues.campusassistant.R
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

enum class TransactionCategory {
    FOOD,
    WATER,
    ELECTRICITY,
    RECHARGE,
    OTHER,
    ;

    val label: String
        get() = L10n.str(
            when (this) {
                FOOD -> R.string.cat_food
                WATER -> R.string.cat_water
                ELECTRICITY -> R.string.str_0609
                RECHARGE -> R.string.cat_recharge
                OTHER -> R.string.cat_other
            },
        )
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
    val shelfCode: String,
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
    val courseCode: String = "",
)

data class ExamItem(
    val time: String,
    val location: String,
    val course: String,
    val type: String,
    val status: String,
)

/**
 * 教务系统返回的考试状态是中文文案，不能直接用于界面展示或业务判断。
 * 内部保留原始值以兼容缓存，所有筛选与配色都通过语义判断，展示时再本地化。
 */
object ExamStatus {
    const val FINISHED = "已结束"
    const val PENDING = "待考试"

    fun isFinished(status: String): Boolean {
        val value = status.trim()
        return value == FINISHED || value.equals("Finished", ignoreCase = true) ||
            value.equals("Ended", ignoreCase = true)
    }

    fun isPending(status: String): Boolean {
        val value = status.trim()
        return value == PENDING || value == "待考" || value == "未开始" ||
            value.equals("Upcoming", ignoreCase = true) ||
            value.equals("Scheduled", ignoreCase = true)
    }
}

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

/** 教务系统里可选的一个学期：id 用于请求，name 用于展示，startDate 决定周次。 */
data class AcademicTerm(
    val id: String,
    val name: String,
    val startDate: String = "",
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
    /** 教务系统提供的全部学期，按新到旧排列。 */
    val terms: List<AcademicTerm> = emptyList(),
    /** 已同步过的历史学期课表，key 为 [AcademicTerm.id]。 */
    val coursesByTerm: Map<String, List<CourseScheduleEntry>> = emptyMap(),
    /** 教务系统认定的"当前学期"，课表页默认展示它。 */
    val currentTermId: String = "",
    /** 已同步过的历史学期考试，key 为 [AcademicTerm.id]。 */
    val examsByTerm: Map<String, List<ExamItem>> = emptyMap(),
)

enum class LearningItemKind {
    HOMEWORK,
    EXAM,
    SIGN_IN,
    ;

    val label: String
        get() = L10n.str(
            when (this) {
                HOMEWORK -> R.string.kind_learning_homework
                EXAM -> R.string.kind_learning_exam
                SIGN_IN -> R.string.kind_learning_signin
            },
        )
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

data class UjingSession(
    val token: String,
    val phone: String,
    val savedAt: Long,
)

data class LaundryOrder(
    val orderId: String,
    val status: Int,
    val statusRemark: String,
    val workMinutes: Int,
    val remainSeconds: Int,
    val washStartTime: String?,
    val createAt: String?,
    val deviceNo: String?,
    val storeName: String?,
    val deviceTypeId: Int? = null,
    val deviceTypeName: String? = null,
    val fetchedAt: Long,
) {
    val running: Boolean get() = status == 40
    val kind: UjingUsageKind
        get() {
            val name = deviceTypeName.orEmpty()
            return when {
                deviceTypeId in DRYER_DEVICE_TYPES ||
                    listOf("烘干", "干衣").any(name::contains) -> UjingUsageKind.DRY
                deviceTypeId in WASHER_DEVICE_TYPES ||
                    listOf("洗衣", "波轮", "滚筒", "洗鞋").any(name::contains) ->
                    UjingUsageKind.WASH
                else -> UjingUsageKind.OTHER
            }
        }
    val completionTitle: String
        get() = L10n.str(
            when (kind) {
                UjingUsageKind.DRY -> R.string.str_0610
                UjingUsageKind.WASH -> R.string.str_0611
                else -> R.string.str_0612
            },
        )

    private companion object {
        val WASHER_DEVICE_TYPES = setOf(1, 2, 4, 8, 9, 11, 12)
        val DRYER_DEVICE_TYPES = setOf(3, 6, 10, 13)
    }
}

enum class UjingUsageKind {
    WASH,
    DRY,
    WATER,
    OTHER,
    ;

    val label: String
        get() = L10n.str(
            when (this) {
                WASH -> R.string.kind_ujing_wash
                DRY -> R.string.kind_ujing_dry
                WATER -> R.string.kind_ujing_water
                OTHER -> R.string.kind_ujing_other
            },
        )
}

data class UjingUsageRecord(
    val id: String,
    val kind: UjingUsageKind,
    val title: String,
    val storeName: String?,
    val createdAt: Long,
    val statusText: String,
    val amount: BigDecimal?,
    val amountUnit: String,
) {
    val isCurrencyAmount: Boolean
        get() {
            val unit = amountUnit.trim()
            return unit == "元" || unit == "¥" || unit == "￥" ||
                unit.equals("CNY", ignoreCase = true)
        }

    val amountText: String?
        get() = amount?.let {
            if (isCurrencyAmount) "¥${it.setScale(2, java.math.RoundingMode.HALF_UP)}"
            else "$it$amountUnit"
        }
}
