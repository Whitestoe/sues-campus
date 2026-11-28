package com.sues.campusassistant.data

import android.content.Context
import android.provider.Telephony
import com.sues.campusassistant.model.ExpressParcel

object ExpressSmsImporter {
    fun importRecent(
        context: Context,
        store: ExpressSmsStore,
        days: Int = 90,
    ): List<ExpressParcel> {
        val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        val parcels = buildList {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                ),
                "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.BODY} LIKE ?",
                arrayOf(cutoff.toString(), "%取件%"),
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                while (cursor.moveToNext()) {
                    ExpressSmsParser.parse(
                        body = cursor.getString(bodyIndex).orEmpty(),
                        receivedAt = cursor.getLong(dateIndex),
                    )?.let(::add)
                }
            }
        }
        return store.merge(parcels)
    }
}
