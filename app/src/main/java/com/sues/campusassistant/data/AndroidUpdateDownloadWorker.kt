package com.sues.campusassistant.data

import android.app.NotificationChannel
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sues.campusassistant.MainActivity
import com.sues.campusassistant.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import com.sues.campusassistant.L10n

internal const val ANDROID_UPDATE_WORK_NAME = "android-app-update-download"
internal const val KEY_UPDATE_VERSION = "update_version"
internal const val KEY_UPDATE_APK_NAME = "update_apk_name"
internal const val KEY_UPDATE_APK_URL = "update_apk_url"
internal const val KEY_UPDATE_ASSET_SIZE = "update_asset_size"
internal const val KEY_UPDATE_SHA256 = "update_sha256"
internal const val KEY_UPDATE_NOTES = "update_notes"
internal const val KEY_UPDATE_PROGRESS = "update_progress"
internal const val KEY_UPDATE_FILE_PATH = "update_file_path"
internal const val KEY_UPDATE_ERROR = "update_error"
internal const val ACTION_OPEN_UPDATE_DIALOG =
    "com.sues.campusassistant.action.OPEN_UPDATE_DIALOG"

class AndroidUpdateDownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val release = releaseFrom(inputData) ?: return Result.failure(
            workDataOf(KEY_UPDATE_ERROR to L10n.str(R.string.str_0540))
        )
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        createChannel()
        setForeground(foregroundInfo(release, null))

        return try {
            var lastNotificationAt = 0L
            var lastNotifiedProgress = -1
            val file = AndroidUpdateClient(applicationContext).download(release) { progress ->
                val value = progress ?: 0
                setProgress(release.toProgressData(value))
                val now = System.currentTimeMillis()
                if (
                    value != lastNotifiedProgress &&
                    (value == 0 || value == 100 || now - lastNotificationAt >= 250L)
                ) {
                    manager.notify(
                        ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID,
                        progressNotification(release, value),
                    )
                    lastNotificationAt = now
                    lastNotifiedProgress = value
                }
            }
            val output = release.toData().toMutableWorkData().apply {
                putString(KEY_UPDATE_FILE_PATH, file.absolutePath)
                putInt(KEY_UPDATE_PROGRESS, 100)
            }.build()
            manager.notify(
                ANDROID_UPDATE_COMPLETE_NOTIFICATION_ID,
                completionNotification(release, success = true),
            )
            Result.success(output)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            val message = error.message ?: L10n.str(R.string.str_0541)
            if (error is IOException && runAttemptCount + 1 < MAX_WORK_ATTEMPTS) {
                manager.notify(
                    ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID,
                    retryNotification(release),
                )
                return Result.retry()
            }
            manager.notify(
                ANDROID_UPDATE_COMPLETE_NOTIFICATION_ID,
                completionNotification(release, success = false, message = message),
            )
            Result.failure(workDataOf(KEY_UPDATE_ERROR to message))
        }
    }

    private fun createChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                ANDROID_UPDATE_CHANNEL_ID,
                L10n.str(R.string.str_0542),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = L10n.str(R.string.str_0543)
                setShowBadge(false)
            }
        )
    }

    private fun foregroundInfo(release: AndroidAppRelease, progress: Int?): ForegroundInfo {
        val notification = progressNotification(release, progress)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(ANDROID_UPDATE_PROGRESS_NOTIFICATION_ID, notification)
        }
    }

    private fun progressNotification(
        release: AndroidAppRelease,
        progress: Int?,
    ): Notification =
        NotificationCompat.Builder(applicationContext, ANDROID_UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(L10n.str(R.string.str_0790, release.versionName))
            .setContentText(
                progress?.let { L10n.str(R.string.str_0791, it) }
                    ?: L10n.str(R.string.str_0792)
            )
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(100, progress ?: 0, progress == null)
            .setContentIntent(openAppPendingIntent())
            .build()

    private fun retryNotification(release: AndroidAppRelease): Notification =
        NotificationCompat.Builder(applicationContext, ANDROID_UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(L10n.str(R.string.str_0793, release.versionName))
            .setContentText(L10n.str(R.string.str_0544))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(0, 0, true)
            .setContentIntent(openAppPendingIntent())
            .build()

    private fun completionNotification(
        release: AndroidAppRelease,
        success: Boolean,
        message: String = "",
    ) = NotificationCompat.Builder(applicationContext, ANDROID_UPDATE_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(
            if (success) L10n.str(R.string.str_0794, release.versionName)
            else L10n.str(R.string.str_0795)
        )
        .setContentText(if (success) L10n.str(R.string.str_0545) else message)
        .setContentIntent(openAppPendingIntent())
        .setAutoCancel(true)
        .build()

    private fun openAppPendingIntent(): PendingIntent =
        PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java).apply {
                action = ACTION_OPEN_UPDATE_DIALOG
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun AndroidAppRelease.toProgressData(progress: Int): Data =
        toData().toMutableWorkData().apply {
            putInt(KEY_UPDATE_PROGRESS, progress)
        }.build()

    private fun AndroidAppRelease.toData(): Data = workDataOf(
        KEY_UPDATE_VERSION to versionName,
        KEY_UPDATE_APK_NAME to apkName,
        KEY_UPDATE_APK_URL to apkUrl,
        KEY_UPDATE_ASSET_SIZE to assetSize,
        KEY_UPDATE_SHA256 to sha256,
        KEY_UPDATE_NOTES to releaseNotes,
    )

    private fun Data.toMutableWorkData(): Data.Builder =
        Data.Builder()
            .putString(KEY_UPDATE_VERSION, getString(KEY_UPDATE_VERSION))
            .putString(KEY_UPDATE_APK_NAME, getString(KEY_UPDATE_APK_NAME))
            .putString(KEY_UPDATE_APK_URL, getString(KEY_UPDATE_APK_URL))
            .putLong(KEY_UPDATE_ASSET_SIZE, getLong(KEY_UPDATE_ASSET_SIZE, 0L))
            .putString(KEY_UPDATE_SHA256, getString(KEY_UPDATE_SHA256))
            .putString(KEY_UPDATE_NOTES, getString(KEY_UPDATE_NOTES))

    companion object {
        private const val MAX_WORK_ATTEMPTS = 5

        internal fun releaseFrom(data: Data): AndroidAppRelease? {
            val version = data.getString(KEY_UPDATE_VERSION) ?: return null
            val apkUrl = data.getString(KEY_UPDATE_APK_URL) ?: return null
            return AndroidAppRelease(
                versionName = version,
                apkName = data.getString(KEY_UPDATE_APK_NAME).orEmpty(),
                apkUrl = apkUrl,
                assetSize = data.getLong(KEY_UPDATE_ASSET_SIZE, 0L),
                sha256 = data.getString(KEY_UPDATE_SHA256).orEmpty(),
                releaseNotes = data.getString(KEY_UPDATE_NOTES).orEmpty(),
            )
        }
    }
}
