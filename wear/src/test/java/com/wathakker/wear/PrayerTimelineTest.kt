package com.wathakker.wear

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTimelineTest {

    private fun midnightCal(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance(TimeZone.getDefault()).apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun slotsFor(baseMidnight: Calendar, dayOffset: Int, hours: IntArray = intArrayOf(5, 6, 12, 15, 18, 20)): List<Slot> =
        hours.mapIndexed { index, hour ->
            val at = (baseMidnight.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, hour)
            }.timeInMillis
            Slot(index, "Prayer $index", at)
        }

    @Test
    fun stateAfterTomorrowIshaUsesDayAfterTomorrowFajr() {
        val midnight = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val yesterday = slotsFor(midnight, -1)
        val today = slotsFor(midnight, 0)
        val tomorrow = slotsFor(midnight, 1)
        val dayAfterTomorrow = slotsFor(midnight, 2)
        val sampleAt = tomorrow.last().at + 60 * 60_000L

        val state = Prayer.stateAt(sampleAt, yesterday, today, tomorrow, dayAfterTomorrow)

        assertTrue("next prayer must be after the sample time", state.next.at > sampleAt)
        assertEquals(dayAfterTomorrow.first(), state.next)
        assertEquals(dayAfterTomorrow.first(), state.nextFajrTomorrow)
    }

    @Test
    fun boundaryCollectorIncludesFajrAndIqamaEndSoComplicationAdvancesPastFajr() {
        // Pick a Wednesday (not Friday) so Dhuhr iqama is also included.
        val wed = midnightCal(2026, Calendar.DECEMBER, 23)
        val yesterday = slotsFor(wed, -1)
        val today = slotsFor(wed, 0)
        val tomorrow = slotsFor(wed, 1)
        val dayAfterTomorrow = slotsFor(wed, 2)
        val gaps = intArrayOf(25, 0, 20, 20, 10, 20)

        // Request at 01:00 AM (between Isha and Fajr)
        val now = today[0].at - 4 * 3_600_000L
        val horizon = now + PrayerComplicationService.DAY_MS
        val boundaries = PrayerComplicationService.collectPrayerBoundariesFromGaps(
            now, horizon, 14, gaps, yesterday, today, tomorrow, dayAfterTomorrow
        )

        val fajrAt = today[0].at
        val fajrIqEnd = fajrAt + 25 * 60_000L
        assertEquals("earliest boundary before Fajr must be Fajr itself", fajrAt, boundaries.first())
        assertTrue("Fajr iqama end must follow Fajr", boundaries.contains(fajrIqEnd))

        // 2 seconds after Fajr (when ComplicationBoundaryReceiver fires), next prayer advances to Sunrise
        val afterFajr = Prayer.stateAt(fajrAt + 2_000L, yesterday, today, tomorrow, dayAfterTomorrow)
        assertEquals(today[1], afterFajr.next)
    }

    @Test
    fun fridayJumuahHasNoIqamaBoundary() {
        val fri = midnightCal(2026, Calendar.DECEMBER, 25)
        assertEquals(Calendar.FRIDAY, fri.get(Calendar.DAY_OF_WEEK))
        val yesterday = slotsFor(fri, -1)
        val today = slotsFor(fri, 0)
        val tomorrow = slotsFor(fri, 1)
        val dayAfterTomorrow = slotsFor(fri, 2)
        val gaps = intArrayOf(25, 0, 20, 20, 10, 20)

        val now = today[2].at - 60_000L
        val boundaries = PrayerComplicationService.collectPrayerBoundariesFromGaps(
            now, now + PrayerComplicationService.DAY_MS, 14, gaps, yesterday, today, tomorrow, dayAfterTomorrow
        )
        assertTrue("Jumuah time itself must be a boundary", boundaries.contains(today[2].at))
        assertFalse("Jumuah must NOT have an iqama end boundary", boundaries.contains(today[2].at + 20 * 60_000L))
    }

    @Test
    fun yesterdayLateIshaIqamaCrossingMidnightIsIncludedInBoundaries() {
        val wed = midnightCal(2026, Calendar.DECEMBER, 23)
        val lateIshaAt = wed.timeInMillis - 10 * 60_000L // 23:50 yesterday
        val yesterday = slotsFor(wed, -1).map { if (it.id == 5) it.copy(at = lateIshaAt) else it }
        val today = slotsFor(wed, 0)
        val tomorrow = slotsFor(wed, 1)
        val dayAfterTomorrow = slotsFor(wed, 2)
        val gaps = intArrayOf(25, 0, 20, 20, 10, 20)

        val now = wed.timeInMillis + 2 * 60_000L // 00:02 today (during yesterday's Isha iqama)
        val boundaries = PrayerComplicationService.collectPrayerBoundariesFromGaps(
            now, now + PrayerComplicationService.DAY_MS, 14, gaps, yesterday, today, tomorrow, dayAfterTomorrow
        )
        val expectedIqEnd = lateIshaAt + 20 * 60_000L // 00:10 today
        assertEquals(expectedIqEnd, boundaries.first())
    }

    @Test
    fun stateAtDayAfterTomorrowSelectsDayAfterTomorrowAsCurrentDay() {
        val base = midnightCal(2026, Calendar.DECEMBER, 23)
        val yesterday = slotsFor(base, -1)
        val today = slotsFor(base, 0)
        val tomorrow = slotsFor(base, 1)
        val dayAfterTomorrow = slotsFor(base, 2)

        val sampleAt = dayAfterTomorrow[0].at - 30 * 60_000L // 04:30 on day+2
        val state = Prayer.stateAt(sampleAt, yesterday, today, tomorrow, dayAfterTomorrow)
        assertEquals(dayAfterTomorrow, state.today)
        assertEquals(dayAfterTomorrow[0], state.next)
    }

    @Test
    fun time24RespectsDefaultTimeZoneChange() {
        val original = TimeZone.getDefault()
        try {
            val instant = 1_798_329_600_000L // 2026-12-27T00:00:00Z
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("00:00", Prayer.time24(instant))

            TimeZone.setDefault(TimeZone.getTimeZone("GMT+02:00"))
            assertEquals("02:00", Prayer.time24(instant))
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
