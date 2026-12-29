package com.sues.campusassistant.ui.home

import android.content.res.Resources
import com.sues.campusassistant.LaundryReminderScheduler
import com.sues.campusassistant.R
import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.data.AcademicSchedule
import com.sues.campusassistant.data.ClassTimeTable
import com.sues.campusassistant.data.CourseOccurrence
import com.sues.campusassistant.data.ExamOccurrence
import com.sues.campusassistant.data.ExpressParcelSections
import com.sues.campusassistant.data.expressParcelSections
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ExamStatus
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId

/** 首页更新时间文本的纯分类结果；显示文案由资源按当前语言提供。 */
internal sealed interface UpdatedLabelState {
    data class MinutesAgo(val minutes: Long) : UpdatedLabelState
    data class At(val formatted: String) : UpdatedLabelState
    data object Never : UpdatedLabelState
    data object JustNow : UpdatedLabelState
}

/**
 * 组件派生数据的唯一来源。首页正文与添加面板预览都调用这里，
 * 不复制近似逻辑；全部为纯函数，可在单元测试中直接验证。
 */
object HomeWidgetSelectors {

    fun nextCourse(snapshot: AcademicSnapshot?, nowMillis: Long): CourseOccurrence? =
        AcademicSchedule.nextCourse(snapshot, localDateTimeOf(nowMillis))

    fun courseStartMillis(course: CourseOccurrence): Long =
        course.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun courseWeekLabel(
        snapshot: AcademicSnapshot,
        nowMillis: Long,
        res: Resources,
    ): String {
        val week = AcademicRules.currentWeek(
            snapshot.semesterStartDate,
            snapshot.currentWeek,
            localDateTimeOf(nowMillis).toLocalDate(),
        )
        return res.getString(R.string.widget_week, week)
    }

    fun courseTimeLabel(
        course: CourseOccurrence,
        nowMillis: Long,
        res: Resources,
    ): String {
        val classTime = ClassTimeTable.forPeriods(course.entry.periods, course.entry.room)
        return listOfNotNull(
            relativeDateLabel(course.date, localDateTimeOf(nowMillis).toLocalDate(), res),
            classTime?.let { "${it.start}–${it.end}" },
            course.entry.periods,
        ).joinToString(" · ")
    }

    fun activeLearning(
        items: List<LearningItem>,
        nowMillis: Long = 0L,
    ): List<LearningItem> =
        items.filter {
            it.active && (
                it.kind == LearningItemKind.HOMEWORK || it.kind == LearningItemKind.SIGN_IN
                ) && (it.eventAt == null || it.eventAt > nowMillis)
        }.sortedBy { it.eventAt ?: Long.MAX_VALUE }

    /** 紧凑组件轮换的三类候选：最近作业、进行中签到、最近考试。 */
    fun learningCandidates(
        items: List<LearningItem>,
        nowMillis: Long,
    ): List<LearningItem> {
        val upcoming = items.filter {
            it.active && (it.eventAt == null || it.eventAt > nowMillis)
        }
        val homework = upcoming
            .filter { it.kind == LearningItemKind.HOMEWORK }
            .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
        val signIn = upcoming
            .filter { it.kind == LearningItemKind.SIGN_IN }
            .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
        val exam = upcoming
            .filter { it.kind == LearningItemKind.EXAM }
            .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
        return listOfNotNull(homework, signIn, exam)
    }

    fun learningHomeworkCount(items: List<LearningItem>, nowMillis: Long = 0L): Int =
        items.count {
            it.kind == LearningItemKind.HOMEWORK &&
                it.active &&
                (it.eventAt == null || it.eventAt > nowMillis)
        }

    fun learningSignInCount(items: List<LearningItem>, nowMillis: Long = 0L): Int =
        items.count {
            it.kind == LearningItemKind.SIGN_IN &&
                it.active &&
                (it.eventAt == null || it.eventAt > nowMillis)
        }

    fun learningExamCount(items: List<LearningItem>, nowMillis: Long = 0L): Int =
        items.count {
            it.kind == LearningItemKind.EXAM &&
                it.active &&
                (it.eventAt == null || it.eventAt > nowMillis)
        }

    fun upcomingExams(exams: List<ExamItem>, nowMillis: Long): List<ExamOccurrence> {
        val now = localDateTimeOf(nowMillis)
        return exams.asSequence()
            .filter { !ExamStatus.isFinished(it.status) }
            .mapNotNull(AcademicSchedule::examOccurrence)
            .filter { it.startsAt >= now }
            .sortedBy { it.startsAt }
            .toList()
    }

    fun examStartMillis(exam: ExamOccurrence): Long =
        exam.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun currentSemesterScores(snapshot: AcademicSnapshot?): List<ScoreRecord> =
        snapshot?.scores.orEmpty().filter { it.semester == snapshot?.semester.orEmpty() }

    fun monthStartMillis(nowMillis: Long): Long =
        localDateTimeOf(nowMillis).toLocalDate()
            .withDayOfMonth(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    fun monthlyLaundryRecords(
        history: List<UjingUsageRecord>,
        nowMillis: Long,
    ): List<UjingUsageRecord> {
        val monthStart = monthStartMillis(nowMillis)
        return history.filter { it.createdAt >= monthStart && it.isCurrencyAmount }
    }

    fun monthlyLaundrySpend(records: List<UjingUsageRecord>): BigDecimal =
        records.mapNotNull(UjingUsageRecord::amount).fold(BigDecimal.ZERO, BigDecimal::add)

    fun monthlyLaundryCount(
        history: List<UjingUsageRecord>,
        kind: UjingUsageKind,
        nowMillis: Long,
    ): Int {
        val monthStart = monthStartMillis(nowMillis)
        return history.count { it.createdAt >= monthStart && it.kind == kind }
    }

    fun monthlyLaundryKindTotal(
        history: List<UjingUsageRecord>,
        kind: UjingUsageKind,
        nowMillis: Long,
    ): BigDecimal {
        val monthStart = monthStartMillis(nowMillis)
        return history.filter {
            it.createdAt >= monthStart && it.kind == kind && it.isCurrencyAmount
        }.mapNotNull(UjingUsageRecord::amount).fold(BigDecimal.ZERO, BigDecimal::add)
    }

    fun latestLaundryRecord(history: List<UjingUsageRecord>): UjingUsageRecord? =
        history.maxByOrNull(UjingUsageRecord::createdAt)

    /** 运行中订单剩余秒数，与 U净页面和提醒调度使用同一预估结束时刻。 */
    fun laundryRemainingSeconds(order: LaundryOrder, nowMillis: Long): Int {
        val estimatedEnd = LaundryReminderScheduler.finishAtMillis(order)
        return when {
            order.remainSeconds > 0 ->
                (order.remainSeconds - (nowMillis - order.fetchedAt).coerceAtLeast(0) / 1_000)
                    .coerceAtLeast(0L).toInt()
            estimatedEnd != null -> ((estimatedEnd - nowMillis).coerceAtLeast(0) / 1_000).toInt()
            else -> 0
        }
    }

    fun expressSections(parcels: List<ExpressParcel>, nowMillis: Long): ExpressParcelSections =
        expressParcelSections(parcels, nowMillis)

    fun money(value: BigDecimal): String = value.setScale(2, RoundingMode.HALF_UP).toPlainString()

    fun lastUpdatedLabel(fetchedAt: Long, nowMillis: Long, res: Resources): String =
        when (val state = lastUpdatedState(fetchedAt, nowMillis)) {
            UpdatedLabelState.Never -> res.getString(R.string.widget_not_updated)
            UpdatedLabelState.JustNow -> res.getString(R.string.widget_updated_just_now)
            is UpdatedLabelState.MinutesAgo ->
                res.getString(R.string.widget_updated_minutes_ago, state.minutes)
            is UpdatedLabelState.At ->
                res.getString(R.string.widget_updated_at, state.formatted)
        }

    internal fun lastUpdatedState(fetchedAt: Long, nowMillis: Long): UpdatedLabelState {
        if (fetchedAt <= 0L) return UpdatedLabelState.Never
        val minutes = ((nowMillis - fetchedAt).coerceAtLeast(0)) / 60_000
        return when {
            minutes < 1 -> UpdatedLabelState.JustNow
            minutes < 60 -> UpdatedLabelState.MinutesAgo(minutes)
            else -> UpdatedLabelState.At(formatMonthDayTime(fetchedAt))
        }
    }
}
