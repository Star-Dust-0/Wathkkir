package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The adhan list Mohamed asked for: six named recordings, the Egyptian one as the default,
 * a "تكبير فقط" variant beside each, and an add-your-own option. No recording is bundled in
 * this build yet, so [AdhanSounds.uriFor] must answer null instead of pointing at a missing
 * resource - that null is what keeps the prayer alert on the normal notification tone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdhanSoundsTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun defaultsToTheMadinahAdhan() {
        assertEquals("madani", AdhanSounds.selected(context))
        assertEquals(AdhanSounds.DEFAULT, AdhanSounds.selected(context))
    }

    @Test
    fun theSixAdhansAreAllListed() {
        assertEquals(
            listOf("makki", "madani", "masri", "qudsi", "alafasy", "qatami"),
            AdhanSounds.entries.map { it.id }
        )
        // Every entry has its own raw names, so one recording can never overwrite another.
        assertEquals(6, AdhanSounds.entries.map { it.full }.toSet().size)
        assertEquals(6, AdhanSounds.entries.map { it.takbir }.toSet().size)
    }

    @Test
    fun selectionAndTakbirFlagPersist() {
        AdhanSounds.setSelected(context, "qatami")
        assertEquals("qatami", AdhanSounds.selected(context))
        assertFalse(AdhanSounds.takbirOnly(context, "qatami"))
        AdhanSounds.setTakbirOnly(context, "qatami", true)
        assertTrue(AdhanSounds.takbirOnly(context, "qatami"))
        assertFalse("the flag belongs to one recording only", AdhanSounds.takbirOnly(context, "masri"))
        AdhanSounds.setTakbirOnly(context, "qatami", false)
        AdhanSounds.setSelected(context, AdhanSounds.DEFAULT)
    }

    @Test
    fun missingRecordingsReportNothingInsteadOfABrokenUri() {
        AdhanSounds.setSelected(context, "masri")
        // Release builds bundle the recordings, plain test builds may not: the answer must agree with the build.
        if (AdhanSounds.isBundled(context, "masri")) {
            assertNotNull(AdhanSounds.uriFor(context, "masri"))
            assertTrue(AdhanSounds.toneFor(context).isNotEmpty())
        } else {
            assertNull(AdhanSounds.uriFor(context, "masri"))
            assertEquals("", AdhanSounds.toneFor(context))
        }
        AdhanSounds.setSelected(context, AdhanSounds.DEFAULT)
    }

    @Test
    fun aCustomSoundIsUsedAsGiven() {
        AdhanSounds.setCustom(context, "content://media/external/audio/media/42", "My adhan")
        assertEquals(AdhanSounds.CUSTOM, AdhanSounds.selected(context))
        assertEquals("content://media/external/audio/media/42", AdhanSounds.uriFor(context, AdhanSounds.CUSTOM))
        assertEquals("content://media/external/audio/media/42", AdhanSounds.toneFor(context))
        assertEquals("My adhan", AdhanSounds.label(context, AdhanSounds.CUSTOM))
    }
}
