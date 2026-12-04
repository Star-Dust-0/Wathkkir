package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * متتبع الصلوات: marks belong to one prayer on one day, so walking back to an earlier date must
 * never show today's ticks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrayerTrackerStoreTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun startsEmpty() {
        assertEquals(emptySet<Int>(), PrayerTrackerStore.doneSet(context, "2030-01-01"))
    }

    @Test
    fun aMarkStaysOnItsOwnDayAndPrayer() {
        PrayerTrackerStore.setDone(context, "2030-01-02", 2, true)
        assertTrue(PrayerTrackerStore.isDone(context, "2030-01-02", 2))
        assertEquals(setOf(2), PrayerTrackerStore.doneSet(context, "2030-01-02"))
        assertFalse("another prayer is untouched", PrayerTrackerStore.isDone(context, "2030-01-02", 3))
        assertFalse("another day is untouched", PrayerTrackerStore.isDone(context, "2030-01-01", 2))
    }

    @Test
    fun toggleFlipsAndUnmarks() {
        PrayerTrackerStore.toggle(context, "2030-01-03", 0)
        assertTrue(PrayerTrackerStore.isDone(context, "2030-01-03", 0))
        PrayerTrackerStore.toggle(context, "2030-01-03", 0)
        assertFalse(PrayerTrackerStore.isDone(context, "2030-01-03", 0))
    }

    @Test
    fun writesBumpTheRevisionSoAnOpenScreenRefreshes() {
        val before = PrayerTrackerStore.revision.value
        PrayerTrackerStore.setDone(context, "2030-01-04", 4, true)
        assertTrue(PrayerTrackerStore.revision.value > before)
    }

    @Test
    fun outOfRangePrayersAreIgnored() {
        PrayerTrackerStore.setDone(context, "2030-01-05", 9, true)
        PrayerTrackerStore.setDone(context, "2030-01-05", -1, true)
        assertEquals(emptySet<Int>(), PrayerTrackerStore.doneSet(context, "2030-01-05"))
    }
}
