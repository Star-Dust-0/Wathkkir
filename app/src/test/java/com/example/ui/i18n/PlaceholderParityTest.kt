package com.example.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 4.0: the pre-adhan reminder never arrived because its Arabic text had two placeholders and the
 * code passed one, so String.format threw inside the receiver. A text's placeholder count must be
 * the same in every language, and the formats the receiver builds must accept the arguments it passes.
 */
class PlaceholderParityTest {
    private val spec = Regex("%(\\d+)\\$[sd]")
    private fun count(s: String) = spec.findAll(s).map { it.groupValues[1] }.toSet().size

    @Test fun arabicAndEnglishHaveTheSamePlaceholders() {
        val bad = AR.filter { (k, v) -> EN[k] != null && count(v) != count(EN[k]!!) }.keys
        assertEquals("placeholder count differs between AR and EN for $bad", emptySet<S>(), bad)
    }

    @Test fun earlyReminderTextTakesNameAndMinutes() {
        for (t in listOf(AR, EN)) {
            val s = t[S.PrayerApproachingFmt]!!
            assertEquals(2, count(s))
            s.format("Asr", 10) // must not throw
            t[S.PrayerApproachingLateFmt]!!.format("Asr")
        }
    }
}
