package com.example.fajr.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CitiesDatabaseTest {
    @Test
    fun worldwideListLoadsAndSearches() {
        CitiesDatabase.load(RuntimeEnvironment.getApplication())
        assertTrue(CitiesDatabase.isLoaded())
        // a place the old 67-city list never had, found by Arabic and by English, with accents and hamza folded
        val ar = CitiesDatabase.searchCities("برج العرب الجديده")
        assertTrue(ar.any { it.cityNameEn.startsWith("Burj al") && it.countryNameEn == "Egypt" })
        val en = CitiesDatabase.searchCities("Sao Paulo")
        assertTrue(en.any { it.countryNameEn == "Brazil" })
        // a curated city stays first and is not duplicated by the worldwide row
        val cairo = CitiesDatabase.searchCities("Cairo")
        assertEquals("القاهرة", cairo.first().cityNameAr)
        assertEquals(1, cairo.count { it.cityNameEn == "Cairo" && it.countryNameEn == "Egypt" })
        assertTrue(CitiesDatabase.searchCities("").size == CitiesDatabase.cities.size)
        assertTrue(CitiesDatabase.searchCities("zzzzzz").isEmpty())
    }
}
