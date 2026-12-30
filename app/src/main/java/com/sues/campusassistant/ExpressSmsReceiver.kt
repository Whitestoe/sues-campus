package com.sues.campusassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.sues.campusassistant.data.ExpressFeatureStore
import com.sues.campusassistant.data.ExpressSmsParser
import com.sues.campusassistant.data.ExpressSmsStore

class ExpressSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION ||
             !ExpressFeatureStore.isEnabled(context)
        ) {
            return
        }
        // 读取旧记录、AES-GCM 加解密和写盘都可能在慢设备上超过广播的超时预算，
        // 不能留在主线程：用 goAsync 把处理移到后台线程，并在 finally 中释放。
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        Thread({
            try {
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                    .filterNotNull()
                if (messages.isEmpty()) return@Thread
                val body = messages.mapNotNull { it.displayMessageBody ?: it.messageBody }
                    .joinToString("")
                val store = ExpressSmsStore(appContext)
                val parcels = ExpressSmsParser.parseAll(
                    body = body,
                    receivedAt = messages.firstNotNullOfOrNull { it.timestampMillis }
                        ?.takeIf { it > 0 }
                        ?: System.currentTimeMillis(),
                    known = store.readKnownEntities(),
                )
                if (parcels.isEmpty()) return@Thread
                try {
                    store.merge(parcels)
                } catch (error: Exception) {
                    // 读旧记录失败时 merge 不会覆盖原文件；短信仍在系统收件箱，可稍后重新导入。
                    Log.w(TAG, "取件短信写入失败，已保留原记录", error)
                }
            } finally {
                pendingResult.finish()
            }
        }, THREAD_NAME).start()
    }

    private companion object {
        const val TAG = "ExpressSmsReceiver"
        const val THREAD_NAME = "express-sms-writer"
    }
}
