package com.sues.campusassistant.widget

import com.sues.campusassistant.L10n
import com.sues.campusassistant.R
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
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
        assertEquals(WidgetConfig.DEFAULT_OPACITY, config.opacity)
    }

    @Test
    fun `旧 JSON 配置解析失败会回退到显式 kind`() {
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
    fun `尺寸在 90dp 高度和 219dp 宽度处分档`() {
        assertEquals(WidgetSize.T1, WidgetSize.forBounds(150, 64))
        assertEquals(WidgetSize.T2, WidgetSize.forWidth(0))
        assertEquals(WidgetSize.T2, WidgetSize.forBounds(120, 120))
        assertEquals(WidgetSize.T3, WidgetSize.forBounds(290, 140))
        assertEquals(WidgetSize.T4, WidgetSize.forBounds(290, 280))
    }
}

class WidgetContentFactoryTest {
    @Before
    fun setUp() {
        // 纯 JVM 单测没有 Application，注入可预测的文案解析，断言“字符串资源 + 参数”接线。
        L10n.useResolverForTests { id, args ->
            if (args.isEmpty()) "res:$id" else "res:$id:" + args.joinToString(",")
        }
    }

    @After
    fun tearDown() {
        L10n.useResolverForTests(null)
    }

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

        val small = WidgetContentFactory.learning(snapshot, nowMillis = 1_000L, withList = false)
        val large = WidgetContentFactory.learning(snapshot, nowMillis = 1_000L, withList = true)

        assertEquals("3", small.primary)
        assertEquals("res:${R.string.str_0650}:3", small.badge)
        assertTrue(small.tertiary.isNotBlank())
        assertTrue(small.rows.isEmpty())

        assertEquals("3", large.primary)
        assertEquals(3, large.rows.size)
        assertEquals("第一项", large.rows.first().text)
        assertTrue(large.footer.isNotBlank())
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

        val small = WidgetContentFactory.campusCard(card, withList = false)
        val large = WidgetContentFactory.campusCard(card, withList = true)

        assertEquals("¥ 12.35", small.primary)
        assertEquals("食堂 · res:${R.string.str_0660}:-,3.20", small.secondary)
        assertEquals("res:${R.string.str_0654}:2", small.detail)
        assertTrue(small.rows.isEmpty())

        assertEquals(2, large.rows.size)
        assertEquals("超市", large.rows[1].text)
        assertEquals("+5.00", large.rows[1].value)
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
        assertTrue(course.secondary.contains("F102"))
        assertEquals("计算机网络", exam.primary)
        assertTrue(exam.secondary.contains("C202"))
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
        isExpense = amount.trim().startsWith("-"),
    )
}
