package com.sues.campusassistant.data

import android.content.Context
import android.provider.Telephony
import com.sues.campusassistant.model.ExpressParcel

object ExpressSmsImporter {
    /**
     * 查询条件只负责减少无关短信，最终是否是可识别的取件通知仍由解析器判断。
     * 保留宽泛候选词，确保已确认但短信正文未再出现校名的校内地点仍能被导入；
     * 校内范围与三档准入统一由解析器判断，避免导入 SQL 和解析规则不一致。
     */
    private val candidateTerms = arrayOf(
        "快递",
        "快件",
        "包裹",
        "取件",
        "取货",
        "驿站",
        "快递柜",
        "代收",
        "货架",
        "隐私号",
    )

    fun importAll(
        context: Context,
        store: ExpressSmsStore,
    ): List<ExpressParcel> {
        val known = store.readKnownEntities()
        val parcels = buildList {
            val selection = candidateTerms.joinToString(" OR ") {
                "${Telephony.Sms.BODY} LIKE ?"
            }
            val selectionArgs = candidateTerms.map { "%$it%" }.toTypedArray()
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                ),
                selection,
                selectionArgs,
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                while (cursor.moveToNext()) {
                    addAll(ExpressSmsParser.parseAll(
                        body = cursor.getString(bodyIndex).orEmpty(),
                        receivedAt = cursor.getLong(dateIndex),
                        known = known,
                    ))
                }
            }
        }
        return store.merge(parcels)
    }
}
