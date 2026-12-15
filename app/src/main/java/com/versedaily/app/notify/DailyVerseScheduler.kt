package com.versedaily.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** Schedules one local alarm per day for the daily verse notification. */
class DailyVerseScheduler(private val context: Context) {

    fun schedule(minuteOfDay: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = pendingIntent()
        val hour = (minuteOfDay / 60).coerceIn(0, 23)
        val minute = (minuteOfDay % 60).coerceIn(0, 59)
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pendingIntent)
        }
        context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_NEXT_TRIGGER, next.timeInMillis)
            .apply()
    }

    fun cancel() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent())
        context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).edit().remove(KEY_NEXT_TRIGGER).apply()
    }

    fun nextTriggerMillis(): Long =
        context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).getLong(KEY_NEXT_TRIGGER, 0L)

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, DailyVerseReceiver::class.java).setAction(ACTION_DAILY_VERSE)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_DAILY_VERSE = "com.versedaily.app.action.DAILY_VERSE"
        const val REQUEST_CODE = 4101
        private const val META_PREFS = "reminder_meta"
        private const val KEY_NEXT_TRIGGER = "next_trigger_ms"
    }
}
