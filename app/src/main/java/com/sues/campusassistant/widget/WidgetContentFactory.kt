package com.sues.campusassistant.widget

import com.sues.campusassistant.data.AcademicSchedule
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object WidgetContentFactory {
    private val dateTimeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    fun select(
        kind: WidgetKind,
        academic: AcademicSnapshot?,
        learning: LearningSnapshot?,
        card: CampusCard?,
        now: LocalDateTime,
        nowMillis: Long,
        large: Boolean,
    ): WidgetContent = when (kind) {
        WidgetKind.NEXT_CLASS -> nextClass(academic, now, large)
        WidgetKind.EXAMS -> exams(academic, now)
        WidgetKind.LEARNING -> learning(learning, nowMillis, large)
        WidgetKind.CAMPUS_CARD -> campusCard(card, large)
    }

    fun learning(snapshot: LearningSnapshot?, nowMillis: Long, large: Boolean): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.LEARNING.title,
                primary = "暂无学习通缓存",
                secondary = "更新学习通后显示",
                detail = "打开学习通页面完成同步",
            )
        }
        val upcoming = snapshot.items.filter {
            it.active && (it.eventAt == null || it.eventAt > nowMillis)
        }.sortedBy { it.eventAt ?: Long.MAX_VALUE }
        val first = upcoming.firstOrNull() ?: return WidgetContent(
            title = WidgetKind.LEARNING.title,
            badge = "0 项待办",
            primary = "暂无即将到期事项",
            secondary = "当前没有待处理事项",
            detail = "新的作业或签到会自动显示",
        )
        if (large) {
            return WidgetContent(
                title = WidgetKind.LEARNING.title,
                badge = first.kind.label,
                primary = "${upcoming.size} 项待办",
                secondary = "最近 · ${first.title.ifBlank { first.kind.label }}",
                tertiary = learningTime(first),
                detail = upcoming.getOrNull(1)?.let {
                    "随后 · ${it.kind.label} · ${it.title.ifBlank { it.kind.label }}"
                }.orEmpty(),
            )
        }
        return WidgetContent(
            title = WidgetKind.LEARNING.title,
            badge = "${upcoming.size} 项待办",
            primary = first.title.ifBlank { first.kind.label },
            secondary = first.course.ifBlank { first.status },
            tertiary = learningTime(first),
            detail = "共 ${upcoming.size} 项待办",
        )
    }

    fun campusCard(card: CampusCard?, large: Boolean): WidgetContent {
        if (card == null) {
            return WidgetContent(
                title = WidgetKind.CAMPUS_CARD.title,
                primary = "暂无校园卡缓存",
                secondary = "更新校园卡后显示余额与交易",
                detail = "请先在账户页登录完美校园",
            )
        }
        val transactions = card.transactions
        val latest = transactions.firstOrNull()
        return WidgetContent(
            title = WidgetKind.CAMPUS_CARD.title,
            badge = "余额 · 元",
            primary = "¥ ${money(card.balance)}",
            secondary = latest?.let(::transactionLabel) ?: "暂无最近交易",
            tertiary = latest?.time.orEmpty().ifBlank {
                if (latest == null) "当前没有交易记录" else ""
            },
            detail = if (large) {
                transactions.getOrNull(1)?.let {
                    "上一笔 · ${transactionLabel(it)} ${it.time}".trim()
                }.orEmpty().ifBlank { "本月 ${transactions.size} 笔交易" }
            } else {
                "本月 ${transactions.size} 笔交易"
            },
        )
    }

    private fun nextClass(snapshot: AcademicSnapshot?, now: LocalDateTime, large: Boolean): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.NEXT_CLASS.title,
                primary = "暂无教务缓存",
                secondary = "更新教务信息后显示",
                detail = "请在课表页下拉同步",
            )
        }
        val course = AcademicSchedule.nextCourse(snapshot, now) ?: return WidgetContent(
            title = WidgetKind.NEXT_CLASS.title,
            primary = "近期没有课程安排",
            secondary = "更新课表后查看最新安排",
            detail = "当前学期暂无后续课程",
        )
        val exam = AcademicSchedule.nextExam(snapshot, now)
        val examLabel = exam?.let {
            "考试 · ${it.entry.course.ifBlank { "考试" }} ${dateTimeFormat.format(it.startsAt)}"
        }.orEmpty()
        return WidgetContent(
            title = WidgetKind.NEXT_CLASS.title,
            badge = "近期",
            primary = course.entry.course.ifBlank { "课程" },
            secondary = joined(
                dateTimeFormat.format(course.startsAt),
                course.entry.room.takeIf(String::isNotBlank),
            ),
            tertiary = if (large) {
                joined(
                    course.entry.periods.takeIf(String::isNotBlank),
                    course.entry.teacher.takeIf(String::isNotBlank),
                )
            } else {
                examLabel.ifBlank { course.entry.teacher }
            },
            detail = if (large) {
                examLabel.ifBlank { "课程数据已同步" }
            } else {
                joined(
                    course.entry.periods.takeIf(String::isNotBlank),
                    examLabel.takeIf(String::isNotBlank),
                ).ifBlank { "课程数据已同步" }
            },
        )
    }

    private fun exams(snapshot: AcademicSnapshot?, now: LocalDateTime): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.EXAMS.title,
                primary = "暂无教务缓存",
                secondary = "更新教务考试后显示",
                detail = "请在考试页面下拉同步",
            )
        }
        val upcoming = snapshot.exams.asSequence()
            .filter { it.status != "已结束" }
            .mapNotNull(AcademicSchedule::examOccurrence)
            .filter { it.startsAt >= now }
            .sortedBy { it.startsAt }
            .toList()
        val exam = upcoming.firstOrNull() ?: return WidgetContent(
            title = WidgetKind.EXAMS.title,
            badge = "0 场待考",
            primary = "暂无待考考试",
            secondary = "更新教务考试后显示最近安排",
            detail = "新的考试安排会自动显示",
        )
        return WidgetContent(
            title = WidgetKind.EXAMS.title,
            badge = "${upcoming.size} 场待考",
            primary = exam.entry.course.ifBlank { "考试" },
            secondary = joined(
                dateTimeFormat.format(exam.startsAt),
                exam.entry.location.takeIf(String::isNotBlank),
            ),
            tertiary = joined(
                exam.entry.type.takeIf(String::isNotBlank),
                exam.entry.status.takeIf(String::isNotBlank),
            ),
            detail = "共 ${upcoming.size} 场待考",
        )
    }

    private fun learningTime(item: LearningItem): String {
        val prefix = when (item.kind) {
            LearningItemKind.HOMEWORK -> "截止"
            LearningItemKind.SIGN_IN -> "结束"
            LearningItemKind.EXAM -> "开考"
        }
        return item.eventAt?.let {
            "$prefix ${dateTimeFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))}"
        } ?: item.detail.ifBlank { "时间待确认" }
    }

    private fun transactionLabel(transaction: CardTransaction): String = joined(
        transaction.place.ifBlank { "最近交易" },
        transaction.amount?.let {
            val sign = if (transaction.isExpense) "-" else "+"
            "$sign${money(it.abs())} 元"
        } ?: "金额未识别",
    )

    private fun money(value: BigDecimal): String =
        value.setScale(2, RoundingMode.HALF_UP).toPlainString()

    private fun joined(vararg values: String?): String =
        values.filterNotNull().filter(String::isNotBlank).joinToString(" · ")
}

data class WidgetContent(
    val title: String,
    val primary: String,
    val badge: String = "",
    val secondary: String = "",
    val tertiary: String = "",
    val detail: String = "",
)
