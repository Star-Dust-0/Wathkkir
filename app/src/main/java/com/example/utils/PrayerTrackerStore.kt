package com.example.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 3.7.0 (his request): which of the five prayers he has performed, kept per day so the tracker
 * can walk back to earlier dates.
 *
 * Stored in SharedPreferences rather than a new table: one boolean per prayer per day, no
 * schema migration, and a notification action can write it from a broadcast receiver without
 * opening the database. [revision] is bumped on every write so an open tracker screen and the
 * notification action stay in step.
 */
object PrayerTrackerStore {
    private const val PREFS = "prayer_tracker"

    /** Fajr, Dhuhr, Asr, Maghrib, Isha - the same order the app uses everywhere. */
    const val PRAYER_COUNT = 5

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun dateKey(cal: Calendar): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    fun todayKey(): String = dateKey(Calendar.getInstance())

    /**
     * 3.7.1: the alert bells number six slots (Fajr 0, Shuruq 1, Dhuhr 2, Asr 3, Maghrib 4, Isha 5)
     * while the tracker keeps the five prayers (Fajr 0 ... Isha 4). The notification button used to
     * pass the bell number straight through, so Isha (5) was dropped and Dhuhr/Asr/Maghrib marked
     * the prayer before them. -1 = nothing to track (Shuruq).
     */
    fun trackerIndexOfAlert(alertPrayer: Int): Int = when (alertPrayer) {
        0 -> 0
        2 -> 1
        3 -> 2
        4 -> 3
        5 -> 4
        else -> -1
    }

    private fun key(date: String, prayer: Int) = "done_${date}_$prayer"

    fun isDone(c: Context, date: String, prayer: Int): Boolean = sp(c).getBoolean(key(date, prayer), false)

    fun doneSet(c: Context, date: String): Set<Int> =
        (0 until PRAYER_COUNT).filter { isDone(c, date, it) }.toSet()

    fun setDone(c: Context, date: String, prayer: Int, done: Boolean) {
        if (prayer !in 0 until PRAYER_COUNT) return
        sp(c).edit().putBoolean(key(date, prayer), done).apply()
        _revision.value = _revision.value + 1
    }

    fun toggle(c: Context, date: String, prayer: Int) = setDone(c, date, prayer, !isDone(c, date, prayer))

    // 3.7.0: the home-screen reminder card. "لا" and the X put that prayer away for the rest of
    // the day, so the card never nags twice about the same prayer; it comes back tomorrow.
    private fun dismissKey(date: String, prayer: Int) = "dismissed_${date}_$prayer"

    fun isReminderDismissed(c: Context, date: String, prayer: Int): Boolean =
        sp(c).getBoolean(dismissKey(date, prayer), false)

    fun dismissReminder(c: Context, date: String, prayer: Int) {
        if (prayer !in 0 until PRAYER_COUNT) return
        sp(c).edit().putBoolean(dismissKey(date, prayer), true).apply()
        _revision.value = _revision.value + 1
    }
}
