package com.sues.campusassistant

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.sues.campusassistant.data.ChaoxingClient
import com.sues.campusassistant.data.ChaoxingSessionExpiredException
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningSnapshot
import java.util.concurrent.TimeUnit

class LearningBackgroundWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : Worker(appContext, workerParams) {
    override fun doWork(): Result {
        val context = applicationContext
        return try {
            val previous = LearningStore(context).read()
            val snapshot = ChaoxingClient().fetch()
            LearningStore(context).write(snapshot)
            LearningReminderScheduler.refresh(context, snapshot)
            previous?.let { notifyNewItems(context, it, snapshot) }
            Result.success()
        } catch (error: ChaoxingSessionExpiredException) {
            notifyLoginExpired(context)
            Result.failure()
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifyNewItems(
        context: Context,
        previous: LearningSnapshot,
        current: LearningSnapshot,
    ) {
        val known = previous.items.map(::key).toSet()
        val newItems = current.items.filter { it.active && key(it) !in known }
        if (newItems.isEmpty()) return
        if (!canNotify(context)) return
        createChannel(context)
        val preview = newItems.take(3).joinToString("；") {
            "${it.kind.label}：${it.course} · ${it.title}"
        }
        NotificationManagerCompat.from(context).notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("学习通有新事项")
                .setContentText(preview)
                .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build(),
        )
    }

    @SuppressLint("MissingPermission")
    private fun notifyLoginExpired(context: Context) {
        if (!canNotify(context)) return
        createChannel(context)
        NotificationManagerCompat.from(context).notify(
            NOTIFICATION_ID + 1,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("学习通登录已失效")
                .setContentText("后台更新已暂停，请打开校园通重新登录学习通")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build(),
        )
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "学习通后台更新",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun key(item: LearningItem): String =
        "${item.kind.name}|${item.id}|${item.course}|${item.title}"

    private companion object {
        const val CHANNEL_ID = "learning-background"
        const val NOTIFICATION_ID = 9201
    }
}

object LearningBackgroundScheduler {
    private const val UNIQUE_WORK = "learning-background-refresh"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<LearningBackgroundWorker>(
            15,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                10,
                TimeUnit.MINUTES,
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                UNIQUE_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
    }
}
