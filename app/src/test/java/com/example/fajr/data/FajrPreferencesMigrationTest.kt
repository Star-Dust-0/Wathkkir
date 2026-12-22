package com.example.fajr.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FajrPreferencesMigrationTest {
    @Test
    fun migratesFloatCoordsAndAllowlistedKeysWhilePreservingSiblingKeys() {
        val app = RuntimeEnvironment.getApplication()
        val legacy = app.getSharedPreferences("fajr_prefs", Context.MODE_PRIVATE)
        legacy.edit()
            .putFloat("latitude", 21.4225f)
            .putFloat("longitude", 39.8262f)
            .putString("city_name", "مكة المكرمة")
            .putInt("calculation_method", 4)
            .putBoolean("is_alarm_enabled", true)
            .putInt("asr_juristic", 1)
            .putInt("adj_fajr", 5)
            .putString("widget_tap_1", "tracker")
            .putString("widget_bar_color", "blue")
            .commit()

        val prefs = FajrPreferences(app)
        runBlocking { prefs.awaitLoaded() }
        assertEquals(21.4225, prefs.latitude, 0.0005)
        assertEquals(39.8262, prefs.longitude, 0.0005)
        assertEquals("مكة المكرمة", prefs.cityName)
        assertEquals(4, prefs.calculationMethodId)
        assertTrue(prefs.isAlarmEnabled)

        // Allowlisted keys were migrated; sibling keys must remain intact in fajr_prefs.
        assertFalse(legacy.contains("latitude"))
        assertFalse(legacy.contains("longitude"))
        assertEquals(1, legacy.getInt("asr_juristic", 0))
        assertEquals(5, legacy.getInt("adj_fajr", 0))
        assertEquals("tracker", legacy.getString("widget_tap_1", ""))
        assertEquals("blue", legacy.getString("widget_bar_color", ""))

        // Subsequent Double write keeps full precision beyond Float.
        val preciseLat = 21.4224871234
        prefs.latitude = preciseLat
        assertEquals(preciseLat, prefs.latitude, 1e-9)
    }
}
