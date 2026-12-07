package com.sues.campusassistant.widget

import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import com.sues.campusassistant.model.TransactionCategory
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.BackgroundMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime

class WidgetConfigTest {
    @Test
    fun `配置规范化会统一跟随应用并清理旧外观字段`() {
        val config = WidgetConfig(
            kind = WidgetKind.LEARNING,
            themePreset = "unknown",
            backgroundMode = BackgroundMode.SOLID,
            solidColor = 0x1FF112233L,
            opacity = Float.NaN,
        ).normalized()

        assertNull(config.themePreset)
        assertNull(config.backgroundMode)
        assertNull(config.solidColor)
        assertEquals(WidgetConfig.DEFAULT_OPACITY, config.opacity)
    }

    @Test
    fun `配置 JSON 保留跟随应用和业务选择`() {
        val original = WidgetConfig(
            kind = WidgetKind.CAMPUS_CARD,
            themePreset = null,
            backgroundMode = null,
            solidColor = 0xFF112233L,
            opacity = 0.75f,
        )

        assertEquals(
            WidgetConfig(kind = WidgetKind.CAMPUS_CARD),
            WidgetConfig.fromJson(original.toJson(), WidgetKind.NEXT_CLASS),
        )
        val fallback = WidgetConfig.fromJson(
            """{"kind":"UNKNOWN","themePreset":"${AppearancePalettes.WARM_SAND}","backgroundMode":"UNKNOWN","opacity":2}""",
            WidgetKind.EXAMS,
        )
        assertEquals(WidgetKind.EXAMS, fallback.kind)
        assertNull(fallback.themePreset)
        assertNull(fallback.backgroundMode)
        assertEquals(WidgetConfig.DEFAULT_OPACITY, fallback.opacity)
    }

    @Test
    fun `尺寸在 250dp 处切换且未知尺寸使用默认宽版`() {
        assertEquals(WidgetSize.LARGE, WidgetSize.forWidth(0))
        assertEquals(WidgetSize.SMALL, WidgetSize.forWidth(249))
        assertEquals(WidgetSize.LARGE, WidgetSize.forWidth(250))
    }
}

class WidgetContentFactoryTest {
    @Test
    fun `学习通按到期时间选择最近事项并在宽版显示计数和第二项`() {
        val snapshot = LearningSnapshot(
            items = listOf(
                learningItem("second", "第二项", 3_000L),
                learningItem("expired", "已到期", 500L),
                learningItem("first", "第一项", 2_000L),
                learningItem("inactive", "未激活", 1_500L, active = false),
                learningItem("unknown", "时间待定", null),
            )
        )

        val small = WidgetContentFactory.learning(snapshot, nowMillis = 1_000L, large = false)
        val large = WidgetContentFactory.learning(snapshot, nowMillis = 1_000L, large = true)

        assertEquals("第一项", small.primary)
        assertEquals("3 项待办", small.badge)
        assertEquals("3 项待办", large.primary)
        assertTrue(large.secondary.contains("第一项"))
        assertTrue(large.detail.contains("第二项"))
    }

    @Test
    fun `校园卡格式化余额且仅宽版显示第二笔交易`() {
        val card = CampusCard(
            balance = BigDecimal("12.345"),
            cardNumber = null,
            expiresOn = null,
            fetchedAt = 1L,
            transactions = listOf(
                transaction("食堂", "-3.20"),
                transaction("超市", "5.00"),
            ),
        )

        val small = WidgetContentFactory.campusCard(card, large = false)
        val large = WidgetContentFactory.campusCard(card, large = true)

        assertEquals("¥ 12.35", small.primary)
        assertTrue(small.secondary.contains("食堂"))
        assertTrue(small.secondary.contains("-3.20 元"))
        assertEquals("本月 2 笔交易", small.detail)
        assertTrue(large.detail.contains("超市"))
    }

    @Test
    fun `教务课程和考试均由 AcademicSchedule 选择`() {
        val snapshot = AcademicSnapshot(
            semester = "2026-2027学年第1学期",
            currentWeek = 1,
            courses = listOf(
                CourseScheduleEntry(
                    course = "操作系统",
                    teacher = "张老师",
                    semester = "2026-2027学年第1学期",
                    weeks = "1-2周",
                    weekday = "星期一",
                    periods = "1-2节",
                    room = "F102",
                    startTime = "08:15",
                    endTime = "09:35",
                )
            ),
            exams = listOf(
                ExamItem(
                    time = "2026-09-20 09:00~11:00",
                    location = "C202",
                    course = "计算机网络",
                    type = "期末",
                    status = "待考试",
                )
            ),
            fetchedAt = 1L,
            semesterStartDate = "2026-09-14",
        )
        val now = LocalDateTime.of(2026, 9, 14, 7, 0)

        val course = WidgetContentFactory.select(
            WidgetKind.NEXT_CLASS, snapshot, null, null, now, 0L, true,
        )
        val exam = WidgetContentFactory.select(
            WidgetKind.EXAMS, snapshot, null, null, now, 0L, false,
        )

        assertEquals("操作系统", course.primary)
        assertTrue(course.detail.contains("计算机网络"))
        assertEquals("计算机网络", exam.primary)
        assertTrue(exam.secondary.contains("C202"))
    }

    @Test
    fun `空缓存给出明确提示`() {
        assertEquals(
            "暂无学习通缓存",
            WidgetContentFactory.learning(null, 0L, false).primary,
        )
        assertEquals(
            "暂无校园卡缓存",
            WidgetContentFactory.campusCard(null, false).primary,
        )
    }

    private fun learningItem(
        id: String,
        title: String,
        eventAt: Long?,
        active: Boolean = true,
    ) = LearningItem(
        id = id,
        kind = LearningItemKind.HOMEWORK,
        title = title,
        course = "课程",
        status = "进行中",
        active = active,
        eventAt = eventAt,
    )

    private fun transaction(place: String, amount: String) = CardTransaction(
        time = "12-03 12:00",
        place = place,
        amount = BigDecimal(amount),
        category = TransactionCategory.FOOD,
        isExpense = true,
    )
}
