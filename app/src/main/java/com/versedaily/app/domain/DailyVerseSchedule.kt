package com.versedaily.app.domain

import java.time.LocalDate

/** Pure helpers for the daily verse schedule (day of year 1..366). */
object DailyVerseSchedule {

    fun dayOfYear(date: LocalDate): Int = date.dayOfYear.coerceIn(1, 366)

    fun normalize(dayOfYear: Int): Int = (((dayOfYear - 1) % 366) + 366) % 366 + 1

    fun formatReminderTime(minuteOfDay: Int): String {
        val h = (minuteOfDay / 60).coerceIn(0, 23)
        val m = (minuteOfDay % 60).coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}
