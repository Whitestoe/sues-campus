package com.sues.campusassistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LearningRouteSession(
    val displayName: String,
    val courses: List<ChaoxingCourse>,
    val homeworkUrls: Map<String, String>,
    val savedAt: Long,
)

/**
 * 保存前台 WebView 已经解析出的课程路由和作业入口。
 * 后台 Worker 复用这些路由，避免重复做需要页面上下文的 iframe 解析。
 */
class LearningSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun read(): LearningRouteSession? {
        val raw = preferences.getString(KEY_SESSION, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val courseRows = root.optJSONArray("courses") ?: JSONArray()
            val courses = buildList {
                for (index in 0 until courseRows.length()) {
                    val row = courseRows.optJSONObject(index) ?: continue
                    val courseId = row.optString("courseId")
                    val classId = row.optString("classId")
                    if (courseId.isBlank() || classId.isBlank()) continue
                    add(
                        ChaoxingCourse(
                            courseId = courseId,
                            classId = classId,
                            cpi = row.optString("cpi"),
                            name = row.optString("name"),
                            retired = false,
                            pageUrl = row.optString("pageUrl"),
                        )
                    )
                }
            }
            val urls = root.optJSONObject("homeworkUrls") ?: JSONObject()
            val homeworkUrls = buildMap {
                val keys = urls.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = urls.optString(key)
                    if (value.isNotBlank()) put(key, value)
                }
            }
            LearningRouteSession(
                displayName = root.optString("displayName"),
                courses = courses,
                homeworkUrls = homeworkUrls,
                savedAt = root.optLong("savedAt"),
            )
        }.getOrNull()
    }

    @Synchronized
    fun write(
        displayName: String,
        courses: List<ChaoxingCourse>,
        homeworkUrls: Map<String, String>,
    ) {
        val root = JSONObject()
            .put("displayName", displayName)
            .put("savedAt", System.currentTimeMillis())
            .put(
                "courses",
                JSONArray().apply {
                    courses.forEach { course ->
                        put(
                            JSONObject()
                                .put("courseId", course.courseId)
                                .put("classId", course.classId)
                                .put("cpi", course.cpi)
                                .put("name", course.name)
                                .put("pageUrl", course.pageUrl)
                        )
                    }
                }
            )
            .put("homeworkUrls", JSONObject(homeworkUrls))
        preferences.edit().putString(KEY_SESSION, root.toString()).apply()
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().commit()
    }

    private companion object {
        const val PREFS = "learning-session"
        const val KEY_SESSION = "route-session-v1"
    }
}
