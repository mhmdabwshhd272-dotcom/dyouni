package com.smartdebt.manager

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.smartdebt.manager.utils.notifications.OverdueReminderWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class SmartDebtApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        CrashLogger.install(base)
    }

    override fun onCreate() {
        super.onCreate()

        // Notifications are an optional background feature. A WorkManager setup
        // problem must never prevent the debt manager itself from opening.
        try {
            OverdueReminderWorker.createChannel(this)
            scheduleOverdueReminders()
        } catch (exception: Exception) {
            Log.e(TAG, "Could not initialize overdue-debt reminders", exception)
        }
    }

    private fun scheduleOverdueReminders() {
        val request = PeriodicWorkRequestBuilder<OverdueReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(millisUntilNextReminder(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            OverdueReminderWorker.NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    /** Schedule the next reminder for 09:00 local time, today if it has not passed. */
    private fun millisUntilNextReminder(): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    }

    companion object {
        private const val TAG = "SmartDebtApplication"
    }
}
