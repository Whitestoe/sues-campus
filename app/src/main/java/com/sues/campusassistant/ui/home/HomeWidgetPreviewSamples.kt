package com.sues.campusassistant.ui.home

import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.TransactionCategory
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderState
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 添加面板（组件选择器）的演示预览数据。
 *
 * 纯构造，不读取 Context、不访问网络、不碰任何真实用户缓存；所有时间都相对
 * [nowMillis] 计算，保证无论何时打开预览，下一节课 / 考试 / 作业 / 洗衣等倒计时
 * 都处于“已填充”状态。渲染时仍由 [HomeWidgetSelectors] 按真实口径派生数据，
 * 因此缩略图与首页组件的视觉、排版、颜色完全一致，只是数据是示意性的。
 */
object HomeWidgetPreviewSamples {

    private val WEEKDAYS = listOf(
        "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日",
    )
    private val HM = DateTimeFormatter.ofPattern("HH:mm")
    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 60 * MINUTE_MS
    private const val DAY_MS = 24 * HOUR_MS

    fun state(nowMillis: Long): HomeWidgetRenderState {
        val zone = ZoneId.systemDefault()
        // 向下取整到分钟，避免“秒”导致目标开课时刻被截断后反而早于 now。
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDateTime()
            .withSecond(0).withNano(0)
        val today = now.toLocalDate()
        val semesterStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val semester = demoSemester(now)

        // —— 课表：下一节课固定在 now + 135 分钟（约 2 小时 15 分） ——
        val target = now.plusMinutes(135)
        val targetDate = target.toLocalDate()
        val targetWeekday = WEEKDAYS[targetDate.dayOfWeek.value - 1]
        val nextCourse = CourseScheduleEntry(
            course = "高等数学A",
            teacher = "李教授",
            semester = semester,
            weeks = "1-20周",
            weekday = targetWeekday,
            periods = "1-2节",
            room = "",
            startTime = target.toLocalTime().format(HM),
            endTime = target.plusMinutes(95).toLocalTime().format(HM),
        )
        val laterCourse1 = courseOn(
            semester = semester,
            weekdayDate = targetDate.plusDays(2),
            course = "大学物理",
            teacher = "王教授",
            periods = "3-4节",
            room = "F102",
            startTime = "09:55",
            endTime = "11:15",
        )
        val laterCourse2 = courseOn(
            semester = semester,
            weekdayDate = targetDate.plusDays(4),
            course = "大学英语",
            teacher = "陈老师",
            periods = "6-7节",
            room = "B203",
            startTime = "13:20",
            endTime = "14:40",
        )

        // —— 考试：2 场待考（5 天 / 12 天后）+ 1 场已结束（被过滤） ——
        val examFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        fun examAt(offsetDays: Long, offsetHours: Long): String =
            now.plusDays(offsetDays).plusHours(offsetHours)
                .withMinute(0).withSecond(0).withNano(0).format(examFmt)
        val exams = listOf(
            ExamItem(examAt(5, 2), "教学楼 F102", "高等数学A", "期末考试", "未开始"),
            ExamItem(examAt(12, 3), "教学楼 B203", "大学物理", "期末考试", "未开始"),
            ExamItem(examAt(-3, 0), "教学楼 C202", "计算机基础", "期中考试", "已结束"),
        )

        // —— 成绩：本学期 6 门，GPA 3.625（最高 高等数学A / 最低 体育） ——
        val scores = listOf(
            ScoreRecord("高等数学A", 4.0, 4.0, "96", semester, true),
            ScoreRecord("大学物理", 3.0, 3.7, "87", semester, true),
            ScoreRecord("线性代数", 3.0, 3.5, "84", semester, true),
            ScoreRecord("大学英语", 2.0, 3.3, "82", semester, true),
            ScoreRecord("程序设计基础", 3.0, 3.7, "88", semester, true),
            ScoreRecord("体育", 1.0, 2.7, "75", semester, true),
        )

        val snapshot = AcademicSnapshot(
            semester = semester,
            currentWeek = 1,
            courses = listOf(nextCourse, laterCourse1, laterCourse2),
            exams = exams,
            fetchedAt = nowMillis,
            semesterStartDate = semesterStart.toString(),
            scores = scores,
        )

        // —— 校园卡：余额 128.50，3 笔交易（2 支出 1 充值） ——
        val mdhm = DateTimeFormatter.ofPattern("MM-dd HH:mm")
        val card = CampusCard(
            balance = BigDecimal("128.50"),
            cardNumber = null,
            expiresOn = null,
            transactions = listOf(
                CardTransaction(
                    time = now.format(mdhm),
                    place = "第二食堂",
                    amount = BigDecimal("-15.50"),
                    category = TransactionCategory.FOOD,
                    isExpense = true,
                ),
                CardTransaction(
                    time = now.minusHours(4).format(mdhm),
                    place = "教育超市",
                    amount = BigDecimal("-8.00"),
                    category = TransactionCategory.OTHER,
                    isExpense = true,
                ),
                CardTransaction(
                    time = now.minusDays(1).format(mdhm),
                    place = "校园卡充值",
                    amount = BigDecimal("50.00"),
                    category = TransactionCategory.RECHARGE,
                    isExpense = false,
                ),
            ),
            fetchedAt = nowMillis,
        )

        // —— 学习通：1 个签到（45 分钟后）+ 1 个作业（6 小时后）+ 1 个已截止 ——
        val learning = LearningSnapshot(
            displayName = "演示同学",
            fetchedAt = nowMillis,
            items = listOf(
                LearningItem(
                    id = "demo-signin",
                    kind = LearningItemKind.SIGN_IN,
                    title = "课堂签到",
                    course = "大学物理",
                    status = "进行中",
                    active = true,
                    eventAt = nowMillis + 45 * MINUTE_MS,
                ),
                LearningItem(
                    id = "demo-homework",
                    kind = LearningItemKind.HOMEWORK,
                    title = "第三章习题",
                    course = "高等数学A",
                    status = "未提交",
                    detail = "截止前提交",
                    active = true,
                    eventAt = nowMillis + 6 * HOUR_MS,
                ),
                LearningItem(
                    id = "demo-past",
                    kind = LearningItemKind.HOMEWORK,
                    title = "第二章习题",
                    course = "大学英语",
                    status = "已截止",
                    active = false,
                    eventAt = nowMillis - 2 * HOUR_MS,
                ),
            ),
        )

        // —— U净：运行中订单（剩余 45:00）+ 本月 4 条历史（洗/烘/饮） ——
        val order = LaundryOrder(
            orderId = "demo-wash-001",
            status = 40,
            statusRemark = "运行中",
            workMinutes = 45,
            remainSeconds = 2700,
            washStartTime = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            createAt = now.minusMinutes(20).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            deviceNo = "03号滚筒洗衣机",
            storeName = "学生公寓1号楼洗衣房",
            deviceTypeId = 1,
            deviceTypeName = "滚筒洗衣",
            fetchedAt = nowMillis,
        )
        val monthStart = today.withDayOfMonth(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        fun daysAgo(days: Int): Long =
            (nowMillis - days * DAY_MS).coerceAtLeast(monthStart + HOUR_MS)
        val history = listOf(
            UjingUsageRecord("u1", UjingUsageKind.WASH, "滚筒洗衣", "学生公寓1号楼洗衣房", daysAgo(1), "已完成", BigDecimal("3.50"), "元"),
            UjingUsageRecord("u2", UjingUsageKind.WATER, "饮水机出水", "教学楼饮水点", daysAgo(2), "已完成", BigDecimal("0.30"), "元"),
            UjingUsageRecord("u3", UjingUsageKind.DRY, "烘干", "学生公寓1号楼洗衣房", daysAgo(4), "已完成", BigDecimal("2.00"), "元"),
            UjingUsageRecord("u4", UjingUsageKind.WASH, "波轮洗衣", "学生公寓1号楼洗衣房", daysAgo(7), "已完成", BigDecimal("3.00"), "元"),
        )

        // —— 宿舍余电：剩余 36.5 度 ——
        val electricity = ElectricityReading(
            roomName = "1号楼 101室",
            remaining = "36.5",
            fetchedAt = nowMillis - 3 * MINUTE_MS,
        )

        // —— 快递：2 件待取 + 1 件已取 ——
        val parcels = listOf(
            ExpressParcel("p1", "顺丰速运", "11-1-1001", "工程大三期顺丰站点", "", nowMillis - 1 * DAY_MS, "短信", false),
            ExpressParcel("p2", "菜鸟驿站", "B-205", "学生活动中心菜鸟驿站", "", nowMillis - 2 * DAY_MS, "短信", false),
            ExpressParcel("p3", "京东物流", "A-312", "东门快递柜", "", nowMillis - 3 * DAY_MS, "短信", true),
        )

        return HomeWidgetRenderState(
            nowMillis = nowMillis,
            academic = snapshot,
            card = card,
            learning = learning,
            electricity = electricity,
            laundryOrder = order,
            laundryHistory = history,
            laundryLoggedIn = true,
            expressParcels = parcels,
            expressFeatureEnabled = true,
            electricityFeatureEnabled = true,
            cardNeedsLogin = false,
            roomPath = listOf("松江校区", "学生公寓", "1号楼", "101"),
            accessibilityEnabled = true,
        )
    }

    private fun courseOn(
        semester: String,
        weekdayDate: LocalDate,
        course: String,
        teacher: String,
        periods: String,
        room: String,
        startTime: String,
        endTime: String,
    ): CourseScheduleEntry = CourseScheduleEntry(
        course = course,
        teacher = teacher,
        semester = semester,
        weeks = "1-20周",
        weekday = WEEKDAYS[weekdayDate.dayOfWeek.value - 1],
        periods = periods,
        room = room,
        startTime = startTime,
        endTime = endTime,
    )

    private fun demoSemester(now: LocalDateTime): String {
        val year = now.year
        return if (now.monthValue >= 8) "${year}-${year + 1}学年第1学期"
        else "${year - 1}-${year}学年第2学期"
    }
}
