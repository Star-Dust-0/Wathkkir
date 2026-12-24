package com.wathakker.wear

import android.content.Context

/**
 * 4.0: the per-prayer iqama gap synced from the phone over the Data Layer.
 *
 * The phone puts one CSV string on the location item: "25,0,20,20,10,20" (Fajr..Isha, 0 = no
 * iqama). A missing, short or unreadable value falls back to the defaults, so an older phone, a
 * first sync or a corrupted item never breaks the countdown. [parse] is pure so it can be tested
 * without a device.
 */
object IqamaSync {
    const val KEY = "iqama"
    private const val PREFS = "wear_prefs"
    private val DEFAULT = mapOf(0 to 25, 2 to 20, 3 to 20, 4 to 10, 5 to 20)
    private const val MAX = 60

    /** Minutes for [prayer] out of [raw], or null when the string cannot answer for it. */
    fun parse(raw: String?, prayer: Int): Int? {
        if (raw.isNullOrBlank() || prayer !in 0..5) return null
        val v = raw.split(',').getOrNull(prayer)?.trim()?.toIntOrNull() ?: return null
        return v.coerceIn(0, MAX)
    }

    /** The value the countdown must use: synced when present, the phone-app default otherwise. */
    fun minutes(c: Context, prayer: Int): Int =
        parse(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null), prayer)
            ?: (DEFAULT[prayer] ?: 0)

    /**
     * 4.2.5: all six gaps from one preferences read and one split. The timeline builders call
     * iqamaMinutes() once per slot - up to ~40 reads of the same string per tile request.
     */
    fun allMinutes(c: Context): IntArray {
        val raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        val parts = if (raw.isNullOrBlank()) null else raw.split(',')
        return IntArray(6) { i ->
            val v = parts?.getOrNull(i)?.trim()?.toIntOrNull()
            v?.coerceIn(0, MAX) ?: (DEFAULT[i] ?: 0)
        }
    }

    fun store(c: Context, raw: String?) {
        if (raw.isNullOrBlank()) return
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, raw).apply()
    }
}
