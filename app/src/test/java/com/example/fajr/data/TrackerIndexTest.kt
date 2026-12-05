package com.example.fajr.data

import com.example.utils.PrayerTrackerStore
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackerIndexTest {
    @Test
    fun bellNumbersMapToTheFiveTrackerSlots() {
        // bells: Fajr 0, Shuruq 1, Dhuhr 2, Asr 3, Maghrib 4, Isha 5 -> tracker Fajr 0 ... Isha 4
        assertEquals(listOf(0, -1, 1, 2, 3, 4), (0..5).map { PrayerTrackerStore.trackerIndexOfAlert(it) })
    }
}
