package com.sues.campusassistant.data

import android.content.Context
import android.provider.Telephony
import com.sues.campusassistant.model.ExpressParcel

object ExpressSmsImporter {
    fun importAll(
        context: Context,
        store: ExpressSmsStore,
    ): List<ExpressParcel> {
        val parcels = buildList {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                ),
                listOf(
                    "工程大",
                    "工技大",
                    "工程技术大学",
                    "龙腾路333号",
                    "登灵超市",
                ).joinToString(" OR ") { "${Telephony.Sms.BODY} LIKE ?" },
                arrayOf(
                    "%工程大%",
                    "%工技大%",
                    "%工程技术大学%",
                    "%龙腾路333号%",
                    "%登灵超市%",
                ),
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
