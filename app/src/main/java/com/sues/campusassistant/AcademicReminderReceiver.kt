package com.sues.campusassistant

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.data.UjingStore

class AcademicReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title").orEmpty()
        val body = intent.getStringExtra("body").orEmpty()
        if (id == 0 || title.isBlank()) return
        val openApp = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(
            context,
            AcademicReminderScheduler.CHANNEL_ID,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
        if (intent.action == LaundryReminderScheduler.ACTION) {
            LaundryReminderScheduler.markReminded(
                context,
                intent.getStringExtra(LaundryReminderScheduler.EXTRA_REMINDER_KEY).orEmpty(),
            )
        }
    }
}

class AcademicReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        // 开机广播有 ~10s 处理上限；读存储 + 重排闹钟都是磁盘/跨进程工作，
        // 放到后台线程执行并延迟 finish，避免主线程超时被系统判定 ANR。
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                runCatching {
                    AcademicReminderScheduler.refresh(
                        appContext,
                        AcademicStoreProvider.read(appContext),
                    )
                }
                runCatching {
                    LearningReminderScheduler.refresh(appContext, LearningStore(appContext).read())
                }
                runCatching { rescheduleLaundryReminder(appContext) }
            } finally {
                // 任一提醒重排失败（存储损坏、系统服务异常等）都必须释放 goAsync，避免广播泄漏。
                pendingResult.finish()
            }
        }.start()
    }

    private fun rescheduleLaundryReminder(context: Context) {
        if (!LaundryReminderScheduler.isEnabled(context)) return
        // 持久订单在 UjingStore（AtomicFile + AndroidKeyStore 解密），只能在后台线程读取。
        val order = UjingStore(context).read()?.order
        if (order?.running == true) {
            // 是否过期、是否允许精确闹钟都交给 scheduler 判断，这里只负责重排仍在运行的订单。
            LaundryReminderScheduler.schedule(context, order)
        } else {
            LaundryReminderScheduler.cancel(context)
        }
    }
}
