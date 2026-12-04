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
 * 3.7.0 (his call): one notification mode replaces the two old switches, and an existing install
 * keeps the behaviour it had instead of being reset to defaults.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotifModeTest {

    private val context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("app_prefs", 0)

    @Test
    fun aFreshInstallStartsWithSoundAndVibration() {
        assertEquals(NotifPrefs.MODE_SOUND_VIBRATE, NotifPrefs.alertMode(context))
        assertTrue(NotifPrefs.vibration(context))
        assertFalse(NotifPrefs.vibrationOnly(context))
    }

    @Test
    fun theOldVibrationOnlySwitchBecomesTheVibrationOnlyMode() {
        prefs.edit().putBoolean("vibration_only", true).apply()
        assertEquals(NotifPrefs.MODE_VIBRATE_ONLY, NotifPrefs.alertMode(context))
        assertTrue(NotifPrefs.vibration(context))
        assertTrue(NotifPrefs.vibrationOnly(context))
    }

    @Test
    fun theOldVibrationOffSwitchBecomesTheSilentMode() {
        prefs.edit().putBoolean("vibration_enabled", false).apply()
        assertEquals(NotifPrefs.MODE_SILENT, NotifPrefs.alertMode(context))
        assertFalse(NotifPrefs.vibration(context))
        assertEquals("", NotifPrefs.effectiveTone(context))
    }

    @Test
    fun theSilentModeSilencesTheTone() {
        NotifPrefs.setAlertMode(context, NotifPrefs.MODE_SILENT)
        assertEquals("", NotifPrefs.effectiveTone(context))
        assertFalse(NotifPrefs.vibration(context))
    }

    @Test
    fun theVibrationOnlyModeKeepsNoSound() {
        NotifPrefs.setAlertMode(context, NotifPrefs.MODE_VIBRATE_ONLY)
        assertEquals("", NotifPrefs.effectiveTone(context))
        assertTrue(NotifPrefs.vibration(context))
        assertTrue(NotifPrefs.vibrationOnly(context))
    }
}
