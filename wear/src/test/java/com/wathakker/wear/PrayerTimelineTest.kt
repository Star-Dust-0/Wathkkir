package com.wathakker.wear

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTimelineTest {

    @Test
    fun stateAfterTomorrowIshaUsesDayAfterTomorrowFajr() {
        val midnight = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        fun slots(dayOffset: Int): List<Slot> {
            val hours = intArrayOf(5, 6, 12, 15, 18, 20)
            return hours.mapIndexed { index, hour ->
                val at = (midnight.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, hour)
                }.timeInMillis
                Slot(index, "Prayer $index", at)
            }
        }

        val yesterday = slots(-1)
        val today = slots(0)
        val tomorrow = slots(1)
        val dayAfterTomorrow = slots(2)
        val sampleAt = tomorrow.last().at + 60 * 60_000L

        val state = Prayer.stateAt(sampleAt, yesterday, today, tomorrow, dayAfterTomorrow)

        assertTrue("next prayer must be after the sample time", state.next.at > sampleAt)
        assertEquals(dayAfterTomorrow.first(), state.next)
        assertEquals(dayAfterTomorrow.first(), state.nextFajrTomorrow)
    }
}
