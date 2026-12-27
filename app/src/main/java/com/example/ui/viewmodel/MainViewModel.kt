package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.data.*
import com.example.ui.theme.FontChoice
import com.example.utils.NotifPrefs
import com.example.utils.WearSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Secondary reconstruction of uncovered base: historical MainViewModel Java fragments
// and original APK mu0, ku0, iu0, ju0, lu0, f7, g7, sa, ms. Not the newer rebuilt tree.
data class DhikrStats(
    val todayCount: Int = 0, val weekCount: Int = 0, val monthCount: Int = 0,
    val totalCount: Int = 0, val streakDays: Int = 0,
    val topReadDhikr: List<Pair<Int, Int>> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("tasbeeh_prefs", 0)
    private val appPrefs = application.getSharedPreferences("app_prefs", 0)
    private val db = AppDatabase.getDatabase(application)
    private val repository = DhikrRepository(db, db.dhikrDao(), db.tagDao(), db.historyDao())
    private val alarmScheduler = AlarmScheduler(application)
    init { NotifPrefs.migrate(application) }
    private val _language = MutableStateFlow(appPrefs.getString("language", "ar") ?: "ar")
    val language = _language.asStateFlow()
    private val _vibrationEnabled = MutableStateFlow(appPrefs.getBoolean("vibration_enabled", true))
    val vibrationEnabled = _vibrationEnabled.asStateFlow()
    // 3.7.0: alerts vibrate only, with no sound.
    private val _vibrationOnly = MutableStateFlow(appPrefs.getBoolean("vibration_only", false))
    val vibrationOnly = _vibrationOnly.asStateFlow()
    private val _useDeviceFont = MutableStateFlow(appPrefs.getBoolean("use_device_font", true))
    val useDeviceFont = _useDeviceFont.asStateFlow()
    private val _appFont = MutableStateFlow(FontChoice.fromId(appPrefs.getString("app_font", null)
        ?: if (appPrefs.contains("use_device_font") && appPrefs.getBoolean("use_device_font", false)) "system" else "app"))
    val appFont = _appFont.asStateFlow()
    private val _notificationSound = MutableStateFlow(appPrefs.getString("notification_sound", "default") ?: "default")
    val notificationSound = _notificationSound.asStateFlow()
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()
    private val _selectedTag = MutableStateFlow<Tag?>(null)
    val selectedTag = _selectedTag.asStateFlow()
    private val _tasbeehCount = MutableStateFlow(prefs.getInt("count", 0))
    val tasbeehCount = _tasbeehCount.asStateFlow()
    // 3.7.0: the tasbih target is his to set (33 / 99 / 100 or any number he types) and survives
    // leaving the screen and restarting the app - it used to reset to 33 on every visit.
    private val _tasbeehTarget = MutableStateFlow(prefs.getInt("target", 33).coerceIn(1, 100000))
    val tasbeehTarget = _tasbeehTarget.asStateFlow()
    private val _selectedDhikrFromNotification = MutableStateFlow<Dhikr?>(null)
    val selectedDhikrFromNotification = _selectedDhikrFromNotification.asStateFlow()
    private val sharing = SharingStarted.WhileSubscribed(5000)
    val allHistory = repository.getRecentHistory(50).stateIn(viewModelScope, sharing, emptyList())
    /**
     * 4.2.5: the day/week/month windows were computed once, when the ViewModel was created, so the
     * "today" counters kept counting the previous day's reads past midnight until the process died.
     * The window is now keyed on the local day: [refreshToday] (called from ON_RESUME) restarts it.
     */
    private val todayFlow = MutableStateFlow(todayKey())
    fun refreshToday() { todayFlow.value = todayKey() }
    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    @OptIn(ExperimentalCoroutinesApi::class)
    val stats: StateFlow<DhikrStats> = todayFlow.flatMapLatest { today ->
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val todayMs = cal.timeInMillis
        val weekMs = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
        val monthMs = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        combine(
            repository.getHistoryCountSince(todayMs),
            repository.getHistoryCountSince(weekMs),
            repository.getHistoryCountSince(monthMs),
            repository.totalHistoryCount,
            combine(repository.distinctReadDates, repository.topReadDhikr) { d, t -> d to t }
        ) { todayCount, week, month, total, datesAndTop ->
            val dates = datesAndTop.first.toHashSet()
            val check = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            if (!dates.contains(sdf.format(check.time))) check.add(Calendar.DAY_OF_YEAR, -1)
            var streak = 0
            while (dates.contains(sdf.format(check.time))) { streak++; check.add(Calendar.DAY_OF_YEAR, -1) }
            DhikrStats(todayCount, week, month, total, streak, datesAndTop.second.map { it.dhikrId to it.cnt })
        }.flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, sharing, DhikrStats())
    val allDhikr = repository.allDhikr.stateIn(viewModelScope, sharing, emptyList())
    val favoriteDhikr = repository.favoriteDhikr.stateIn(viewModelScope, sharing, emptyList())
    val enabledDhikr = repository.enabledDhikr.stateIn(viewModelScope, sharing, emptyList())
    val allTags = repository.allTags.stateIn(viewModelScope, sharing, emptyList())
    val dhikrsWithTags = repository.dhikrsWithTags.stateIn(viewModelScope, sharing, emptyList())

    fun updateAppFont(choice: FontChoice) { _appFont.value = choice; appPrefs.edit().putString("app_font", choice.id).apply() }
    fun updateLanguage(lang: String) {
        _language.value = lang; appPrefs.edit().putString("language", lang).apply()
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { WearSync.push(app) }
    }
    fun updateVibrationEnabled(enabled: Boolean) {
        _vibrationEnabled.value = enabled
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { NotifPrefs.setVibration(app, enabled) }
    }
    fun updateVibrationOnly(on: Boolean) {
        _vibrationOnly.value = on
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { NotifPrefs.setVibrationOnly(app, on) }
    }
    // 3.7.0 (his call): one notification mode - sound + vibration, vibration only, or a silent notification.
    private val _alertMode: MutableStateFlow<Int> = MutableStateFlow(NotifPrefs.alertMode(application))
    val alertMode: StateFlow<Int> = _alertMode.asStateFlow()
    fun updateAlertMode(mode: Int) {
        _alertMode.value = mode
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { NotifPrefs.setAlertMode(app, mode) }
    }
    fun updateUseDeviceFont(use: Boolean) { _useDeviceFont.value = use; appPrefs.edit().putBoolean("use_device_font", use).apply() }
    fun updateNotificationSound(sound: String) {
        _notificationSound.value = sound
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { NotifPrefs.setTone(app, sound, NotifPrefs.titleFor(app, sound)) }
    }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSelectedTag(tag: Tag?) { _selectedTag.value = tag }
    fun toggleFavorite(dhikr: Dhikr) { viewModelScope.launch { repository.update(dhikr.copy(isFavorite = !dhikr.isFavorite)) } }
    fun toggleEnabled(dhikr: Dhikr) { viewModelScope.launch {
        val updated = dhikr.copy(isEnabled = !dhikr.isEnabled)
        repository.update(updated)
        // 4.2.5: AlarmManager calls are IPC and must not run on the main dispatcher.
        withContext(Dispatchers.IO) {
            if (updated.isEnabled) alarmScheduler.schedule(updated) else alarmScheduler.cancel(updated)
        }
    } }
    fun updateTimes(dhikr: Dhikr, newTimes: List<String>) { viewModelScope.launch {
        val updated = dhikr.copy(reminderTimes = newTimes, isEnabled = true)
        repository.update(updated)
        withContext(Dispatchers.IO) { alarmScheduler.schedule(updated) }
    } }
    fun addDhikrWithSchedule(title: String, content: String, times: List<String>) { viewModelScope.launch {
        val dhikr = Dhikr(title = title, content = content, reminderTimes = times, isEnabled = true)
        val id = repository.insert(dhikr).toInt()
        withContext(Dispatchers.IO) { alarmScheduler.schedule(dhikr.copy(id = id)) }
    } }
    fun addDhikrWithScheduleAndTags(title: String, content: String, times: List<String>, tagIds: List<Long>) { viewModelScope.launch {
        val dhikr = Dhikr(title = title, content = content, reminderTimes = times, isEnabled = true)
        // Plain sequential suspend chain: Room inserts always suspend, so the old
        // resume-detection path took the "resumed" branch on every real insert and the
        // tag link was silently skipped. Insert, link, then schedule - no partial states.
        val id = repository.insert(dhikr).toInt()
        if (tagIds.isNotEmpty()) repository.updateDhikrTags(id, tagIds)
        withContext(Dispatchers.IO) { alarmScheduler.schedule(dhikr.copy(id = id)) }
    } }
    fun updateDhikrWithTags(dhikr: Dhikr, newTitle: String, newContent: String, tagIds: List<Long>) { viewModelScope.launch {
        val updated = dhikr.copy(title = newTitle, content = newContent)
        repository.update(updated); repository.updateDhikrTags(dhikr.id, tagIds)
        if (updated.isEnabled) withContext(Dispatchers.IO) { alarmScheduler.schedule(updated) }
    } }
    fun updateDhikrText(dhikr: Dhikr, newTitle: String, newContent: String) { viewModelScope.launch {
        val updated = dhikr.copy(title = newTitle, content = newContent)
        repository.update(updated); if (updated.isEnabled) withContext(Dispatchers.IO) { alarmScheduler.schedule(updated) }
    } }
    fun updateDhikrTags(dhikrId: Int, tagIds: List<Long>) { viewModelScope.launch { repository.updateDhikrTags(dhikrId, tagIds) } }
    fun addTag(name: String, colorHex: String = "#008080", onCreated: ((Tag?) -> Unit)? = null) { viewModelScope.launch {
        val tag = repository.getOrCreateTagByName(name, colorHex); onCreated?.invoke(tag)
    } }
    fun updateTag(tag: Tag) { viewModelScope.launch { repository.updateTag(tag) } }
    fun deleteTag(tag: Tag) { viewModelScope.launch {
        if (_selectedTag.value?.tagId == tag.tagId) _selectedTag.value = null
        repository.deleteTag(tag)
    } }
    fun deleteDhikr(dhikr: Dhikr) { viewModelScope.launch {
        repository.delete(dhikr.id)
        withContext(Dispatchers.IO) { alarmScheduler.cancel(dhikr) }
    } }
    fun incrementTasbeeh() { val n = _tasbeehCount.value + 1; _tasbeehCount.value = n; prefs.edit().putInt("count", n).apply() }
    fun setTasbeehTarget(target: Int) {
        val v = target.coerceIn(1, 100000)
        _tasbeehTarget.value = v
        prefs.edit().putInt("target", v).apply()
    }
    fun resetTasbeeh() { _tasbeehCount.value = 0; prefs.edit().putInt("count", 0).apply() }
    fun onDhikrSelectedFromNotification(dhikrId: Int) { viewModelScope.launch { _selectedDhikrFromNotification.value = repository.getDhikrById(dhikrId) } }
    fun clearSelectedDhikrFromNotification() { _selectedDhikrFromNotification.value = null }
    fun markAsRead(dhikrId: Int) { viewModelScope.launch { repository.markAsRead(dhikrId) } }
    fun markAsRead(dhikr: Dhikr) = markAsRead(dhikr.id)
}
