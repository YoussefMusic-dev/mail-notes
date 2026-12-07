package com.registry.mail.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.registry.mail.MainActivity
import com.registry.mail.data.Graph
import com.registry.mail.util.Dates
import java.util.concurrent.TimeUnit

object Work {
    const val CHANNEL = "reminders"
    const val DAILY = "daily_reminder"

    fun schedule(ctx: Context) {
        try {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE, req)
        } catch (t: Throwable) {
        }
    }

    fun cancel(ctx: Context) {
        try {
            WorkManager.getInstance(ctx).cancelUniqueWork(DAILY)
        } catch (t: Throwable) {
        }
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "التنبيهات والتذكيرات", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "تذكيرات المتابعة والنسخ الاحتياطي"
                    }
                )
            }
        }
    }

    fun notify(ctx: Context, id: Int, title: String, body: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            ensureChannel(ctx)
            val intent = Intent(ctx, MainActivity::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getActivity(ctx, id, intent, flags)
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(id, n)
        } catch (t: Throwable) {
        }
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        return try {
            val repo = Graph.repo(applicationContext)
            val prefs = repo.prefs
            if (!prefs.current.remindersEnabled) return Result.success()
            val today = Dates.today()
            val pending = repo.notifications.pendingFollowUps()
            val due = pending.filter { (it.followUpDate ?: Long.MAX_VALUE) <= today }
            if (due.isNotEmpty()) {
                Work.notify(
                    applicationContext,
                    1001,
                    "متابعات مستحقة اليوم",
                    "يوجد ${due.size} إشعار يحتاج متابعة: ${due.take(3).joinToString("، ") { it.title }}"
                )
            }
            val last = prefs.current.lastBackupAt
            val days = prefs.current.backupReminderDays
            if (days > 0 && (last == 0L || System.currentTimeMillis() - last > days * 86_400_000L)) {
                Work.notify(
                    applicationContext,
                    1002,
                    "تذكير بالنسخ الاحتياطي",
                    "لم يتم إنشاء نسخة احتياطية حديثة. يُنصح بإنشاء نسخة مشفّرة من الإعدادات."
                )
            }
            Result.success()
        } catch (t: Throwable) {
            Result.success()
        }
    }
}
