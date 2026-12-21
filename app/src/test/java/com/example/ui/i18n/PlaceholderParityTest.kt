package com.example.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 4.0: the pre-adhan reminder never arrived because its Arabic text had two placeholders and the
 * code passed one, so String.format threw inside the receiver. A text's placeholder count must be
 * the same in every language, and the formats the receiver builds must accept the arguments it passes.
 */
class PlaceholderParityTest {
    private val spec = Regex("%(\\d+)\\$[sd]")
    private fun count(s: String) = spec.findAll(s).map { it.groupValues[1] }.toSet().size

    private fun loadStrings(folder: String): Map<String, String> {
        val candidates = listOf(
            File("src/main/res/$folder/strings.xml"),
            File("app/src/main/res/$folder/strings.xml")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $folder/strings.xml from ${File(".").absolutePath}")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val out = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes.getNamedItem("name").nodeValue
            out[name] = el.textContent ?: ""
        }
        return out
    }

    @Test fun allLocalesHaveTheSameKeysAndPlaceholders() {
        val ar = loadStrings("values-ar")
        assertTrue("expected values-ar strings", ar.size >= 400)
        for (lang in listOf("en", "fr", "de", "es", "it", "tr", "ur", "id", "ru", "pt")) {
            val localized = loadStrings("values-$lang")
            assertEquals("missing keys in $lang", emptySet<String>(), ar.keys - localized.keys)
            val bad = ar.filter { (k, v) -> localized[k] != null && count(v) != count(localized[k]!!) }.keys
            assertEquals("placeholder count differs between AR and $lang for $bad", emptySet<String>(), bad)
        }
    }

    @Test fun earlyReminderTextTakesNameAndMinutes() {
        for (lang in listOf("ar", "en")) {
            val t = loadStrings("values-$lang")
            val s = t["s_prayer_approaching_fmt"]!!
            assertEquals(2, count(s))
            s.format("Asr", 10) // must not throw
            t["s_prayer_approaching_late_fmt"]!!.format("Asr")
            t["s_minutes_short_fmt"]!!.format(5)
        }
    }
}
