package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Hisn el-Muslim content. Source: https://github.com/muslimpack/HisnElmoslem_App (GPL-3.0).
 * Imported once from assets/hisn_elmoslem.json.
 *
 * 3.7.0: the same tables also hold a second library, al-Adhkar of Imam al-Nawawi
 * (source: https://github.com/muslimpack/Al-Azkar, GPL-3.0), imported from
 * assets/azkar_nawawi.json. [library] says which book a chapter belongs to; chapter and
 * item ids of the second library are offset (10000 / 100000) so nothing collides and
 * favorites and read marks keep working across both books.
 */
const val HISN_LIBRARY = "hisn"
const val NAWAWI_LIBRARY = "nawawi"

private val TASHKEEL_TATWEEL_REGEX = Regex("[\\u064B-\\u0652\\u0670\\u06D6-\\u06ED\\u0640]")
private val ALEF_VARIANTS_REGEX = Regex("[\\u0622\\u0623\\u0625\\u0671]")

/** Strips tashkeel/tatweel and unifies alef/yaa/taa-marbuta so search works on vocalised text. */
fun normalizeArabicText(s: String): String =
    s.replace(TASHKEEL_TATWEEL_REGEX, "")
        .replace(ALEF_VARIANTS_REGEX, "\u0627")
        .replace('\u0649', '\u064A')
        .replace('\u0629', '\u0647')

@Entity(tableName = "hisn_chapter")
data class HisnChapter(
    @PrimaryKey val id: Int,
    val order: Int,
    val name: String,
    @ColumnInfo(defaultValue = "hisn") val library: String = HISN_LIBRARY
)

@Entity(tableName = "hisn_item", indices = [Index(value = ["chapterId"])])
data class HisnItem(
    @PrimaryKey val id: Int,
    val chapterId: Int,
    val order: Int,
    val text: String,
    val count: Int,
    val fadl: String,
    val source: String,
    val hokm: String,
    @ColumnInfo(defaultValue = "") val normalizedText: String = ""
)

/** itemId == 0 means the whole chapter is a favorite. */
@Entity(tableName = "hisn_favorite", indices = [Index(value = ["chapterId", "itemId"], unique = true)])
data class HisnFavorite(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chapterId: Int,
    val itemId: Int = 0
)

@Entity(tableName = "hisn_read", indices = [Index(value = ["dateString", "chapterId"])])
data class HisnRead(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chapterId: Int,
    val dateString: String,
    val timestamp: Long
)

data class ChapterItemCount(val chapterId: Int, val itemCount: Int)

@Dao
interface HisnDao {
    @Query("SELECT * FROM hisn_chapter ORDER BY `order`")
    fun chapters(): Flow<List<HisnChapter>>

    @Query("SELECT * FROM hisn_item WHERE chapterId = :chapterId ORDER BY `order`")
    fun itemsForChapter(chapterId: Int): Flow<List<HisnItem>>

    @Query("SELECT DISTINCT chapterId FROM hisn_item WHERE normalizedText LIKE '%' || :q || '%'")
    suspend fun searchChapterIdsByItemText(q: String): List<Int>

    @Query("SELECT chapterId, COUNT(*) AS itemCount FROM hisn_item GROUP BY chapterId")
    fun itemCounts(): Flow<List<ChapterItemCount>>

    @Query("SELECT COUNT(*) FROM hisn_chapter WHERE library = :library")
    suspend fun chapterCount(library: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(list: List<HisnChapter>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(list: List<HisnItem>)

    @Query("SELECT * FROM hisn_favorite")
    fun favorites(): Flow<List<HisnFavorite>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(fav: HisnFavorite)

    @Query("DELETE FROM hisn_favorite WHERE chapterId = :chapterId AND itemId = :itemId")
    suspend fun removeFavorite(chapterId: Int, itemId: Int)

    /** 4.2.5: the toggle asks the database instead of the WhileSubscribed(5000) cache snapshot. */
    @Query("SELECT EXISTS(SELECT 1 FROM hisn_favorite WHERE chapterId = :chapterId AND itemId = :itemId)")
    suspend fun isFavorite(chapterId: Int, itemId: Int): Boolean

    @Insert
    suspend fun insertRead(read: HisnRead)

    @Query("SELECT COUNT(*) FROM hisn_read WHERE chapterId = :chapterId AND dateString = :date")
    fun readToday(chapterId: Int, date: String): Flow<Int>

    @Query("SELECT chapterId FROM hisn_read WHERE dateString = :date GROUP BY chapterId")
    fun chaptersReadOn(date: String): Flow<List<Int>>
}
