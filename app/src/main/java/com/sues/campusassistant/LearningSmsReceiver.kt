package com.sues.campusassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.sues.campusassistant.data.LearningMonitorStore

/** 仅作为学习通新事项的测试触发源，不保存短信正文。 */
class LearningSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION ||
            !LearningMonitorStore.isEnabled(context)
        ) {
            return
        }
        val body = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            .filterNotNull()
            .mapNotNull { it.displayMessageBody ?: it.messageBody }
            .joinToString("")
        if (
            body.isNotBlank() &&
            listOf("学习通", "超星").any(body::contains) &&
            listOf("作业", "签到", "考试", "测验", "任务").any(body::contains)
        ) {
            LearningBackgroundScheduler.runNow(context.applicationContext)
        }
    }
}
