package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recovered database behavior with Room generation restored from the original APK schema.
 * Entities and DAO interfaces are Kotlin secondary reconstructions; no stale generated classes are used.
 */
@androidx.room.Database(entities = [Dhikr::class, Tag::class, DhikrTagCrossRef::class, DhikrHistory::class,
    HisnChapter::class, HisnItem::class, HisnFavorite::class, HisnRead::class], version = 10, exportSchema = true)
@androidx.room.TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dhikrDao(): DhikrDao
    abstract fun hisnDao(): HisnDao
    abstract fun historyDao(): HistoryDao
    abstract fun tagDao(): TagDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_chapter` (`id` INTEGER NOT NULL, `order` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL(HISN_ITEM_SQL)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hisn_item_chapterId` ON `hisn_item` (`chapterId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_favorite` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `chapterId` INTEGER NOT NULL, `itemId` INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_hisn_favorite_chapterId_itemId` ON `hisn_favorite` (`chapterId`, `itemId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `hisn_read` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `chapterId` INTEGER NOT NULL, `dateString` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
            }
        }

        /** 3.7.0: the chapter table carries the book it belongs to (Hisn al-Muslim / al-Adhkar al-Nawawiyya).
         *  Every existing row is Hisn al-Muslim, which is what the default keeps. */
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `hisn_chapter` ADD COLUMN `library` TEXT NOT NULL DEFAULT 'hisn'")
            }
        }

        /** 4.2.0: pre-normalized item text for SQL search + indices for history aggregates and hisn_read lookups. */
        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `hisn_item` ADD COLUMN `normalizedText` TEXT NOT NULL DEFAULT ''")
                val rows = ArrayList<Pair<Int, String>>(256)
                db.query("SELECT `id`, `text` FROM `hisn_item`").use { c ->
                    while (c.moveToNext()) {
                        rows.add(c.getInt(0) to normalizeArabicText(c.getString(1) ?: ""))
                    }
                }
                if (rows.isNotEmpty()) {
                    val stmt = db.compileStatement("UPDATE `hisn_item` SET `normalizedText` = ? WHERE `id` = ?")
                    try {
                        for ((id, norm) in rows) {
                            stmt.clearBindings()
                            stmt.bindString(1, norm)
                            stmt.bindLong(2, id.toLong())
                            stmt.executeUpdateDelete()
                        }
                    } finally {
                        stmt.close()
                    }
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dhikr_history_timestamp` ON `dhikr_history` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dhikr_history_dateString` ON `dhikr_history` (`dateString`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hisn_read_dateString_chapterId` ON `hisn_read` (`dateString`, `chapterId`)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            INSTANCE?.let { return it }
            synchronized(this) {
                INSTANCE?.let { return it }
                val app = context.applicationContext
                lateinit var instance: AppDatabase
                // No blanket destructive fallback: 7 -> 8 has a real migration, so a missing
                // migration for a current version must fail loudly instead of silently wiping
                // azkar, history and favorites. Only pre-7 legacy installs (before Hisn) still
                // take the destructive path, as no schema for those versions was recoverable.
                instance = Room.databaseBuilder(app, AppDatabase::class.java, "wazakkir_database")
                    .addMigrations(MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch { seedDefaults(app, instance) }
                        }
                    })
                    .build()
                INSTANCE = instance
                return instance
            }
        }

        /** First-run content: a few starter duas and the default tags. */
        private suspend fun seedDefaults(app: Context, db: AppDatabase) {
            try {
                val dhikrDao = db.dhikrDao()
                val starters = listOf(
                    starter("سؤال العفو والعافية", "اللهم إنك عفو تحب العفو فاعف عني", "10:00"),
                    starter("الثبات على الدين", "يا مقلب القلوب ثبت قلبي على دينك", "14:00"),
                    starter("خير الدنيا والآخرة", "اللهم آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار", "18:00"),
                    starter("سؤال الهدى والتقى", "اللهم إني أسألك الهدى والتقى والعفاف والغنى", "08:00"),
                    starter("الإعانة على الذكر", "اللهم أعني على ذكرك وشكرك وحسن عبادتك", "20:00")
                )
                dhikrDao.insertAll(starters)
                try {
                    val scheduler = com.example.alarm.AlarmScheduler(app)
                    dhikrDao.getEnabledDhikrSync().forEach { scheduler.schedule(it) }
                } catch (t: Throwable) {
                    android.util.Log.w("AppDatabase", "scheduling starter dhikrs failed", t)
                }
                val tagDao = db.tagDao()
                listOf(
                    Tag(0L, "أذكار الصباح", "#008080"),
                    Tag(0L, "أذكار المساء", "#800080"),
                    Tag(0L, "أذكار النوم", "#1E3A8A"),
                    Tag(0L, "أدعية عامة", "#059669")
                ).forEach { tag -> tagDao.insertTag(tag) }
            } catch (e: Exception) {
                android.util.Log.w("AppDatabase", "seeding defaults failed", e)
            }
        }

        private fun starter(title: String, content: String, time: String) =
            Dhikr(0, title, content, false, listOf(time), true, 0, 0L)

        private const val HISN_ITEM_SQL =
            "CREATE TABLE IF NOT EXISTS `hisn_item` (`id` INTEGER NOT NULL, `chapterId` INTEGER NOT NULL, `order` INTEGER NOT NULL, `text` TEXT NOT NULL, `count` INTEGER NOT NULL, `fadl` TEXT NOT NULL, `source` TEXT NOT NULL, `hokm` TEXT NOT NULL, PRIMARY KEY(`id`))"
    }
}
