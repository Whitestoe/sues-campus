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
import com.sues.campusassistant.L10n
import com.sues.campusassistant.R

object WidgetContentFactory {
    private val dateTimeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    fun select(
        kind: WidgetKind,
        academic: AcademicSnapshot?,
        learning: LearningSnapshot?,
        card: CampusCard?,
        now: LocalDateTime,
        nowMillis: Long,
        withList: Boolean,
    ): WidgetContent {
        val base = when (kind) {
            WidgetKind.NEXT_CLASS -> nextClass(academic, now, withList)
            WidgetKind.EXAMS -> exams(academic, now, withList)
            WidgetKind.LEARNING -> learning(learning, nowMillis, withList)
            WidgetKind.CAMPUS_CARD -> campusCard(card, withList)
        }
        if (!withList) return base
        // 大尺寸不只堆同一种数据：课程、待办、余额、考试混排，卡片下半部分才不会有空白。
        val mixed = mixedRows(academic, learning, card, now, nowMillis)
        return if (mixed.isEmpty()) base else base.copy(rows = mixed, emptyHint = "")
    }

    /**
     * 大尺寸列表区：每类只取一条（课程 → 学习通 → 校园卡 → 考试），最多三条。
     * 这样 4×2 / 4×4 展示的是"今天的同时段概览"，而不是三行同类课程。
     */
    private fun mixedRows(
        academic: AcademicSnapshot?,
        learning: LearningSnapshot?,
        card: CampusCard?,
        now: LocalDateTime,
        nowMillis: Long,
    ): List<WidgetRow> {
        val rows = mutableListOf<WidgetRow>()
        val today = now.toLocalDate()
        val upcomingClass = academic?.let { snapshot ->
            AcademicSchedule.occurrences(snapshot, today, today)
                .firstOrNull { it.startsAt.isAfter(now) }
                ?: AcademicSchedule.nextCourse(snapshot, now)
        }
        upcomingClass?.let { occurrence ->
            rows += WidgetRow(
                text = L10n.str(R.string.str_0645, occurrence.entry.course.ifBlank { L10n.str(R.string.str_0646) }),
                value = occurrence.startsAt.toLocalTime().toString().take(5),
            )
        }
        learning?.items
            ?.filter { it.active && (it.eventAt == null || it.eventAt > nowMillis) }
            ?.minByOrNull { it.eventAt ?: Long.MAX_VALUE }
            ?.let { item ->
                rows += WidgetRow(
                    text = L10n.str(R.string.str_0647, item.title.ifBlank { item.kind.label }),
                    value = item.eventAt?.let {
                        dateTimeFormat.format(
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()),
                        )
                    }.orEmpty(),
                )
            }
        card?.let {
            rows += WidgetRow(
                text = L10n.str(R.string.str_0557),
                value = "¥ ${money(it.balance)}",
            )
        }
        academic?.let { snapshot ->
            AcademicSchedule.nextExam(snapshot, now)?.let { occurrence ->
                rows += WidgetRow(
                    text = L10n.str(R.string.str_0648, occurrence.entry.course.ifBlank { L10n.str(R.string.str_0649) }),
                    value = dateTimeFormat.format(occurrence.startsAt).take(5),
                )
            }
        }
        return rows.take(3)
    }

    fun learning(snapshot: LearningSnapshot?, nowMillis: Long, withList: Boolean): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.LEARNING.title,
                primary = L10n.str(R.string.str_0558),
                secondary = L10n.str(R.string.str_0559),
                detail = L10n.str(R.string.str_0560),
            )
        }
        val upcoming = snapshot.items.filter {
            it.active && (it.eventAt == null || it.eventAt > nowMillis)
        }.sortedBy { it.eventAt ?: Long.MAX_VALUE }
        val first = upcoming.firstOrNull() ?: return WidgetContent(
            title = WidgetKind.LEARNING.title,
            badge = L10n.str(R.string.str_0561),
            primary = L10n.str(R.string.str_0562),
            secondary = L10n.str(R.string.str_0563),
            detail = L10n.str(R.string.str_0564),
        )
        val rows = if (withList) {
            upcoming.take(3).map { item ->
                WidgetRow(
                    text = item.title.ifBlank { item.kind.label },
                    value = learningTime(item).removePrefix(L10n.str(R.string.str_0565)).removePrefix(L10n.str(R.string.str_0566))
                        .removePrefix(L10n.str(R.string.str_0567)),
                )
            }
        } else {
            emptyList()
        }
        return WidgetContent(
            title = WidgetKind.LEARNING.title,
            badge = L10n.str(R.string.str_0650, upcoming.size),
            primary = "${upcoming.size}",
            secondary = L10n.str(R.string.str_0651, first.kind.label, first.title.ifBlank { first.kind.label }),
            tertiary = if (withList) "" else learningTime(first),
            detail = L10n.str(R.string.str_0652, upcoming.size),
            rows = rows,
            footer = if (withList) L10n.str(R.string.str_0653, first.course.ifBlank { L10n.str(R.string.str_0661) }) else "",
            emptyHint = if (withList && rows.isEmpty()) L10n.str(R.string.str_0568) else "",
        )
    }

    fun campusCard(card: CampusCard?, withList: Boolean): WidgetContent {
        if (card == null) {
            return WidgetContent(
                title = WidgetKind.CAMPUS_CARD.title,
                primary = L10n.str(R.string.str_0569),
                secondary = L10n.str(R.string.str_0570),
                detail = L10n.str(R.string.str_0571),
            )
        }
        val transactions = card.transactions
        val latest = transactions.firstOrNull()
        val rows = if (withList) {
            transactions.take(3).map { transaction ->
                WidgetRow(
                    text = transaction.place.ifBlank { L10n.str(R.string.str_0572) },
                    value = transaction.amount?.let {
                        val sign = if (transaction.isExpense) "-" else "+"
                        "$sign${money(it.abs())}"
                    } ?: "",
                )
            }
        } else {
            emptyList()
        }
        return WidgetContent(
            title = WidgetKind.CAMPUS_CARD.title,
            badge = L10n.str(R.string.str_0573),
            primary = "¥ ${money(card.balance)}",
            secondary = latest?.let(::transactionLabel) ?: L10n.str(R.string.str_0574),
            tertiary = if (withList) "" else latest?.time.orEmpty(),
            detail = L10n.str(R.string.str_0654, transactions.size),
            rows = rows,
            footer = if (withList) L10n.str(R.string.str_0575) else "",
            emptyHint = if (withList && rows.isEmpty()) L10n.str(R.string.str_0576) else "",
        )
    }

    private fun nextClass(
        snapshot: AcademicSnapshot?,
        now: LocalDateTime,
        withList: Boolean,
    ): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.NEXT_CLASS.title,
                primary = L10n.str(R.string.str_0577),
                secondary = L10n.str(R.string.str_0578),
                detail = L10n.str(R.string.str_0579),
            )
        }
        val course = AcademicSchedule.nextCourse(snapshot, now) ?: return WidgetContent(
            title = WidgetKind.NEXT_CLASS.title,
            primary = L10n.str(R.string.str_0580),
            secondary = L10n.str(R.string.str_0581),
            detail = L10n.str(R.string.str_0582),
        )
        val exam = AcademicSchedule.nextExam(snapshot, now)
        val examLabel = exam?.let {
            L10n.str(R.string.str_0648, "${it.entry.course.ifBlank { L10n.str(R.string.kind_learning_exam) }} ${dateTimeFormat.format(it.startsAt)}")
        }.orEmpty()
        val today = now.toLocalDate()
        val laterToday = if (withList) {
            AcademicSchedule.occurrences(snapshot, today, today)
                .filter { it.startsAt.isAfter(now) }
                .filterNot { it.entry.course == course.entry.course && it.startsAt == course.startsAt }
        } else {
            emptyList()
        }
        // 今天没有后续课程时，用明天的课填满列表区，避免 4×4 下半张卡整片空白。
        val tomorrow = if (withList && laterToday.isEmpty()) {
            val nextDay = today.plusDays(1)
            AcademicSchedule.occurrences(snapshot, nextDay, nextDay)
        } else {
            emptyList()
        }
        val listSource = laterToday.ifEmpty { tomorrow }
        val rows = listSource.take(3).map { occurrence ->
            WidgetRow(
                text = occurrence.entry.course.ifBlank { L10n.str(R.string.str_0583) },
                value = occurrence.startsAt.toLocalTime().toString().take(5),
            )
        }
        return WidgetContent(
            title = WidgetKind.NEXT_CLASS.title,
            badge = L10n.str(R.string.str_0584),
            primary = course.entry.course.ifBlank { L10n.str(R.string.str_0585) },
            secondary = joined(
                dateTimeFormat.format(course.startsAt),
                course.entry.room.takeIf(String::isNotBlank),
            ),
            tertiary = joined(
                course.entry.periods.takeIf(String::isNotBlank),
                course.entry.teacher.takeIf(String::isNotBlank),
            ),
            detail = examLabel,
            rows = rows,
            footer = when {
                !withList -> ""
                laterToday.isNotEmpty() -> L10n.str(R.string.str_0655, laterToday.size)
                tomorrow.isNotEmpty() -> L10n.str(R.string.str_0656, tomorrow.size)
                else -> L10n.str(R.string.str_0586)
            },
            emptyHint = if (withList && rows.isEmpty()) L10n.str(R.string.str_0587) else "",
        )
    }

    private fun exams(
        snapshot: AcademicSnapshot?,
        now: LocalDateTime,
        withList: Boolean,
    ): WidgetContent {
        if (snapshot == null) {
            return WidgetContent(
                title = WidgetKind.EXAMS.title,
                primary = L10n.str(R.string.str_0588),
                secondary = L10n.str(R.string.str_0589),
                detail = L10n.str(R.string.str_0590),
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
            badge = L10n.str(R.string.str_0591),
            primary = L10n.str(R.string.str_0592),
            secondary = L10n.str(R.string.str_0593),
            detail = L10n.str(R.string.str_0594),
        )
        val rows = if (withList) {
            upcoming.drop(1).take(3).map { occurrence ->
                WidgetRow(
                    text = occurrence.entry.course.ifBlank { L10n.str(R.string.str_0595) },
                    value = dateTimeFormat.format(occurrence.startsAt),
                )
            }
        } else {
            emptyList()
        }
        return WidgetContent(
            title = WidgetKind.EXAMS.title,
            badge = L10n.str(R.string.str_0657, upcoming.size),
            primary = exam.entry.course.ifBlank { L10n.str(R.string.str_0596) },
            secondary = joined(
                dateTimeFormat.format(exam.startsAt),
                exam.entry.location.takeIf(String::isNotBlank),
            ),
            tertiary = joined(
                exam.entry.type.takeIf(String::isNotBlank),
                exam.entry.status.takeIf(String::isNotBlank),
            ),
            detail = L10n.str(R.string.str_0658, upcoming.size),
            rows = rows,
            footer = if (withList) L10n.str(R.string.str_0659, upcoming.size) else "",
            emptyHint = if (withList && rows.isEmpty()) L10n.str(R.string.str_0597) else "",
        )
    }

    private fun learningTime(item: LearningItem): String {
        val prefix = when (item.kind) {
            LearningItemKind.HOMEWORK -> L10n.str(R.string.str_0598)
            LearningItemKind.SIGN_IN -> L10n.str(R.string.str_0599)
            LearningItemKind.EXAM -> L10n.str(R.string.str_0600)
        }
        return item.eventAt?.let {
            "$prefix ${dateTimeFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))}"
        } ?: item.detail.ifBlank { L10n.str(R.string.str_0601) }
    }

    private fun transactionLabel(transaction: CardTransaction): String = joined(
        transaction.place.ifBlank { L10n.str(R.string.str_0602) },
        transaction.amount?.let {
            val sign = if (transaction.isExpense) "-" else "+"
            L10n.str(R.string.str_0660, sign, money(it.abs()))
        } ?: L10n.str(R.string.str_0603),
    )

    private fun money(value: BigDecimal): String =
        value.setScale(2, RoundingMode.HALF_UP).toPlainString()

    private fun joined(vararg values: String?): String =
        values.filterNotNull().filter(String::isNotBlank).joinToString(" · ")
}

data class WidgetRow(
    val text: String,
    val value: String = "",
)

data class WidgetContent(
    val title: String,
    val primary: String,
    val badge: String = "",
    val secondary: String = "",
    val tertiary: String = "",
    val detail: String = "",
    /** T3/T4 才消费：固定 3 个槽位的列表内容，最多 3 条。 */
    val rows: List<WidgetRow> = emptyList(),
    /** T4 页脚：同步时间、总计这类系统状态。 */
    val footer: String = "",
    /** 列表区没有数据时占位，避免大卡片中间／下方留出大片空白。 */
    val emptyHint: String = "",
)