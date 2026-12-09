package com.sues.campusassistant

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sues.campusassistant.data.LearningMonitorStore

/**
 * 只在用户授予通知使用权后运行。这里只识别学习通 App 是否发出通知，
 * 不保存通知正文；收到通知后交给后台 Worker 刷新只读学习通数据。
 */
class LearningNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.packageName != "com.chaoxing.mobile") return
        if (!LearningMonitorStore.isEnabled(applicationContext)) return
        val extras = sbn.notification.extras
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
            extras.getCharSequence(Notification.EXTRA_INFO_TEXT),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" "),
        ).filterNotNull().joinToString(" ")
        val relevant = text.isNotBlank() && listOf(
            // 学习通通知正文固定是中文，关键词不能跟随应用语言，否则英文界面下会漏掉全部提醒。
            "作业", "任务", "签到", "考试", "测验", "学习通", "讨论",
        ).any(text::contains)
        if (relevant) LearningBackgroundScheduler.runNow(applicationContext)
    }
}
