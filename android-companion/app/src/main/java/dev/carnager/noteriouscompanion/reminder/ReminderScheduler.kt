package dev.carnager.noteriouscompanion.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.carnager.noteriouscompanion.model.ReminderItem
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {
    private val workManager = WorkManager.getInstance(context)
    private val reminderDeliveryRepository = ReminderDeliveryRepository(context)

    suspend fun cancelAll() {
        workManager.cancelAllWorkByTag(WORK_TAG)
        reminderDeliveryRepository.retain(emptySet())
    }

    suspend fun scheduleFrom(reminders: List<ReminderItem>) {
        workManager.cancelAllWorkByTag(WORK_TAG)
        val now = LocalDateTime.now()
        val activeReminderIds = mutableSetOf<String>()

        reminders.asSequence()
            .filter { it.key.isNotBlank() }
            .filter { !it.remind.isNullOrBlank() }
            .forEach { reminder ->
                val remindRaw = reminder.remind ?: return@forEach
                val remindAt = ReminderTimeParser.parseRemindAt(remindRaw) ?: return@forEach
                val reminderId = reminderId(reminder.key, remindRaw)
                activeReminderIds += reminderId

                if (reminderDeliveryRepository.wasDelivered(reminderId)) {
                    return@forEach
                }

                val lateness = Duration.between(remindAt, now)
                val delay = when {
                    remindAt.isAfter(now) -> Duration.between(now, remindAt).toMillis().coerceAtLeast(0L)
                    lateness <= REMINDER_GRACE_PERIOD -> 0L
                    else -> return@forEach
                }

                val input = Data.Builder()
                    .putString(ReminderWorker.KEY_REMINDER_KEY, reminder.key)
                    .putString(ReminderWorker.KEY_TITLE, reminder.title)
                    .putString(ReminderWorker.KEY_REMIND, remindRaw)
                    .putString(ReminderWorker.KEY_CONTENT, reminder.content)
                    .putString(ReminderWorker.KEY_CLICK, reminder.click)
                    .build()

                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(input)
                    .addTag(WORK_TAG)
                    .build()

                workManager.enqueueUniqueWork(
                    uniqueName(reminder.key),
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }

        reminderDeliveryRepository.retain(activeReminderIds)
    }

    private fun uniqueName(reminderKey: String): String = "reminder:$reminderKey"

    companion object {
        private const val WORK_TAG = "silverbullet-reminder"
        private val REMINDER_GRACE_PERIOD: Duration = Duration.ofHours(2)

        fun reminderId(reminderKey: String, remindRaw: String): String = "$reminderKey|$remindRaw"
    }
}
