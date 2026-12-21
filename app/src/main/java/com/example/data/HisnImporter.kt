package com.example.data

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import androidx.room.withTransaction
import java.io.BufferedReader
import java.io.InputStreamReader

/** Seeds the Hisn al-Muslim and al-Adhkar (al-Nawawi) tables from the bundled assets on first run using streaming I/O. */
object HisnImporter {
    private const val BATCH_SIZE = 150

    suspend fun ensureImported(context: Context, db: AppDatabase) {
        val dao = db.hisnDao()
        // Each book is imported on its own, so an existing install picks up the newly added
        // al-Adhkar library on the next launch without touching its Hisn data or favorites.
        if (dao.chapterCount(HISN_LIBRARY) == 0) importAll(context, db, dao, "hisn_elmoslem.json", HISN_LIBRARY)
        if (dao.chapterCount(NAWAWI_LIBRARY) == 0) importAll(context, db, dao, "azkar_nawawi.json", NAWAWI_LIBRARY)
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

    private fun JsonReader.nextStringOrEmpty(): String =
        if (peek() == JsonToken.NULL) {
            nextNull()
            ""
        } else {
            nextString()
        }

    private fun JsonReader.nextIntOrDefault(default: Int): Int =
        if (peek() == JsonToken.NULL) {
            nextNull()
            default
        } else {
            nextInt()
        }

    private suspend fun importAll(context: Context, db: AppDatabase, dao: HisnDao, asset: String, library: String) {
        db.withTransaction {
            val chapterBatch = ArrayList<HisnChapter>(BATCH_SIZE)
            val itemBatch = ArrayList<HisnItem>(BATCH_SIZE)
            context.assets.open(asset).use { raw ->
                JsonReader(BufferedReader(InputStreamReader(raw, Charsets.UTF_8))).use { reader ->
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "chapters" -> {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    var id = 0
                                    var order = 0
                                    var name = ""
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        when (reader.nextName()) {
                                            "id" -> id = reader.nextIntOrDefault(0)
                                            "order" -> order = reader.nextIntOrDefault(0)
                                            "name" -> name = reader.nextStringOrEmpty()
                                            else -> reader.skipValue()
                                        }
                                    }
                                    reader.endObject()
                                    chapterBatch.add(HisnChapter(id, order, name, library))
                                    if (chapterBatch.size >= BATCH_SIZE) {
                                        dao.insertChapters(chapterBatch.toList())
                                        chapterBatch.clear()
                                    }
                                }
                                reader.endArray()
                                if (chapterBatch.isNotEmpty()) {
                                    dao.insertChapters(chapterBatch.toList())
                                    chapterBatch.clear()
                                }
                            }
                            "items" -> {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    var id = 0
                                    var chapterId = 0
                                    var order = 0
                                    var text = ""
                                    var count = 1
                                    var fadl = ""
                                    var source = ""
                                    var hokm = ""
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        when (reader.nextName()) {
                                            "id" -> id = reader.nextIntOrDefault(0)
                                            "chapterId" -> chapterId = reader.nextIntOrDefault(0)
                                            "order" -> order = reader.nextIntOrDefault(0)
                                            "text" -> text = reader.nextStringOrEmpty()
                                            "count" -> count = reader.nextIntOrDefault(1).coerceAtLeast(1)
                                            "fadl" -> fadl = reader.nextStringOrEmpty()
                                            "source" -> source = reader.nextStringOrEmpty()
                                            "hokm" -> hokm = reader.nextStringOrEmpty()
                                            else -> reader.skipValue()
                                        }
                                    }
                                    reader.endObject()
                                    itemBatch.add(
                                        HisnItem(
                                            id = id,
                                            chapterId = chapterId,
                                            order = order,
                                            text = text,
                                            count = count,
                                            fadl = fadl,
                                            source = source,
                                            hokm = hokm,
                                            normalizedText = normalizeArabicText(text)
                                        )
                                    )
                                    if (itemBatch.size >= BATCH_SIZE) {
                                        dao.insertItems(itemBatch.toList())
                                        itemBatch.clear()
                                    }
                                }
                                reader.endArray()
                                if (itemBatch.isNotEmpty()) {
                                    dao.insertItems(itemBatch.toList())
                                    itemBatch.clear()
                                }
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
            }
        }
    }
}
