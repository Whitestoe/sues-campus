package com.sues.campusassistant.ui.appearance

import android.content.Context
import java.io.File

class AppearanceStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("appearance-settings", Context.MODE_PRIVATE)

    fun read(): AppearanceSettings = preferences.getString(KEY_SETTINGS, null)
        ?.let { raw -> runCatching { AppearanceSettings.fromJson(raw) }.getOrNull() }
        ?: AppearanceSettings()

    fun write(settings: AppearanceSettings) {
        preferences.edit().putString(KEY_SETTINGS, settings.normalized().toJson()).apply()
    }

    fun clear() {
        preferences.edit().clear().commit()
        directory().deleteRecursively()
    }

    fun deleteBackground() {
        backgroundFile().delete()
        previewFile().delete()
    }

    fun backgroundFile(): File = File(directory(), AppearanceFiles.BACKGROUND)
    fun previewFile(): File = File(directory(), AppearanceFiles.PREVIEW)

    fun persistedImage(settings: AppearanceSettings, preview: Boolean = true): File? {
        if (settings.normalized().imagePath != AppearanceFiles.BACKGROUND) return null
        return (if (preview) previewFile() else backgroundFile()).takeIf(File::isFile)
    }

    private fun directory(): File = File(context.filesDir, AppearanceFiles.DIRECTORY)

    private companion object {
        const val KEY_SETTINGS = "settings-v1"
    }
}
