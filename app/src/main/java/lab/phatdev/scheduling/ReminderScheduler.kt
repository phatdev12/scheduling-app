package lab.phatdev.scheduling

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME_PREFIX = "water_reminder_periodic_work_"
    const val PREFS_NAME = "water_reminder_prefs"
    const val KEY_REMINDERS_JSON = "reminders_json"
    const val WORK_DATA_REMINDER_NAME = "work_data_reminder_name"

    fun schedule(context: Context, reminderId: String, intervalMinutes: Long, reminderName: String) {
        val inputData = Data.Builder()
            .putString(WORK_DATA_REMINDER_NAME, reminderName)
            .build()

        val request = PeriodicWorkRequestBuilder<WaterReminderWorker>(
            intervalMinutes,
            TimeUnit.MINUTES
        ).setInputData(inputData)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            workName(reminderId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context, reminderId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(reminderId))
    }

    private fun workName(reminderId: String): String {
        return WORK_NAME_PREFIX + reminderId
    }
}
