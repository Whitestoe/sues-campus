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
            SERVICE_MARKERS.any(body::contains) &&
            EVENT_MARKERS.any(body::contains)
        ) {
            LearningBackgroundScheduler.runNow(context.applicationContext)
        }
    }

    private companion object {
        /**
         * 学习通下发的是中文短信，关键词不能跟随应用语言翻译；
         * 否则系统/应用语言为英文时永远匹配不到。
         */
        val SERVICE_MARKERS = listOf("学习通", "超星")
        val EVENT_MARKERS = listOf("作业", "签到", "考试", "测验", "任务")
    }
}
