package com.notex.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.notex.app.MainActivity
import com.notex.app.R
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL_ID = "notex_reminders"

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "NoteX Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled reminders for NoteX tasks and notes"
        }
        mgr.createNotificationChannel(channel)
    }

    fun schedule(
        context: Context,
        uniqueKey: String,
        title: String,
        body: String,
        triggerAtMs: Long,
        targetType: String,
        targetId: String
    ) {
        val delayMs = (triggerAtMs - System.currentTimeMillis()).coerceAtLeast(1000L)
        val input = Data.Builder()
            .putString("title", title)
            .putString("body", body)
            .putString("targetType", targetType)
            .putString("targetId", targetId)
            .build()
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reminder_$uniqueKey",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    fun cancel(context: Context, uniqueKey: String) {
        WorkManager.getInstance(context).cancelUniqueWork("reminder_$uniqueKey")
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ReminderScheduler.ensureChannel(applicationContext)
        val title = inputData.getString("title") ?: "NoteX Reminder"
        val body = inputData.getString("body") ?: "You have a scheduled item."
        val targetType = inputData.getString("targetType") ?: "note"
        val targetId = inputData.getString("targetId") ?: ""

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_type", targetType)
            putExtra("open_id", targetId)
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            targetId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notex_ribbon)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(targetId.hashCode(), notif)
        return Result.success()
    }
}
