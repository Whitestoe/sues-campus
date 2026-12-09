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
    /** 2×1：摘要档，只回答一个问题。 */
    T1,

    /** 2×2：一个主视觉 + 一条支撑信息。 */
    T2,

    /** 4×2：左右分栏，能再放 1~2 条列表。 */
    T3,

    /** 4×4：列表 3 条 + 页脚。 */
    T4;

    companion object {
        /** 断点来自设计规范：高度优先判摘要档，再按宽度和高度分四档。 */
        fun forBounds(widthDp: Int, heightDp: Int): WidgetSize = when {
            heightDp in 1..89 -> T1
            widthDp <= 0 || heightDp <= 0 -> T2
            widthDp <= 219 -> T2
            heightDp <= 199 -> T3
            else -> T4
        }

        fun forWidth(widthDp: Int): WidgetSize = forBounds(widthDp, 0)
    }
}

object WidgetLayoutPolicy {
    /** 每档最多显示几条列表项；0 表示该档不出现列表。 */
    fun rowCount(size: WidgetSize): Int = when (size) {
        WidgetSize.T1, WidgetSize.T2 -> 0
        WidgetSize.T3 -> 1
        WidgetSize.T4 -> 3
    }

    fun showFooter(size: WidgetSize): Boolean = size == WidgetSize.T4

    fun showTertiary(size: WidgetSize): Boolean =
        size == WidgetSize.T3 || size == WidgetSize.T4

    /** 2×1 只留标题与主视觉，次要行必须让位。 */
    fun showSecondary(size: WidgetSize): Boolean = size != WidgetSize.T1

    fun showBadge(size: WidgetSize): Boolean = size != WidgetSize.T1

    fun showDetail(size: WidgetSize): Boolean = size == WidgetSize.T4

    fun horizontalPaddingDp(size: WidgetSize): Int = when (size) {
        WidgetSize.T1 -> 12
        WidgetSize.T2 -> 12
        WidgetSize.T3 -> 16
        WidgetSize.T4 -> 16
    }

    fun verticalPaddingDp(size: WidgetSize): Int = when (size) {
        WidgetSize.T1 -> 8
        WidgetSize.T2 -> 12
        WidgetSize.T3 -> 14
        WidgetSize.T4 -> 16
    }

    fun titleSp(size: WidgetSize): Float = when (size) {
        WidgetSize.T1 -> 12f
        WidgetSize.T2 -> 12f
        WidgetSize.T3 -> 13f
        WidgetSize.T4 -> 13f
    }

    /**
     * 主视觉字号按档位**阶梯**给，不做线性缩放：
     * 中文课程名超过 26sp 会在两行内截断，字阶比档位更重要。
     */
    fun primarySp(size: WidgetSize): Float = when (size) {
        WidgetSize.T1 -> 22f
        WidgetSize.T2 -> 32f
        WidgetSize.T3 -> 38f
        WidgetSize.T4 -> 44f
    }

    fun titleMaxSp(size: WidgetSize): Float = when (size) {
        WidgetSize.T1 -> 16f
        WidgetSize.T2 -> 20f
        WidgetSize.T3 -> 22f
        WidgetSize.T4 -> 26f
    }

    fun secondarySp(size: WidgetSize): Float = when (size) {
        WidgetSize.T1 -> 12f
        WidgetSize.T2 -> 13f
        WidgetSize.T3 -> 13f
        WidgetSize.T4 -> 14f
    }

    fun rowSp(size: WidgetSize): Float = if (size == WidgetSize.T4) 13f else 12f

    fun footerSp(size: WidgetSize): Float = 11f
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
