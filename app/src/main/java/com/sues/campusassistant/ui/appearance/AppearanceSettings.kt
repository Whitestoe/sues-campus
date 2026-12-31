package com.sues.campusassistant.ui.appearance

import org.json.JSONObject
import kotlin.math.abs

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

/**
 * 图片背景下整屏遮罩的最低 alpha。允许较低值是为了让照片保持可见；
 * 接近该下限时，照片上的小字和半透明卡片不再保证满足 WCAG AA。
 */
const val MIN_BACKGROUND_SCRIM = 0.24f
const val DEFAULT_BACKGROUND_SCRIM = 0.48f

/** 高遮罩值：用于验证小字、半透明卡片和嵌套容器在复杂照片上仍有足够对比度。 */
const val READABLE_BACKGROUND_SCRIM = 0.85f

const val APPEARANCE_SCHEMA_VERSION = 2
private const val LEGACY_DEFAULT_BACKGROUND_SCRIM = 0.85f

data class AppearanceSettings(
    val schemaVersion: Int = APPEARANCE_SCHEMA_VERSION,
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
     * 图片背景整屏遮罩的实际 alpha（[MIN_BACKGROUND_SCRIM]..1f），1 完全不透明。
     * 默认值让图片保持可见；用户可调高以提升照片上小字和半透明卡片的可读性。
     */
    val backgroundScrim: Float = DEFAULT_BACKGROUND_SCRIM,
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
            schemaVersion = APPEARANCE_SCHEMA_VERSION,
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
            backgroundScrim = backgroundScrim.finiteOr(DEFAULT_BACKGROUND_SCRIM)
                .coerceIn(MIN_BACKGROUND_SCRIM, 1f),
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
            val version = root.optInt("schemaVersion", 1)
            if (version !in 1..APPEARANCE_SCHEMA_VERSION) return AppearanceSettings()
            val categories = buildMap {
                root.optJSONObject("widgetCategoryThemes")?.let { values ->
                    values.keys().forEach { key -> put(key, values.optString(key)) }
                }
            }
            val storedScrim = if (root.has("backgroundScrim") && !root.isNull("backgroundScrim")) {
                root.optDouble("backgroundScrim", DEFAULT_BACKGROUND_SCRIM.toDouble()).toFloat()
            } else {
                DEFAULT_BACKGROUND_SCRIM
            }
            // v1 没有可调遮罩，保存的 0.85 实际就是不可低于旧默认值；升级时一次性放宽到新默认。
            val migratedScrim = if (
                version < APPEARANCE_SCHEMA_VERSION &&
                storedScrim.isFinite() &&
                abs(storedScrim - LEGACY_DEFAULT_BACKGROUND_SCRIM) <= 0.0001f
            ) {
                DEFAULT_BACKGROUND_SCRIM
            } else {
                storedScrim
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
                backgroundScrim = migratedScrim,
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
