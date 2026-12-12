package com.example.lockwidgets

import android.content.Context

/**
 * 4.0 (his decision): the gap between the adhan and the iqama is a per-prayer setting, not a
 * constant. 0 means "no iqama" for that prayer. Shuruq has no iqama at all, and Friday Dhuhr
 * keeps its 3.3.3 rule (no iqama reminder), both unchanged.
 *
 * Read by the iqama alarm (PrayerAlertScheduler), both widgets and the countdown card through
 * PrayerPhase. The values live in SharedPreferences, and a small in-memory copy keeps the
 * context-free readers (widgets, PrayerPhase) in step; load() is called from every entry point.
 */
object IqamaMinutes {
    private const val PREFS = "iqama_prefs"
    const val MAX = 60

    private val DEFAULTS = intArrayOf(25, 0, 20, 20, 10, 20)

    @Volatile
    private var cache: IntArray = DEFAULTS.copyOf()

    fun defaults(): IntArray = DEFAULTS.copyOf()

    fun get(prayer: Int): Int = if (prayer in cache.indices) cache[prayer] else 0

    fun load(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        cache = IntArray(6) { p.getInt("minutes_$it", DEFAULTS[it]).coerceIn(0, MAX) }
    }

    fun set(context: Context, prayer: Int, minutes: Int) {
        if (prayer !in 0..5) return
        val v = minutes.coerceIn(0, MAX)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("minutes_$prayer", v).apply()
        val next = cache.copyOf()
        next[prayer] = v
        cache = next
        try { com.example.utils.WearSync.push(context) } catch (_: Throwable) {}
    }
}
