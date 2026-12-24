package com.wathakker.wear

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import java.time.Instant
import java.util.Calendar

/** Remaining time to the next prayer, with a progress ring on faces that draw one. Tapping opens the five prayer circles. */
open class PrayerComplicationService : ComplicationDataSourceService() {

    private fun tap(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, CirclesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** 0 = remaining countdown (and ranged ring); other values are the extra types, see [buildKind]. */
    open val kind: Int get() = 0

    /** Provider class name used for logging; debug previews spoof a real provider. */
    open val selfName: String get() = javaClass.name

    /** Countdown text style; previews override to compare native renderings. */
    // Native STOPWATCH countdown "7:53": minute-precise in every locale (Latin digits via the
    // library's Locale.US format). SHORT_DUAL_UNIT lost the minutes under an Arabic system
    // locale (7-char dual limit -> hour-ceil single unit), so STOPWATCH replaced it.
    open val cdStyle: TimeDifferenceStyle get() = TimeDifferenceStyle.STOPWATCH

    fun build(type: ComplicationType, s: PrayerState, preview: Boolean = false, iq: Prayer.Iqama? = null): ComplicationData? =
        if (kind == 0) buildMain(type, s, preview, iq) else buildKind(kind, type, s, preview, iq)

    private fun txt(t: String) = PlainComplicationText.Builder(t).build()

    /** 1 greg date, 2 hijri date, 3 greg+hijri (long), 4 next prayer time, 8 upcoming prayer countdown. */
    fun buildKind(k: Int, type: ComplicationType, s: PrayerState, preview: Boolean = false, iq: Prayer.Iqama? = null): ComplicationData? {
        fun short(text: androidx.wear.watchface.complications.data.ComplicationText, title: String?, d: String): ComplicationData =
            ShortTextComplicationData.Builder(text, txt(d)).apply { if (title != null) setTitle(txt(title)) }.setTapAction(tap()).build()
        if (k == 3) {
            if (type != ComplicationType.LONG_TEXT) return null
            return androidx.wear.watchface.complications.data.LongTextComplicationData.Builder(
                txt(Prayer.gregDate(s.now)), txt(T("التاريخ", "Date"))
            ).setTitle(txt(Prayer.hijri(s.now))).setTapAction(tap()).build()
        }
        if (type != ComplicationType.SHORT_TEXT) return null
        val cal = Calendar.getInstance().apply { timeInMillis = s.now }
        fun down(at: Long) = nativeCountdown(at)
        return when (k) {
            1 -> short(txt(cal.get(Calendar.DAY_OF_MONTH).toString()), Prayer.gregDate(s.now).substringAfter(' '), T("التاريخ الميلادي", "Gregorian date"))
            2 -> short(txt(Prayer.hijriDay(s.now)), Prayer.hijriMonth(s.now), T("التاريخ الهجري", "Hijri date"))
            4 -> short(txt(Prayer.time12(s.next.at).substringBefore(' ')), s.next.name, T("موعد الصلاة القادمة", "Next prayer time"))
            8 -> if (iq != null) short(down(iq.at), T("الإقامة", "Iqama"), T("العد التنازلي للإقامة", "Iqama countdown"))
                 else short(down(s.next.at), s.next.name, T("العد التنازلي للصلاة القادمة", "Next prayer countdown"))
            else -> null
        }
    }

    fun buildMain(type: ComplicationType, s: PrayerState, preview: Boolean = false, iq: Prayer.Iqama? = null): ComplicationData? {
        // During an iqama window: title "إقامة <prayer>" and a floor-minute countdown to the iqama time.
        val countdown = nativeCountdown(iq?.at ?: s.next.at)
        val title = PlainComplicationText.Builder(if (iq != null) T("الإقامة", "Iqama") else s.next.name).build()
        val desc = PlainComplicationText.Builder(
            if (iq != null) T("الوقت المتبقي لإقامة ", "Time left until iqama of ") + iq.prayer.name
            else T("الوقت المتبقي لصلاة ", "Time left until ") + s.next.name
        ).build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> {
                val total = (((iq?.at ?: s.next.at) - (iq?.prayer?.at ?: s.prev.at)) / 60000f).coerceAtLeast(1f)
                val elapsed = ((s.now - (iq?.prayer?.at ?: s.prev.at)) / 60000f).coerceIn(0f, total)
                val builder = if (android.os.Build.VERSION.SDK_INT >= 33 && !preview) {
                    RangedValueComplicationData.Builder(
                        nativeRing(iq?.prayer?.at ?: s.prev.at, iq?.at ?: s.next.at),
                        elapsed, 0f, total, desc
                    )
                } else RangedValueComplicationData.Builder(elapsed, 0f, total, desc)
                builder.setText(countdown).setTitle(title).setTapAction(tap()).build()
            }
            ComplicationType.SHORT_TEXT ->
                ShortTextComplicationData.Builder(countdown, desc).setTitle(title).setTapAction(tap()).build()
            else -> null
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = build(type, Prayer.compute(this), preview = true)

    /** Native-first deviation: the platform evaluates ring progress from its clock. */
    @androidx.annotation.RequiresApi(33)
    internal fun nativeRing(start: Long, end: Long): androidx.wear.protolayout.expression.DynamicBuilders.DynamicFloat {
        val D = androidx.wear.protolayout.expression.DynamicBuilders.DynamicInstant.withSecondsPrecision(Instant.ofEpochMilli(start))
        val now = androidx.wear.protolayout.expression.DynamicBuilders.DynamicInstant.platformTimeWithSecondsPrecision()
        val elapsed = D.durationUntil(now).toIntSeconds().asFloat().div(60f)
        val maximum = ((end - start) / 60000f).coerceAtLeast(1f)
        val lower = androidx.wear.protolayout.expression.DynamicBuilders.DynamicFloat.onCondition(elapsed.lt(0f)).use(0f).elseUse(elapsed)
        return androidx.wear.protolayout.expression.DynamicBuilders.DynamicFloat.onCondition(lower.gt(maximum)).use(maximum).elseUse(lower)
    }

    /** Native countdown text; host renders and advances it without waking this provider. */
    internal fun nativeCountdown(target: Long) = TimeDifferenceComplicationText.Builder(
        cdStyle,
        CountDownTimeReference(Instant.ofEpochMilli(target - 60_000L))
    ).setMinimumTimeUnit(java.util.concurrent.TimeUnit.MINUTES).setDisplayAsNow(false).build()

    /**
     * Build a native [ComplicationDataTimeline] covering upcoming prayer, iqama, and midnight
     * transitions over the next 24 hours so the watch face switches automatically without waking
     * this provider via exact alarms.
     */
    fun buildTimeline(type: ComplicationType, now: Long = System.currentTimeMillis()): ComplicationDataTimeline? {
        // 4.2.5: the date complications need no prayer times at all. They used to run the full
        // four-day astronomy (timelineDays + stateAt + iqamaAt) before reaching the branch below.
        if (kind in 1..3) {
            val defaultData = build(type, Prayer.compute(this, now), iq = null) ?: return null
            val nextMidnight = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val entries = ArrayList<TimelineEntry>(2)
            val endToday = nextMidnight.coerceAtLeast(now + 1_000L)
            entries.add(TimelineEntry(TimeInterval(Instant.ofEpochMilli(now), Instant.ofEpochMilli(endToday)), defaultData))
            val tomorrowSample = endToday + 1_000L
            val tomorrowData = build(type, Prayer.compute(this, tomorrowSample), iq = null)
            if (tomorrowData != null) {
                entries.add(
                    TimelineEntry(
                        TimeInterval(Instant.ofEpochMilli(endToday), Instant.ofEpochMilli(endToday + DAY_MS)),
                        tomorrowData
                    )
                )
            }
            return ComplicationDataTimeline(defaultData, entries)
        }
        val days = Prayer.timelineDays(this, now)
        val yesterdaySlots = days.yesterday
        val todaySlots = days.today
        val tomorrowSlots = days.tomorrow
        val dayAfterTomorrowSlots = days.dayAfterTomorrow
        val defaultState = Prayer.stateAt(now, yesterdaySlots, todaySlots, tomorrowSlots, dayAfterTomorrowSlots)
        val defaultIq = Prayer.iqamaAt(this, now, yesterdaySlots, todaySlots, tomorrowSlots)
        val defaultData = build(type, defaultState, iq = defaultIq) ?: return null
        val entries = ArrayList<TimelineEntry>()
        val nextMidnight = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        if (kind in 1..3) {
            val endToday = nextMidnight.coerceAtLeast(now + 1_000L)
            entries.add(TimelineEntry(TimeInterval(Instant.ofEpochMilli(now), Instant.ofEpochMilli(endToday)), defaultData))
            val tomorrowSample = endToday + 1_000L
            val tomorrowData = build(type, Prayer.compute(this, tomorrowSample), iq = null)
            if (tomorrowData != null) {
                entries.add(
                    TimelineEntry(
                        TimeInterval(Instant.ofEpochMilli(endToday), Instant.ofEpochMilli(endToday + DAY_MS)),
                        tomorrowData
                    )
                )
            }
            return ComplicationDataTimeline(defaultData, entries)
        }

        val horizon = now + DAY_MS
        val boundaries = collectPrayerBoundaries(this, now, horizon, MAX_TIMELINE_INTERVALS, todaySlots, tomorrowSlots, dayAfterTomorrowSlots)
        val marks = ArrayList<Long>(boundaries.size + 2)
        marks.add(now)
        for (b in boundaries) if (b > marks.last()) marks.add(b)
        if (marks.last() < horizon) marks.add(horizon)

        for (i in 0 until marks.size - 1) {
            val start = marks[i]
            val end = marks[i + 1]
            if (end <= start) continue
            val sampleAt = (start + 1_000L).coerceAtMost(end)
            val s = Prayer.stateAt(sampleAt, yesterdaySlots, todaySlots, tomorrowSlots, dayAfterTomorrowSlots)
            val iq = Prayer.iqamaAt(this, sampleAt, yesterdaySlots, todaySlots, tomorrowSlots)
            val data = build(type, s, iq = iq) ?: continue
            entries.add(TimelineEntry(TimeInterval(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end)), data))
        }
        return ComplicationDataTimeline(defaultData, entries)
    }

    override fun onComplicationRequest(request: ComplicationRequest, listener: ComplicationRequestListener) {
        val timeline = buildTimeline(request.complicationType)
        Log.i("WathakkerCd", "timeline request cls=$selfName id=${request.complicationInstanceId} type=${request.complicationType} entries=${timeline?.timelineEntries?.size ?: 0}")
        if (timeline != null) listener.onComplicationDataTimeline(timeline)
        else listener.onComplicationData(null)
    }

    companion object {
        internal const val DAY_MS = 86_400_000L
        private const val MAX_TIMELINE_INTERVALS = 18

        internal fun collectPrayerBoundaries(c: Context, now: Long, horizon: Long, maxIntervals: Int, todaySlots: List<Slot>, tomorrowSlots: List<Slot>, dayAfterTomorrowSlots: List<Slot>): List<Long> {
            val set = java.util.TreeSet<Long>()
            val cal = Calendar.getInstance()
            val nextMidnight = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (nextMidnight in (now + 1)..horizon) set.add(nextMidnight)

            // 4.2.5: one read of the synced gaps for the whole boundary sweep.
            val gaps = IqamaSync.allMinutes(c)
            for (sl in todaySlots + tomorrowSlots + dayAfterTomorrowSlots) {
                if (sl.at in (now + 1)..horizon) set.add(sl.at)
                if (sl.id == 1) continue
                val mins = gaps.getOrElse(sl.id) { 0 }
                if (mins <= 0) continue
                cal.timeInMillis = sl.at
                if (sl.id == 2 && cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) continue
                val iqEnd = sl.at + mins * 60_000L
                if (iqEnd in (now + 1)..horizon) set.add(iqEnd)
            }
            val list = set.toList()
            return if (list.size > maxIntervals) list.subList(0, maxIntervals) else list
        }
    }
}

/** Full refresh fan-out including the main ranged/countdown provider. */
internal val ALL_COMPLICATION_CLASSES = listOf(
    PrayerComplicationService::class.java, DateGregComplication::class.java, DateHijriComplication::class.java, DateBothComplication::class.java,
    NextTimeComplication::class.java, UpcomingCountdownComplication::class.java
)

/** Ask the host to re-query every complication. No-op when no face hosts them. */
internal fun requestAllComplications(c: Context) {
    for (cls in ALL_COMPLICATION_CLASSES)
        ComplicationDataSourceUpdateRequester.create(c, ComponentName(c, cls)).requestUpdateAll()
}

class DateGregComplication : PrayerComplicationService() { override val kind get() = 1 }
class DateHijriComplication : PrayerComplicationService() { override val kind get() = 2 }
class DateBothComplication : PrayerComplicationService() { override val kind get() = 3 }
class NextTimeComplication : PrayerComplicationService() { override val kind get() = 4 }
class UpcomingCountdownComplication : PrayerComplicationService() { override val kind get() = 8 }
