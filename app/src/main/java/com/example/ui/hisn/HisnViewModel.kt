package com.example.ui.hisn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

/** Strips tashkeel/tatweel and unifies alef/yaa/taa-marbuta so search works on vocalised text. */
fun normalizeArabic(s: String): String = normalizeArabicText(s)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HisnViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val dao = db.hisnDao()

    // 4.2.5: the cached formatter replaces one SimpleDateFormat allocation per call.
    private val today: String get() = com.example.utils.DateFormats.of("yyyy-MM-dd", Locale.US).format(Date())
    private val todayFlow = MutableStateFlow(today)
    fun refreshToday() { todayFlow.value = today }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    fun setQuery(q: String) { _query.value = q }

    private val _onlyFavorites = MutableStateFlow(true)
    val onlyFavorites: StateFlow<Boolean> = _onlyFavorites.asStateFlow()
    fun setOnlyFavorites(v: Boolean) { _onlyFavorites.value = v }

    // 3.7.0: which book the chapter list shows (Hisn al-Muslim or al-Adhkar al-Nawawiyya).
    private val _library = MutableStateFlow(HISN_LIBRARY)
    val library: StateFlow<String> = _library.asStateFlow()
    fun setLibrary(v: String) { _library.value = v }

    val chapters: StateFlow<List<HisnChapter>> = dao.chapters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val itemCounts: StateFlow<Map<Int, Int>> = dao.itemCounts().map { l -> l.associate { it.chapterId to it.itemCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val favorites: StateFlow<List<HisnFavorite>> = dao.favorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val readToday: StateFlow<Set<Int>> = todayFlow
        .flatMapLatest { date -> dao.chaptersReadOn(date).map { it.toSet() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val debouncedQuery: Flow<String> = _query
        .map { it.trim() }
        .debounce(200L)
        .distinctUntilChanged()

    private val matchedItemChapterIds: Flow<Pair<String, Set<Int>>> = debouncedQuery
        .mapLatest { raw ->
            val q = normalizeArabic(raw)
            if (q.isBlank()) "" to emptySet()
            else q to dao.searchChapterIdsByItemText(q).toSet()
        }
        .onStart { emit("" to emptySet()) }
        .flowOn(Dispatchers.Default)

    val filteredChapters: StateFlow<List<HisnChapter>> = combine(
        chapters,
        favorites,
        _onlyFavorites,
        _library,
        matchedItemChapterIds
    ) { allChapters, allFavs, onlyFav, lib, queryAndHits ->
        val favChapterIds = allFavs.filter { it.itemId == 0 }.mapTo(HashSet()) { it.chapterId }
        val book = allChapters.filter { it.library == lib }
        val (q, hitIds) = queryAndHits
        if (q.isBlank()) {
            if (onlyFav) book.filter { favChapterIds.contains(it.id) } else book
        } else {
            val matches = book.filter { normalizeArabic(it.name).contains(q) || hitIds.contains(it.id) }
            matches.sortedByDescending { favChapterIds.contains(it.id) }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun itemsForChapter(chapterId: Int): Flow<List<HisnItem>> = dao.itemsForChapter(chapterId)

    init {
        viewModelScope.launch {
            while (true) {
                refreshToday()
                val now = Calendar.getInstance()
                val nextMidnight = (now.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                kotlinx.coroutines.delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L))
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            try { HisnImporter.ensureImported(getApplication(), db) } catch (e: Exception) { android.util.Log.w("HisnViewModel", "hisn import failed", e) }
        }
    }

    fun toggleChapterFavorite(chapterId: Int) = toggle(chapterId, 0)
    fun toggleItemFavorite(chapterId: Int, itemId: Int) = toggle(chapterId, itemId)

    private fun toggle(chapterId: Int, itemId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            // 4.2.5: reading favorites.value was a cache snapshot that can be empty (or stale) while
            // the flow is not collected, which made a double tap add twice and never remove.
            // The check and the write now happen in one transaction against the database.
            db.withTransaction {
                val exists = dao.isFavorite(chapterId, itemId)
                if (exists) dao.removeFavorite(chapterId, itemId)
                else dao.addFavorite(HisnFavorite(chapterId = chapterId, itemId = itemId))
            }
        }
    }

    fun markChapterRead(chapterId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertRead(HisnRead(chapterId = chapterId, dateString = today, timestamp = System.currentTimeMillis()))
        }
    }
}
