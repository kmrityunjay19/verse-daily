package com.versedaily.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.versedaily.app.VerseDailyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Restores the daily reminder after reboot or a clock/time-zone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as VerseDailyApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = app.container
                val settings = container.settingsRepository.current()
                if (settings.reminderEnabled) {
                    container.scheduler.schedule(settings.reminderMinute)
                }
            } catch (_: Throwable) {
                // Ignore; the user can toggle the reminder again in Settings.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
