package com.wathakker.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 4.0: the phone sends "25,0,20,20,10,20" on the location item. The watch must read each prayer's
 * own value, and must not break when the key is missing (older phone) or malformed.
 */
class IqamaSyncTest {

    @Test
    fun eachPrayerReadsItsOwnValue() {
        val raw = "25,0,20,20,10,20"
        assertEquals(25, IqamaSync.parse(raw, 0))
        assertEquals(0, IqamaSync.parse(raw, 1))
        assertEquals(20, IqamaSync.parse(raw, 2))
        assertEquals(20, IqamaSync.parse(raw, 3))
        assertEquals(10, IqamaSync.parse(raw, 4))
        assertEquals(20, IqamaSync.parse(raw, 5))
    }

    @Test
    fun changedValuesAreReadNotTheDefaults() {
        val raw = "12,0,8,8,6,9"
        assertEquals(12, IqamaSync.parse(raw, 0))
        assertEquals(8, IqamaSync.parse(raw, 2))
        assertEquals(6, IqamaSync.parse(raw, 4))
        assertEquals(9, IqamaSync.parse(raw, 5))
    }

    @Test
    fun missingKeyFallsBackToDefaults() {
        assertNull(IqamaSync.parse(null, 0))
        assertNull(IqamaSync.parse("", 0))
    }

    @Test
    fun shortOrBrokenStringsDoNotThrow() {
        assertNull(IqamaSync.parse("25,0", 4))
        assertNull(IqamaSync.parse("x,0,20,20,10,20", 0))
        assertNull(IqamaSync.parse("25,0,20,20,10,20", 6))
        assertEquals(60, IqamaSync.parse("99,0,20,20,10,20", 0))
    }
}
