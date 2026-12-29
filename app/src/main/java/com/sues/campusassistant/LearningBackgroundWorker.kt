package com.sues.campusassistant

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sues.campusassistant.data.ChaoxingClient
import com.sues.campusassistant.data.ChaoxingSessionExpiredException
import com.sues.campusassistant.data.LearningCommitDecision
import com.sues.campusassistant.data.LearningMonitorStore
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.data.LearningSessionStore
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningSnapshot
import java.io.IOException
import kotlinx.coroutines.CancellationException

class LearningBackgroundWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        return try {
            if (isStopped) return Result.success()
            // 用户已关闭监听时不再用后台结果覆盖本机缓存。
            if (!LearningMonitorStore.isEnabled(context)) return Result.success()
            val store = LearningStore(context)
            val sessionStore = LearningSessionStore(context)
            val started = store.readState()
            val previous = started.snapshot
            val routeSession = sessionStore.read()
            if (isStopped) return Result.success()
            val snapshot = ChaoxingClient().fetch(
                courses = routeSession?.courses,
                homeworkUrls = routeSession?.homeworkUrls.orEmpty(),
            )
            if (isStopped) return Result.success()
            // 后台直连接口可能因缺少 WebView 课程上下文返回空结果，不能覆盖已有缓存。
            if (snapshot.items.isEmpty() && previous?.items?.isNotEmpty() == true) {
                return Result.success()
            }
            // 读取旧快照后网络请求可能耗时很久：写入前在锁内再检查任务停止、监听开关、
            // 路由会话是否仍是同一份，并通过 revision 防止旧快照覆盖前台刚写入的新快照。
            val decision = store.commit(
                snapshot = snapshot,
                started = started.stamp,
                requireSameRevision = true,
            ) {
                !isStopped &&
                    LearningMonitorStore.isEnabled(context) &&
                    sessionStore.read()?.savedAt == routeSession?.savedAt
            }
            if (decision != LearningCommitDecision.COMMITTED) {
                return Result.success()
            }
            LearningReminderScheduler.refresh(context, snapshot)
            previous?.let { notifyNewItems(context, it, snapshot) }
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: ChaoxingSessionExpiredException) {
            notifyLoginExpired(context)
            Result.failure()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: Throwable) {
            Result.failure()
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
                .setContentTitle(L10n.str(R.string.str_0504))
                .setContentText(preview)
                .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
                .setContentIntent(openAppIntent(context))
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
                .setContentTitle(L10n.str(R.string.str_0505))
                .setContentText(L10n.str(R.string.str_0506))
                .setContentIntent(openAppIntent(context))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build(),
        )
    }

    /** 点击通知回到 App；Android 12+ 必须显式声明可变性。 */
    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                L10n.str(R.string.str_0507),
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
    private const val UNIQUE_NOW = "learning-background-refresh-now"

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NOW)
    }

    /** 学习通通知到达时立即排队；Worker 不会启动 WebView 或占用主界面。 */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<LearningBackgroundWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NOW,
            // REPLACE 会取消正在跑的同步；追加到队尾既去重又不会打断当前任务。
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
    }
}
