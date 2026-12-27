package com.wathakker.wear

import android.content.Context
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.calculation.PrayerTimesCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One prayer time. [id] is 0 Fajr, 1 Sunrise, 2 Dhuhr, 3 Asr, 4 Maghrib, 5 Isha. */
data class Slot(val id: Int, val name: String, val at: Long)

class PrayerState(
    val now: Long,
    val today: List<Slot>,      // six slots for today
    val prev: Slot,             // last time that already passed
    val next: Slot,             // next time (may be tomorrow's Fajr)
    val nextFajrTomorrow: Slot
) {
    val progress: Float get() = max(0.02f, min(1f, (now - prev.at).toFloat() / max(1L, next.at - prev.at).toFloat()))
}

object Prayer {
    private val namesAr = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    private val namesEn = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha")
    val names: List<String> get() = if (Loc.en) namesEn else namesAr
    // Default location until a phone sync exists: Cairo.
    const val DEFAULT_LAT = 30.0444
    const val DEFAULT_LON = 31.2357
    const val DEFAULT_CITY = "القاهرة"

    private fun coords(c: Context): Pair<Double, Double> {
        val p = c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        if (p.getInt("locmode", 0) == 1 && p.contains("gps_lat")) return Pair(
            java.lang.Double.longBitsToDouble(p.getLong("gps_lat", 0L)), java.lang.Double.longBitsToDouble(p.getLong("gps_lon", 0L)))
        return Pair(
            java.lang.Double.longBitsToDouble(p.getLong("lat", java.lang.Double.doubleToLongBits(DEFAULT_LAT))),
            java.lang.Double.longBitsToDouble(p.getLong("lon", java.lang.Double.doubleToLongBits(DEFAULT_LON)))
        )
    }

    data class DisplayConfig(val h24: Boolean = false, val hijriOffsetDays: Int = 0)
    @Volatile private var displayConfig = DisplayConfig()

    private fun parseAdj(raw: String?): IntArray? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 6) return null
        return IntArray(6) { i -> parts[i].trim().toIntOrNull() ?: 0 }
    }

    private fun day(c: Context, offsetDays: Int, now: Long): List<Slot> {
        val (lat, lon) = coords(c)
        val p = c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        val method = CalculationMethod.fromId(p.getInt("calc_method", CalculationMethod.EGYPTIAN.id))
        val asrFactor = if (p.getInt("asr_juristic", 0) == 1) 2 else 1
        val highLatRule = p.getInt("high_lat_rule", 0)
        val adj = parseAdj(p.getString("adj", null))
        displayConfig = displayConfig.copy(hijriOffsetDays = p.getInt("hijri_offset", 0))
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = now
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        // Original Oct26 watch day anchor: use the day's noon offset across DST changes.
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val d = PrayerTimesCalculator.calculateAll(cal, lat, lon, method, asrFactor, highLatRule, adj)
        val t = longArrayOf(d.fajr, d.sunrise, d.dhuhr, d.asr, d.maghrib, d.isha)
        // Jumuah: on Friday the Dhuhr slot is displayed as الجمعة / Jumuah (no iqama, matches the phone app).
        val ns = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY)
            names.toMutableList().apply { set(2, if (Loc.en) "Jumuah" else "الجمعة") } else names
        return t.mapIndexed { i, v -> Slot(i, ns[i], v) }
    }

    data class TimelineDays(
        val yesterday: List<Slot>,
        val today: List<Slot>,
        val tomorrow: List<Slot>,
        val dayAfterTomorrow: List<Slot>
    )

    /** Load language and display preferences (h24, hijri offset) without running astronomy. */
    internal fun loadDisplayConfig(c: Context) {
        val sp = c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        displayConfig = DisplayConfig(
            h24 = sp.getBoolean("h24", false),
            hijriOffsetDays = sp.getInt("hijri_offset", 0)
        )
        Loc.refresh(c)
    }

    /** Precompute four day windows once for a 24-hour complication/tile timeline. */
    internal fun timelineDays(c: Context, now: Long): TimelineDays {
        loadDisplayConfig(c)
        return TimelineDays(day(c, -1, now), day(c, 0, now), day(c, 1, now), day(c, 2, now))
    }

    private fun sameLocalDate(a: Long, b: Long): Boolean {
        val ca = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = a }
        val cb = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    internal fun stateAt(now: Long, yesterday: List<Slot>, today: List<Slot>, tomorrow: List<Slot>, dayAfterTomorrow: List<Slot>): PrayerState {
        val all = yesterday + today + tomorrow + dayAfterTomorrow
        val next = all.firstOrNull { it.at > now } ?: dayAfterTomorrow.first()
        val prev = all.lastOrNull { it.at <= now } ?: yesterday.last()
        val isDayAfter = sameLocalDate(now, dayAfterTomorrow.first().at)
        val isTomorrow = !isDayAfter && sameLocalDate(now, tomorrow.first().at)
        val currentDay = when {
            isDayAfter -> dayAfterTomorrow
            isTomorrow -> tomorrow
            else -> today
        }
        val nextFajrTomorrow = if (isTomorrow || isDayAfter) dayAfterTomorrow.first() else tomorrow.first()
        return PrayerState(now, currentDay, prev, next, nextFajrTomorrow)
    }

    internal fun iqamaAt(
        c: Context,
        now: Long,
        yesterday: List<Slot>,
        today: List<Slot>,
        tomorrow: List<Slot>,
        dayAfterTomorrow: List<Slot> = emptyList(),
        gaps: IntArray = IqamaSync.allMinutes(c)
    ): Iqama? {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        val allSlots = yesterday + today + tomorrow + dayAfterTomorrow
        for (slot in allSlots) {
            if (slot.id == 1 || slot.at > now) continue
            val minutes = gaps.getOrElse(slot.id) { 0 }
            if (minutes <= 0) continue
            cal.timeInMillis = slot.at
            if (slot.id == 2 && cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) continue
            val at = slot.at + minutes * 60_000L
            if (now <= at) return Iqama(slot, at)
        }
        return null
    }

    /** One prayer's iqama window: [prayer] is the adhan slot, [at] is the iqama time. */
    data class Iqama(val prayer: Slot, val at: Long)

    /** 4.0: the gap comes from the phone (see [IqamaSync]); defaults apply when it is absent. */
    fun iqamaMinutes(c: Context, prayer: Int): Int = IqamaSync.minutes(c, prayer)

    /** The active iqama window at [now], if any: after an adhan and until its iqama time. */
    fun iqamaNow(c: Context, now: Long = System.currentTimeMillis()): Iqama? {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        val gaps = IqamaSync.allMinutes(c)
        for (off in -1..0) {
            for (sl in day(c, off, now)) {
                if (sl.id == 1 || sl.at > now) continue
                val mins = gaps.getOrElse(sl.id) { 0 }
                if (mins <= 0) continue
                cal.timeInMillis = sl.at
                if (sl.id == 2 && cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) continue
                val iq = sl.at + mins * 60000L
                if (now <= iq) return Iqama(sl, iq)
            }
        }
        return null
    }

    /** Next of the five prayers (no sunrise) strictly after [now]. */
    fun nextAdhan(c: Context, now: Long = System.currentTimeMillis()): Slot? {
        for (off in 0..2) for (sl in day(c, off, now)) if (sl.id != 1 && sl.at > now) return sl
        return null
    }

    var h24: Boolean
        get() = displayConfig.h24
        set(value) { displayConfig = displayConfig.copy(h24 = value) }

    fun compute(c: Context, now: Long = System.currentTimeMillis()): PrayerState {
        loadDisplayConfig(c)
        val y = day(c, -1, now); val t = day(c, 0, now); val n = day(c, 1, now)
        val all = y + t + n
        val next = all.firstOrNull { it.at > now } ?: n.first()
        val prev = all.lastOrNull { it.at <= now } ?: y.last()
        return PrayerState(now, t, prev, next, n[0])
    }

    // 4.2.5: the formatter is cached per pattern instead of being built on every formatted time.
    // Always sync timeZone to TimeZone.getDefault() so timezone changes take effect immediately.
    private val fmtCache = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
        override fun initialValue(): HashMap<String, SimpleDateFormat> = HashMap()
    }
    private fun fmt(p: String, ms: Long): String {
        val sdf = fmtCache.get()!!.getOrPut(p) { SimpleDateFormat(p, Locale.ENGLISH) }
        val tz = TimeZone.getDefault()
        if (sdf.timeZone != tz) sdf.timeZone = tz
        return sdf.format(Date(ms))
    }

    /** "05:32 ص" */
    fun time12(ms: Long): String {
        if (displayConfig.h24) return fmt("HH:mm", ms)
        val cal = Calendar.getInstance(); cal.timeInMillis = ms
        val ap = if (cal.get(Calendar.HOUR_OF_DAY) < 12) T("ص", "AM") else T("م", "PM")
        return fmt("hh:mm", ms) + " " + ap
    }

    fun time24(ms: Long): String = fmt("HH:mm", ms)

    /** HH:MM remaining. */
    fun hhmm(deltaMs: Long): String {
        val m = max(0L, deltaMs / 60000)
        return String.format(Locale.ENGLISH, "%02d:%02d", m / 60, m % 60)
    }

    private fun hours(h: Long) = when {
        h == 1L -> "ساعة"; h == 2L -> "ساعتان"; h in 3..10 -> "$h ساعات"; else -> "$h ساعة"
    }
    private fun mins(m: Long) = when {
        m == 1L -> "دقيقة"; m == 2L -> "دقيقتان"; m in 3..10 -> "$m دقائق"; else -> "$m دقيقة"
    }

    /** "ساعتان و 29 دقيقة", same wording as the phone widget. */
    fun remainingText(deltaMs: Long): String {
        val total = max(0L, deltaMs / 60000)
        val h = total / 60; val m = total % 60
        if (Loc.en) return when { h == 0L -> "$m min"; m == 0L -> "$h hr"; else -> "$h hr $m min" }
        return when {
            h == 0L -> mins(m)
            m == 0L -> hours(h)
            else -> hours(h) + " و " + mins(m)
        }
    }

    private val weekdaysEn = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    private val gregMonthsEn = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val hijriMonthsEn = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Shaaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah")
    private val weekdays = listOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    private val gregMonths = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
    private val hijriMonths = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")

    /**
     * 4.2.5: the tile and every complication ask for the same three date strings several times per
     * request (once per timeline entry). They only change with the day, timezone, language and Hijri
     * offset, so they are memoised on exactly that.
     */
    private val dateTextCache = object : android.util.LruCache<String, String>(64) {}
    private fun localDay(ms: Long): Long =
        Math.floorDiv(ms + TimeZone.getDefault().getOffset(ms).toLong(), 86_400_000L)
    private fun cachedDate(kind: String, ms: Long, produce: () -> String): String {
        val key = kind + "|" + localDay(ms) + "|" + TimeZone.getDefault().id + "|" + Loc.en + "|" + displayConfig.hijriOffsetDays
        dateTextCache.get(key)?.let { return it }
        val v = produce()
        dateTextCache.put(key, v)
        return v
    }
    fun weekday(ms: Long): String = cachedDate("w", ms) {
        val c = Calendar.getInstance(); c.timeInMillis = ms
        if (Loc.en) weekdaysEn[c.get(Calendar.DAY_OF_WEEK) - 1].take(3) else weekdays[c.get(Calendar.DAY_OF_WEEK) - 1]
    }
    fun gregDate(ms: Long): String = cachedDate("g", ms) {
        val c = Calendar.getInstance(); c.timeInMillis = ms
        c.get(Calendar.DAY_OF_MONTH).toString() + " " + (if (Loc.en) gregMonthsEn[c.get(Calendar.MONTH)].take(3) else gregMonths[c.get(Calendar.MONTH)])
    }
    fun hijri(ms: Long): String = cachedDate("h", ms) {
        val h = hijriDate(ms)
        h.get(java.time.temporal.ChronoField.DAY_OF_MONTH).toString() + " " +
            (if (Loc.en) hijriMonthsEn else hijriMonths)[h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1]
    }

    private fun hijriDate(ms: Long) = java.time.chrono.HijrahDate.from(
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate().plusDays(displayConfig.hijriOffsetDays.toLong())
    )
    fun hijriDay(ms: Long): String = hijriDate(ms).get(java.time.temporal.ChronoField.DAY_OF_MONTH).toString()
    fun hijriMonth(ms: Long): String = (if (Loc.en) hijriMonthsEn else hijriMonths)[hijriDate(ms).get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1]

    /** Initial great-circle bearing to the Kaaba, degrees 0..360. */
    fun coordinates(c: Context): Pair<Double, Double> = coords(c)

    fun qiblaBearing(c: Context): Float {
        val (lat, lon) = coords(c)
        val kLat = Math.toRadians(21.4225); val kLon = Math.toRadians(39.8262)
        val p1 = Math.toRadians(lat); val dl = kLon - Math.toRadians(lon)
        val y = sin(dl) * cos(kLat)
        val x = cos(p1) * sin(kLat) - sin(p1) * cos(kLat) * cos(dl)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    private val dirs = listOf("شمال", "شمال شرق", "شرق", "جنوب شرق", "جنوب", "جنوب غرب", "غرب", "شمال غرب")
    /** 4.2.5: hoisted - the English list was allocated on every call. */
    private val dirsEn = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    fun directionName(deg: Float): String = (if (Loc.en) dirsEn else dirs)[(((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)]
}
