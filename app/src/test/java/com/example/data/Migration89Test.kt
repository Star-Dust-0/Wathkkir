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
 * Migration 8 -> 9 gives hisn_chapter the book it belongs to, so the app can hold both
 * Hisn al-Muslim and al-Adhkar al-Nawawiyya. Existing rows must come out as "hisn"
 * (that is all an older install ever had) and new rows must be insertable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration89Test {

    private fun v8Database(): SupportSQLiteDatabase {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(RuntimeEnvironment.getApplication())
                .name(null) // in-memory
                .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {}
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // v8 shape: Hisn tables without the library column, with one chapter already in it.
                        db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_chapter` (`id` INTEGER NOT NULL, `order` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("INSERT INTO hisn_chapter (id, `order`, name) VALUES (29, 29, 'أذكار الصباح')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        return helper.writableDatabase
    }

    private fun columns(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val out = mutableSetOf<String>()
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) out.add(c.getString(idx))
            out
        }

    @Test
    fun migrate89_addsLibraryAndKeepsExistingChapters() {
        val db = v8Database()
        AppDatabase.MIGRATION_8_9.migrate(db)

        assertEquals(setOf("id", "order", "name", "library"), columns(db, "hisn_chapter"))

        db.query("SELECT library FROM hisn_chapter WHERE id = 29").use { c ->
            assertTrue("the existing chapter must survive the migration", c.moveToFirst())
            assertEquals("hisn", c.getString(0))
        }

        // The second book inserts next to it without repeating the column.
        db.execSQL("INSERT INTO hisn_chapter (id, `order`, name, library) VALUES (10002, 1, 'أذكار الإستيقاظ', 'nawawi')")
        db.query("SELECT COUNT(*) FROM hisn_chapter WHERE library = 'nawawi'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.close()
    }
}
