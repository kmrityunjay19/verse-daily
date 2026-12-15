package com.versedaily.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.versedaily.app.VerseDailyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Shows today's verse notification, then schedules the next day's alarm. */
class DailyVerseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as VerseDailyApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = app.container
                val settings = container.settingsRepository.current()
                val resolved = container.repository.resolve(settings)
                val daily = container.repository.dailyVerse(LocalDate.now(), resolved.translation)
                NotificationHelper.showDailyVerse(context, daily)
                if (settings.reminderEnabled) {
                    container.scheduler.schedule(settings.reminderMinute)
                }
            } catch (_: Throwable) {
                // Nothing to do: the next alarm is rescheduled on the next app start or boot.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
