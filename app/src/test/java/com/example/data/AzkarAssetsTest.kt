package com.example.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Guards the two bundled azkar books. The second library (al-Adhkar of Imam al-Nawawi) is
 * imported with offset ids so it can live in the same tables as Hisn al-Muslim; if either
 * asset loses chapters, repeats an id or loses an item's reference, this fails before a build
 * ever reaches a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AzkarAssetsTest {

    private fun asset(name: String): JSONObject {
        val candidates = listOf("src/main/assets/$name", "app/src/main/assets/$name", "../app/src/main/assets/$name")
        val file = candidates.map(::File).firstOrNull { it.exists() }
            ?: error("asset $name not found from ${File(".").absolutePath}")
        return JSONObject(file.readText())
    }

    private fun chapters(doc: JSONObject) = (0 until doc.getJSONArray("chapters").length()).map { doc.getJSONArray("chapters").getJSONObject(it) }
    private fun items(doc: JSONObject) = (0 until doc.getJSONArray("items").length()).map { doc.getJSONArray("items").getJSONObject(it) }

    @Test
    fun hisnBookIsComplete() {
        val doc = asset("hisn_elmoslem.json")
        assertEquals(135, chapters(doc).size)
        assertEquals(335, items(doc).size)
        val ids = items(doc).map { it.getInt("id") }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(items(doc).all { it.getString("text").isNotBlank() })
    }

    @Test
    fun nawawiBookIsCompleteAndDoesNotCollideWithHisn() {
        val hisn = asset("hisn_elmoslem.json")
        val nawawi = asset("azkar_nawawi.json")

        assertEquals(358, chapters(nawawi).size)
        assertEquals(1476, items(nawawi).size)

        val hisnChapterIds = chapters(hisn).map { it.getInt("id") }.toSet()
        val hisnItemIds = items(hisn).map { it.getInt("id") }.toSet()
        val nawawiChapters = chapters(nawawi)
        val nawawiItems = items(nawawi)

        assertTrue("chapter ids must not collide", nawawiChapters.none { it.getInt("id") in hisnChapterIds })
        assertTrue("item ids must not collide", nawawiItems.none { it.getInt("id") in hisnItemIds })
        assertEquals("chapter ids must be unique", nawawiChapters.size, nawawiChapters.map { it.getInt("id") }.toSet().size)
        assertEquals("item ids must be unique", nawawiItems.size, nawawiItems.map { it.getInt("id") }.toSet().size)

        val chapterIds = nawawiChapters.map { it.getInt("id") }.toSet()
        assertTrue("every item belongs to a chapter", nawawiItems.all { it.getInt("chapterId") in chapterIds })
        assertTrue("every dhikr has text", nawawiItems.all { it.getString("text").isNotBlank() })
        assertTrue("every dhikr keeps its source", nawawiItems.all { it.optString("source").isNotBlank() })
        assertTrue("counts are positive", nawawiItems.all { it.getInt("count") >= 1 })
        assertTrue("chapter names are filled", nawawiChapters.all { it.getString("name").isNotBlank() })
    }
}
