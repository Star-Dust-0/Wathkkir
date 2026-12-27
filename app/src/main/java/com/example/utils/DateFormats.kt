package com.example.utils

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Cached [SimpleDateFormat] instances.
 *
 * 4.2.5: `SimpleDateFormat(pattern, locale)` was being built inside list item bodies, per row and
 * per frame on the tracker and calendar screens. Building one is a locale lookup plus a pattern
 * parse; the format itself is thread-confined, so one cached instance per (thread, pattern, locale)
 * is both faster and safe. Callers keep the exact same pattern strings, so output is unchanged.
 */
object DateFormats {
    private val cache = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
        override fun initialValue(): HashMap<String, SimpleDateFormat> = HashMap()
    }

    fun of(pattern: String, locale: Locale): SimpleDateFormat {
        val map = cache.get()!!
        val key = locale.toLanguageTag() + "|" + pattern
        val sdf = map.getOrPut(key) { SimpleDateFormat(pattern, locale) }
        val tz = java.util.TimeZone.getDefault()
        if (sdf.timeZone != tz) sdf.timeZone = tz
        return sdf
    }

    fun format(pattern: String, locale: Locale, millis: Long): String =
        of(pattern, locale).format(java.util.Date(millis))
}
