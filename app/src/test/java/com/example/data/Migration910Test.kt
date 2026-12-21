package com.example.data

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Migration 9 -> 10 adds hisn_item.normalizedText with Arabic normalization backfill
 * and creates query indices on dhikr_history(timestamp, dateString) and hisn_read(dateString, chapterId).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration910Test {

    private fun v9Database(): SupportSQLiteDatabase {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {}
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_item` (`id` INTEGER NOT NULL, `chapterId` INTEGER NOT NULL, `order` INTEGER NOT NULL, `text` TEXT NOT NULL, `count` INTEGER NOT NULL, `fadl` TEXT NOT NULL, `source` TEXT NOT NULL, `hokm` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("INSERT INTO `hisn_item` (`id`, `chapterId`, `order`, `text`, `count`, `fadl`, `source`, `hokm`) VALUES (1, 29, 1, 'أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ', 1, '', '', '')")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr_history` (`historyId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dhikrId` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `dateString` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_read` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `chapterId` INTEGER NOT NULL, `dateString` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        return helper.writableDatabase
    }

    private fun indexNames(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA index_list(`$table`)").use { c ->
            val out = mutableSetOf<String>()
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) out.add(c.getString(idx))
            out
        }

    @Test
    fun migrate910_backfillsNormalizedTextAndCreatesIndices() {
        val db = v9Database()
        AppDatabase.MIGRATION_9_10.migrate(db)

        db.query("SELECT `normalizedText` FROM `hisn_item` WHERE `id` = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(normalizeArabicText("أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ"), c.getString(0))
        }

        val histIdx = indexNames(db, "dhikr_history")
        assertTrue(histIdx.contains("index_dhikr_history_timestamp"))
        assertTrue(histIdx.contains("index_dhikr_history_dateString"))

        val readIdx = indexNames(db, "hisn_read")
        assertTrue(readIdx.contains("index_hisn_read_dateString_chapterId"))
        db.close()
    }
}
