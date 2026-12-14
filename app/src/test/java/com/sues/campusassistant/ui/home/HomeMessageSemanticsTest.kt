package com.sues.campusassistant.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 消息颜色语义的兜底判定测试。
 *
 * ViewModel 目前只暴露字符串消息，没法改 VM 的归我们改动；这里确保 [HomeWidgetSelectors.isSuccessMessage]
 * 至少覆盖当前 values-en/strings.xml 的真实成功文案，而不是只认中文“已更新”。
 */
class HomeMessageSemanticsTest {
    @Test
    fun `中文成功消息判定为成功`() {
        val success = listOf(
            "余电已更新；官方完美校园登录可能使校园卡会话失效",
            "余电已更新；未自动切回，请手动打开校园通",
            "学习通信息已更新",
            "已更新 3 条校园取件通知",
            "校园卡数据已更新",
            "成绩信息已更新",
            "课程表已更新，正在读取考试",
            "课程表已更新",
            "教务信息已更新",
            "考试信息已更新",
        )
        success.forEach { message ->
            assertTrue("应判定为成功: $message", HomeWidgetSelectors.isSuccessMessage(message))
        }
    }

    @Test
    fun `英文成功文案判定为成功`() {
        // 与 values-en/strings.xml 中实际成功文案保持一致。
        val success = listOf(
            "Balance updated; official Perfect Campus login may end campus card session",
            "Balance updated; not switched back, open Campus manually",
            "Chaoxing info updated",
            "3 parcel notices updated",
            "Campus card data updated",
            "Grades updated",
            "Schedule updated, reading exams",
            "Schedule updated",
            "Academic info updated",
            "Exam info updated",
        )
        success.forEach { message ->
            assertTrue("应判定为成功: $message", HomeWidgetSelectors.isSuccessMessage(message))
        }
    }

    @Test
    fun `失败或非成功消息不会误判为成功`() {
        val notSuccess = listOf(
            "",
            "检查更新失败，请检查网络后重试",
            "更新中…",
            "正在更新课表",
            "学习通要求完成安全验证，完成后会自动继续更新",
            "尚未更新",
            "Not updated yet",
            "Campus card update failed, showing last cache",
            "Balance refresh failed",
            "Failed to load grades",
            "Updated 12-01 08:00",
            "Already up to date (12-01 08:00)",
        )
        notSuccess.forEach { message ->
            assertFalse("不应判定为成功: $message", HomeWidgetSelectors.isSuccessMessage(message))
        }
    }
}
