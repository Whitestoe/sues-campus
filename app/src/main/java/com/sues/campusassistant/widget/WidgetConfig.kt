package com.sues.campusassistant.widget

import com.sues.campusassistant.ui.appearance.BackgroundMode
import org.json.JSONObject

enum class WidgetKind(val title: String, val page: String) {
    NEXT_CLASS("下一节课", "ACADEMIC"),
    EXAMS("考试安排", "EXAMS"),
    LEARNING("学习通", "LEARNING"),
    CAMPUS_CARD("校园卡", "CAMPUS_CARD"),
}

enum class WidgetSize {
    SMALL,
    LARGE;

    companion object {
        private const val LARGE_MIN_WIDTH_DP = 250

        fun forWidth(widthDp: Int): WidgetSize = when {
            widthDp <= 0 -> LARGE
            widthDp >= LARGE_MIN_WIDTH_DP -> LARGE
            else -> SMALL
        }
    }
}

data class WidgetConfig(
    val kind: WidgetKind,
    val themePreset: String? = null,
    val backgroundMode: BackgroundMode? = null,
    val solidColor: Long? = null,
    val opacity: Float = DEFAULT_OPACITY,
) {
    fun normalized(): WidgetConfig = copy(
        themePreset = null,
        backgroundMode = null,
        solidColor = null,
        opacity = DEFAULT_OPACITY,
    )

    fun toJson(): String {
        val value = normalized()
        return JSONObject()
            .put("kind", value.kind.name)
            .put("themePreset", value.themePreset ?: JSONObject.NULL)
            .put("backgroundMode", value.backgroundMode?.name ?: JSONObject.NULL)
            .put("solidColor", value.solidColor ?: JSONObject.NULL)
            .put("opacity", value.opacity.toDouble())
            .toString()
    }

    companion object {
        const val DEFAULT_OPACITY = 0.92f

        fun fromJson(raw: String, fallbackKind: WidgetKind): WidgetConfig {
            val root = JSONObject(raw)
            return WidgetConfig(
                kind = runCatching { WidgetKind.valueOf(root.optString("kind")) }
                    .getOrDefault(fallbackKind),
                themePreset = root.optString("themePreset").takeIf(String::isNotBlank),
                backgroundMode = runCatching {
                    BackgroundMode.valueOf(root.optString("backgroundMode"))
                }.getOrNull(),
                solidColor = if (root.has("solidColor") && !root.isNull("solidColor")) {
                    root.optLong("solidColor")
                } else {
                    null
                },
                opacity = root.optDouble("opacity", DEFAULT_OPACITY.toDouble()).toFloat(),
            ).normalized()
        }
    }
}
