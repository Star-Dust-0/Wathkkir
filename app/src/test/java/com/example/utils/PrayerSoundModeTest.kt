package com.example.utils

import com.example.prayer.alerts.PrayerAlertStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 3.7.0 (his request): the per-prayer sound section is three explicit choices that follow the
 * app settings by default - follow the app, a ringtone from the device, or notification only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrayerSoundModeTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun reset() {
        for (p in 0..5) PrayerAlertStore.clearOverride(context, p)
    }

    @Test
    fun followsTheAppUntilHeChoosesSomething() {
        assertEquals(PrayerAlertStore.SOUND_FOLLOW, PrayerAlertStore.soundMode(context, 2))
        assertFalse(PrayerAlertStore.hasOverride(context, 2))
        assertFalse(PrayerAlertStore.alertSilent(context, 2))
    }

    @Test
    fun notificationOnlyIsSilentAndStillVibrates() {
        PrayerAlertStore.setSoundMode(context, 3, PrayerAlertStore.SOUND_NOTIFY_ONLY)
        assertTrue(PrayerAlertStore.alertSilent(context, 3))
        assertTrue(PrayerAlertStore.alertVibOnly(context, 3))
        assertTrue(PrayerAlertStore.alertVibrate(context, 3))
        assertTrue(PrayerAlertStore.hasOverride(context, 3))
    }

    @Test
    fun customModePlaysTheChosenDeviceRingtone() {
        PrayerAlertStore.setToneOverride(context, 4, "content://settings/system/notification_sound", "نغمة")
        PrayerAlertStore.setSoundMode(context, 4, PrayerAlertStore.SOUND_CUSTOM)
        assertEquals("content://settings/system/notification_sound", PrayerAlertStore.alertTone(context, 4))
        assertFalse(PrayerAlertStore.alertSilent(context, 4))
        assertFalse(PrayerAlertStore.alertVibOnly(context, 4))
    }

    @Test
    fun clearingPutsThePrayerBackOnTheAppSettings() {
        PrayerAlertStore.setSoundMode(context, 5, PrayerAlertStore.SOUND_NOTIFY_ONLY)
        PrayerAlertStore.clearOverride(context, 5)
        assertEquals(PrayerAlertStore.SOUND_FOLLOW, PrayerAlertStore.soundMode(context, 5))
        assertFalse(PrayerAlertStore.hasOverride(context, 5))
    }
}
