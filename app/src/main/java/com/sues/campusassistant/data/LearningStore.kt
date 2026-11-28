package com.sues.campusassistant.data

import android.content.Context
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import org.json.JSONArray
import org.json.JSONObject

class LearningStore(context: Context) {
    private val preferences = context.getSharedPreferences("learning", Context.MODE_PRIVATE)

    @Synchronized
    fun read(): LearningSnapshot? {
        val raw = preferences.getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val rows = root.optJSONArray("items") ?: JSONArray()
            val fetchedAt = root.optLong("fetchedAt")
            LearningSnapshot(
                displayName = root.optString("displayName"),
                fetchedAt = fetchedAt,
                items = buildList {
                    for (index in 0 until rows.length()) {
                        val row = rows.optJSONObject(index) ?: continue
                        val kind = runCatching {
                            LearningItemKind.valueOf(row.optString("kind"))
                        }.getOrNull() ?: continue
                        val detail = row.optString("detail")
                        val savedEventAt = if (row.isNull("eventAt")) {
                            ChaoxingParser.parseEventTime(detail, fetchedAt)
                        } else {
                            row.optLong("eventAt")
                        }
                        add(
                            LearningItem(
                                id = row.optString("id"),
                                kind = kind,
                                title = row.optString("title"),
                                course = row.optString("course"),
                                status = row.optString("status"),
                                detail = detail,
                                url = row.optString("url"),
                                active = row.optBoolean("active"),
                                eventAt = savedEventAt,
                            )
                        )
                    }
                },
            )
        }.getOrNull()
    }

    @Synchronized
    fun write(snapshot: LearningSnapshot) {
        val root = JSONObject()
            .put("displayName", snapshot.displayName)
            .put("fetchedAt", snapshot.fetchedAt)
            .put("items", JSONArray().apply {
                snapshot.items.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("kind", item.kind.name)
                            .put("title", item.title)
                            .put("course", item.course)
                            .put("status", item.status)
                            .put("detail", item.detail)
                            .put("url", item.url)
                            .put("active", item.active)
                            .put("eventAt", item.eventAt ?: JSONObject.NULL)
                    )
                }
            })
        preferences.edit().putString(KEY_SNAPSHOT, root.toString()).apply()
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().commit()
    }

    private companion object {
        const val KEY_SNAPSHOT = "snapshot-v1"
    }
}
