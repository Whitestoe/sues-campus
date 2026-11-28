package com.sues.campusassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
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
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            .filterNotNull()
        if (messages.isEmpty()) return
        val body = messages.mapNotNull { it.displayMessageBody ?: it.messageBody }
            .joinToString("")
        val parcel = ExpressSmsParser.parse(
            body = body,
            receivedAt = messages.firstNotNullOfOrNull { it.timestampMillis }
                ?.takeIf { it > 0 }
                ?: System.currentTimeMillis(),
        ) ?: return
        ExpressSmsStore(context).merge(listOf(parcel))
    }
}
