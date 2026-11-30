package com.sues.campusassistant

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * 只在用户授予通知使用权后运行。这里只识别学习通 App 是否发出通知，
 * 不保存通知正文；收到通知后交给后台 Worker 刷新只读学习通数据。
 */
class LearningNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.packageName == "com.chaoxing.mobile") {
            LearningBackgroundScheduler.runNow(applicationContext)
        }
    }
}
