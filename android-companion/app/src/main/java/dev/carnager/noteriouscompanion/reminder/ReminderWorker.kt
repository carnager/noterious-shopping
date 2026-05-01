package dev.carnager.noteriouscompanion.reminder

import android.Manifest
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
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.carnager.noteriouscompanion.AppDestination
import dev.carnager.noteriouscompanion.AppLinks
import dev.carnager.noteriouscompanion.MainActivity

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    private val reminderDeliveryRepository = ReminderDeliveryRepository(appContext)

    override suspend fun doWork(): Result {
        ensureChannel(applicationContext)

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        val reminderKey = inputData.getString(KEY_REMINDER_KEY).orEmpty()
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "Reminder" }
        val contentOverride = inputData.getString(KEY_CONTENT)
        val remind = inputData.getString(KEY_REMIND).orEmpty()
        val click = inputData.getString(KEY_CLICK).orEmpty()
        val content = contentOverride?.takeIf(String::isNotBlank) ?: "From Noterious"

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = AppLinks.fromUri(android.net.Uri.parse(click))
                ?.let { android.net.Uri.parse(click) }
                ?: AppLinks.defaultUri(AppDestination.Shopping)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val notificationKey = reminderKey.ifBlank { title }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationKey.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(applicationContext)
            .notify(notificationKey.hashCode(), notification)
        if (reminderKey.isNotBlank() && remind.isNotBlank()) {
            reminderDeliveryRepository.markDelivered(
                ReminderScheduler.reminderId(reminderKey, remind),
            )
        }

        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "silverbullet_reminders"
        const val KEY_REMINDER_KEY = "reminder_key"
        const val KEY_TITLE = "title"
        const val KEY_REMIND = "remind"
        const val KEY_CONTENT = "content"
        const val KEY_CLICK = "click"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                return
            }
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Noterious Reminders",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Task and note reminders from Noterious Companion"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}
