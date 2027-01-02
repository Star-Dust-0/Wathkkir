package com.wathakker.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.6: the parts of the watch adhan alert that a JVM test can pin without a watch: which channel an
 * alert starts on, and whether the audible fallback is due. The full-screen launch itself needs a
 * device, so what is tested here is the policy around it.
 */
class AdhanPolicyTest {
    @Test
    fun everySoundAndVibrationPairHasItsOwnChannel() {
        assertEquals(Adhan.CH_SOUND_VIBRATE, Adhan.channelFor(sound = true, vibrate = true))
        assertEquals(Adhan.CH_SOUND, Adhan.channelFor(sound = true, vibrate = false))
        assertEquals(Adhan.CH_VIBRATE, Adhan.channelFor(sound = false, vibrate = true))
        assertEquals(Adhan.CH_SILENT, Adhan.channelFor(sound = false, vibrate = false))
    }

    @Test
    fun aFullScreenAlertStartsSilentSoOnlyTheActivityRings() {
        assertEquals(Adhan.CH_SILENT, Adhan.initialChannel(isFull = true, sound = true, vibrate = true))
        assertEquals(Adhan.CH_SILENT, Adhan.initialChannel(isFull = true, sound = true, vibrate = false))
        assertEquals(Adhan.CH_SILENT, Adhan.initialChannel(isFull = true, sound = false, vibrate = false))
    }

    @Test
    fun aPlainAlertFollowsTheTwoSwitches() {
        assertEquals(Adhan.CH_SOUND_VIBRATE, Adhan.initialChannel(isFull = false, sound = true, vibrate = true))
        assertEquals(Adhan.CH_SOUND, Adhan.initialChannel(isFull = false, sound = true, vibrate = false))
        assertEquals(Adhan.CH_VIBRATE, Adhan.initialChannel(isFull = false, sound = false, vibrate = true))
        assertEquals(Adhan.CH_SILENT, Adhan.initialChannel(isFull = false, sound = false, vibrate = false))
    }

    @Test
    fun theFallbackIsSkippedWhenTheActivityOpened() {
        val at = 1_767_000_000_000L
        assertFalse(Adhan.fallbackDue(lastActivityAt = at, at = at))
    }

    @Test
    fun theFallbackIsDueWhenNoActivityOpened() {
        val at = 1_767_000_000_000L
        // -1 is the untouched tracker: nothing ever opened.
        assertTrue(Adhan.fallbackDue(lastActivityAt = -1L, at = at))
        // A different alert opened earlier must not silence this one.
        assertTrue(Adhan.fallbackDue(lastActivityAt = at - 3_600_000L, at = at))
    }
}
