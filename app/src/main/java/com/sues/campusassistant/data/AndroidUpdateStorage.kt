package com.sues.campusassistant.data

import android.app.NotificationManager
import android.content.Context
import androidx.work.WorkManager
import java.io.File

internal const val ANDROID_UPDATE_CHANNEL_ID = "android-app-updates"
internal const val ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID = 9401
internal const val ANDROID_UPDATE_COMPLETE_NOTIFICATION_ID = 9402

object AndroidUpdateStorage {
    private const val UPDATE_DIRECTORY = "updates"
    private const val MAX_AGE_MS = 24L * 60L * 60L * 1_000L

    fun cleanupExpired(context: Context, now: Long = System.currentTimeMillis()) {
        val cutoff = now - MAX_AGE_MS
        updateDirectory(context)
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.lastModified() < cutoff }
            .forEach(File::delete)
    }

    fun clear(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(ANDROID_UPDATE_WORK_NAME)
        updateDirectory(context).deleteRecursively()
        context.getSharedPreferences("android-update-check", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID)
        manager.cancel(ANDROID_UPDATE_COMPLETE_NOTIFICATION_ID)
    }

    private fun updateDirectory(context: Context) =
        File(context.filesDir, UPDATE_DIRECTORY)
}
