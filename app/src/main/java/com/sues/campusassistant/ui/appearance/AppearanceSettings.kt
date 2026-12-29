package com.sues.campusassistant.ui.appearance

import org.json.JSONObject

enum class BackgroundMode { THEME, SOLID, IMAGE }

enum class AppearanceMode {
    SYSTEM,
    LIGHT,
    DARK;

    fun resolveThemeMode(systemDark: Boolean): ThemeMode = when (this) {
        SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        LIGHT -> ThemeMode.LIGHT
        DARK -> ThemeMode.DARK
    }
}

private fun Float.finiteOr(default: Float): Float = if (isFinite()) this else default

data class AppearanceSettings(
    val schemaVersion: Int = 1,
    val themePreset: String = AppearancePalettes.AMOLED_BLACK,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val customAccent: Long? = null,
    val backgroundMode: BackgroundMode = BackgroundMode.THEME,
    val solidColor: Long? = null,
    val imagePath: String? = null,
    val imageScale: Float = 1.05f,
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f,
    val dimAmount: Float = 0.48f,
    val blurRadius: Float = 0f,
    val widgetOpacity: Float = 0.92f,
    val widgetCategoryThemes: Map<String, String> = emptyMap(),
    /**
     * 背景遮罩在可读安全下限之上额外增加的强度（0f..1f）。
     * 与固定的 dimAmount 安全下限分离，既保留旧设置兼容，也允许用户调节遮罩深浅。
     */
    val backgroundScrim: Float = 0f,
) {
    fun normalized(): AppearanceSettings {
        val preset = AppearancePalettes.find(themePreset).id
        val safeImagePath = imagePath?.takeIf { it == AppearanceFiles.BACKGROUND }
        val safeMode = if (backgroundMode == BackgroundMode.IMAGE && safeImagePath != null) {
            BackgroundMode.IMAGE
        } else {
            BackgroundMode.THEME
        }
        return copy(
            schemaVersion = 1,
            themePreset = preset,
            appearanceMode = appearanceMode,
            customAccent = null,
            backgroundMode = safeMode,
            solidColor = null,
            imagePath = safeImagePath,
            imageScale = 1f,
            imageOffsetX = 0f,
            imageOffsetY = 0f,
            dimAmount = 0.48f,
            blurRadius = blurRadius.finiteOr(0f).coerceIn(0f, 24f),
            widgetOpacity = widgetOpacity.finiteOr(0.92f).coerceIn(0.5f, 1f),
            widgetCategoryThemes = emptyMap(),
            backgroundScrim = backgroundScrim.finiteOr(0f).coerceIn(0f, 1f),
        )
    }

    fun toJson(): String = JSONObject()
        .put("schemaVersion", schemaVersion)
        .put("themePreset", themePreset)
        .put("appearanceMode", appearanceMode.name)
        .putNullable("customAccent", customAccent)
        .put("backgroundMode", backgroundMode.name)
        .putNullable("solidColor", solidColor)
        .putNullable("imagePath", imagePath)
        .put("imageScale", imageScale.toDouble())
        .put("imageOffsetX", imageOffsetX.toDouble())
        .put("imageOffsetY", imageOffsetY.toDouble())
        .put("dimAmount", dimAmount.toDouble())
        .put("blurRadius", blurRadius.toDouble())
        .put("widgetOpacity", widgetOpacity.toDouble())
        .put("backgroundScrim", backgroundScrim.toDouble())
        .put("widgetCategoryThemes", JSONObject().apply {
            widgetCategoryThemes.forEach { (key, value) -> put(key, value) }
        })
        .toString()

    companion object {
        fun fromJson(raw: String): AppearanceSettings {
            val root = JSONObject(raw)
            if (root.optInt("schemaVersion", 1) != 1) return AppearanceSettings()
            val categories = buildMap {
                root.optJSONObject("widgetCategoryThemes")?.let { values ->
                    values.keys().forEach { key -> put(key, values.optString(key)) }
                }
            }
            return AppearanceSettings(
                themePreset = root.optString("themePreset", AppearancePalettes.AMOLED_BLACK),
                appearanceMode = runCatching {
                    AppearanceMode.valueOf(
                        root.optString("appearanceMode", AppearanceMode.SYSTEM.name),
                    )
                }.getOrDefault(AppearanceMode.SYSTEM),
                customAccent = root.optNullableLong("customAccent"),
                backgroundMode = runCatching {
                    BackgroundMode.valueOf(root.optString("backgroundMode"))
                }.getOrDefault(BackgroundMode.THEME),
                solidColor = root.optNullableLong("solidColor"),
                imagePath = root.optString("imagePath").takeIf(String::isNotBlank),
                imageScale = root.optDouble("imageScale", 1.05).toFloat(),
                imageOffsetX = root.optDouble("imageOffsetX", 0.0).toFloat(),
                imageOffsetY = root.optDouble("imageOffsetY", 0.0).toFloat(),
                dimAmount = root.optDouble("dimAmount", 0.48).toFloat(),
                blurRadius = root.optDouble("blurRadius", 0.0).toFloat(),
                widgetOpacity = root.optDouble("widgetOpacity", 0.92).toFloat(),
                widgetCategoryThemes = categories,
                backgroundScrim = root.optDouble("backgroundScrim", 0.0).toFloat(),
            ).normalized()
        }

        private fun JSONObject.putNullable(key: String, value: Any?): JSONObject =
            put(key, value ?: JSONObject.NULL)

        private fun JSONObject.optNullableLong(key: String): Long? =
            if (has(key) && !isNull(key)) optLong(key) else null
    }
}

object AppearanceFiles {
    const val DIRECTORY = "appearance"
    const val BACKGROUND = "background.webp"
    const val PREVIEW = "background.preview.webp"
}
