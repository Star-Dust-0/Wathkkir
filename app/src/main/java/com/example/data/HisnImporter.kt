package com.example.data

import android.content.Context
import org.json.JSONObject

/** Seeds the Hisn al-Muslim and al-Adhkar (al-Nawawi) tables from the bundled assets on first run. */
object HisnImporter {
    suspend fun ensureImported(context: Context, dao: HisnDao) {
        // Each book is imported on its own, so an existing install picks up the newly added
        // al-Adhkar library on the next launch without touching its Hisn data or favorites.
        if (dao.chapterCount(HISN_LIBRARY) == 0) importAll(context, dao, "hisn_elmoslem.json", HISN_LIBRARY)
        if (dao.chapterCount(NAWAWI_LIBRARY) == 0) importAll(context, dao, "azkar_nawawi.json", NAWAWI_LIBRARY)
        seedDefaultFavorites(context, dao)
    }

    /** 3.3.0: morning (29), evening (30), sleep (31) and travel (96) adhkar are favorites by default.
     *  Additive and once only: existing favorites are never removed, and a favorite the user removes later stays removed. */
    private suspend fun seedDefaultFavorites(context: Context, dao: HisnDao) {
        val prefs = context.getSharedPreferences("hisn_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("defaults_v330", false)) {
            for (id in intArrayOf(29, 30, 31, 96)) {
                try { dao.addFavorite(HisnFavorite(0L, id, 0)) } catch (e: Exception) { android.util.Log.w("HisnImporter", "add favorite failed", e) }
            }
            prefs.edit().putBoolean("defaults_v330", true).apply()
        }
        // 3.7.0: the new al-Adhkar book opens on its own morning / evening / sleep chapters, so
        // switching to it is not an empty favorites screen. Additive and once only, same as above.
        if (!prefs.getBoolean("defaults_v370", false)) {
            for (id in intArrayOf(10002, 10089, 10094, 10099)) {
                try { dao.addFavorite(HisnFavorite(0L, id, 0)) } catch (e: Exception) { android.util.Log.w("HisnImporter", "add favorite failed", e) }
            }
            prefs.edit().putBoolean("defaults_v370", true).apply()
        }
    }

    private suspend fun importAll(context: Context, dao: HisnDao, asset: String, library: String) {

        val text = context.assets.open(asset).bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val chapterArr = root.getJSONArray("chapters")
        val itemArr = root.getJSONArray("items")

        val chapters = (0 until chapterArr.length()).map { i ->
            val o = chapterArr.getJSONObject(i)
            HisnChapter(o.getInt("id"), o.getInt("order"), o.getString("name"), library)
        }
        dao.insertChapters(chapters)

        val items = (0 until itemArr.length()).map { i ->
            val o = itemArr.getJSONObject(i)
            HisnItem(
                o.getInt("id"),
                o.getInt("chapterId"),
                o.getInt("order"),
                o.getString("text"),
                o.optInt("count", 1).coerceAtLeast(1),
                o.optString("fadl", ""),
                o.optString("source", ""),
                o.optString("hokm", "")
            )
        }
        dao.insertItems(items)
    }
}
