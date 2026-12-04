package com.example.autoclockin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import androidx.work.OneTimeWorkRequest
import com.example.autoclockin.ClockInWorker
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            // Reschedule the periodic work
            schedulePeriodicWork(context)
        }
    }

    private fun schedulePeriodicWork(context: Context) {
        val prefs = Prefs.getInstance(context)

        // Only schedule if auto clock-in is enabled
        if (!prefs.autoClockInEnabled) return

        // Calculate initial delay until next clock-in time
        val initialDelay = calculateInitialDelay(prefs.clockInTimeMinutes)

        val workRequest = androidx.work.PeriodicWorkRequestBuilder<ClockInWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(
                androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "clock_in_periodic_work",
            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun calculateInitialDelay(clockInTimeMinutes: Int): Long {
        val calendar = java.util.Calendar.getInstance()
        val currentMinutes = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calendar.get(java.util.Calendar.MINUTE)
        val targetMinutes = clockInTimeMinutes

        var delayMinutes = targetMinutes - currentMinutes
        if (delayMinutes <= 0) {
            delayMinutes += 24 * 60 // Next day
        }

        return delayMinutes * 60 * 1000L
    }
}