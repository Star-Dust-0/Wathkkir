package com.example.fajr.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fajr.alarm.FajrAlarmScheduler
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.calculation.PrayerAdjustments
import com.example.fajr.data.CityItem
import com.example.fajr.data.FajrPreferences
import com.example.fajr.location.LocationAliasStore
import com.example.fajr.location.LocationManagerHelper
import com.example.fajr.sound.RingtoneHelper
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// Secondary reconstruction: historical Oct17-23 method bodies, original APK i40/h40/g40.
data class FajrSettingsState(
    val isAlarmEnabled: Boolean = false, val useCurrentLocation: Boolean = true,
    val cityName: String = "القاهرة، مصر", val latitude: Double = 30.0444, val longitude: Double = 31.2357,
    val nextFajrTimeFormatted: String = "--:--", val nextFajrMillis: Long = 0,
    val calculationMethod: CalculationMethod = CalculationMethod.EGYPTIAN,
    val ringtoneTitle: String = "نغمة المنبه الافتراضية", val isVibrationEnabled: Boolean = true,
    val maxDurationMinutes: Int = 5, val alarmVolume: Int = 80, val isRefreshing: Boolean = false,
    val isGpsAvailable: Boolean = true, val hasLocationPermission: Boolean = false,
    /** True when the last location refresh came back with nothing usable, so the screen can say so. */
    val locationError: Boolean = false,
    val lastLocationFixMs: Long = 0L
)

class FajrViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = FajrPreferences(application)
    private val scheduler = FajrAlarmScheduler(application)
    private val locationHelper = LocationManagerHelper(application)
    private val ringtoneHelper = RingtoneHelper(application)
    /** How old a saved fix may be before the app refreshes it on its own at start. */
    private val AUTO_REFRESH_MS = 2L * 60 * 60 * 1000
    /** How old a saved fix may be before opening the prayer screen refreshes it. */
    private val SCREEN_REFRESH_MS = 15L * 60 * 1000
    /** One fix request at a time: app start, screen open and a tap can all ask at once. */
    private val refreshing = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _uiState = MutableStateFlow(FajrSettingsState())
    val uiState = _uiState.asStateFlow()
    private val _aliasVersion = MutableStateFlow(0)
    val aliasVersion = _aliasVersion.asStateFlow()
    init {
        // 4.2.5: the constructor runs on the main thread during the first composition. Reading
        // DataStore or resolving the ringtone here either returned defaults (before hydration) or
        // blocked the first frame, so the whole load runs on IO after an awaited hydration.
        viewModelScope.launch(Dispatchers.IO) {
            prefs.awaitLoaded()
            loadSettingsNow()
            // App start: refresh the fix by itself when the saved one is old. Nothing else ever asked
            // for a location again after the first successful fetch, so the app kept an old city.
            if (shouldRefresh(AUTO_REFRESH_MS)) startLocationRefresh("app start")
        }
    }
    fun loadSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.awaitLoaded()
            loadSettingsNow()
        }
    }
    private fun loadSettingsNow() {
        val method = CalculationMethod.INSTANCE.fromId(prefs.calculationMethodId)
        val uri = ringtoneHelper.getValidRingtoneUri(prefs)
        _uiState.value = FajrSettingsState(isAlarmEnabled = prefs.isAlarmEnabled, useCurrentLocation = prefs.useCurrentLocation,
            cityName = prefs.getCityNameLocalized(L10n.lang.code), latitude = prefs.latitude, longitude = prefs.longitude,
            calculationMethod = method, ringtoneTitle = ringtoneHelper.getRingtoneTitle(uri), isVibrationEnabled = prefs.isVibrationEnabled,
            maxDurationMinutes = prefs.maxDurationMinutes, alarmVolume = prefs.alarmVolume,
            isGpsAvailable = locationHelper.isGpsEnabled(), hasLocationPermission = locationHelper.hasLocationPermission(),
            lastLocationFixMs = prefs.lastLocationFixMs)
        refreshFajrTimeInternal()
    }
    fun refreshCityDisplay() { _uiState.update { it.copy(cityName = prefs.getCityNameLocalized(L10n.lang.code)) } }
    fun isCurrentPlaceAliased(): Boolean = prefs.placeKey?.let { LocationAliasStore.aliasFor(getApplication(), it) != null } ?: false
    fun setCityAlias(alias: String?): Boolean {
        val trimmed = alias?.trim().orEmpty()
        // Oct23 16:57 fix, also present in shipped code80 ds0: old saved locations
        // can have coordinates but no place_key until the first successful geocode.
        val key = prefs.placeKey ?: locationHelper.getPlaceKeyFromCoordinates(prefs.latitude, prefs.longitude)?.also { prefs.placeKey = it }
        if (key == null || trimmed.isEmpty()) return false
        if (prefs.cityNameArOrig == null) prefs.setCityNamesOrig(prefs.getCityNameLocalized("ar"), prefs.getCityNameLocalized("en"))
        LocationAliasStore.put(getApplication(), key, trimmed); prefs.setCityNames(trimmed, trimmed)
        refreshCityDisplay(); _aliasVersion.value++; return true
    }
    /** Non-blocking alias save: geocodes missing place_key on IO instead of blocking the main thread up to 5s. */
    fun setCityAliasAsync(alias: String?, onDone: (Boolean) -> Unit) {
        val trimmed = alias?.trim().orEmpty()
        if (trimmed.isEmpty()) { onDone(false); return }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = setCityAlias(trimmed)
            kotlinx.coroutines.withContext(Dispatchers.Main) { onDone(ok) }
        }
    }
    fun clearCityAlias() {
        prefs.placeKey?.let { LocationAliasStore.remove(getApplication(), it) }
        val ar = prefs.cityNameArOrig
        if (ar != null) { prefs.setCityNames(ar, prefs.cityNameEnOrig ?: ar); prefs.clearCityNamesOrig(); refreshCityDisplay() }
        else if (prefs.useCurrentLocation) updateLocationFromGps()
        _aliasVersion.value++
    }
    fun toggleAlarm(enabled: Boolean) {
        prefs.isAlarmEnabled = enabled; _uiState.update { it.copy(isAlarmEnabled = enabled) }
        // AlarmManager IPC and the prayer calculation behind it stay off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            try { if (enabled) scheduler.scheduleNextFajrAlarm() else scheduler.cancelAllAlarms() }
            catch (t: Throwable) { android.util.Log.w("FajrViewModel", "alarm toggle scheduling failed", t) }
        }
        refreshFajrTimeInternal()
    }
    fun setUseCurrentLocation(useGps: Boolean) {
        prefs.useCurrentLocation = useGps; _uiState.update { it.copy(useCurrentLocation = useGps) }
        if (useGps) updateLocationFromGps() else refreshFajrTimeInternal()
    }
    fun updateLocationFromGps() { startLocationRefresh("requested") }
    fun retryLocation() { startLocationRefresh("retry") }

    /** Prayer screen open/resume: refresh when the saved fix is older than [SCREEN_REFRESH_MS]. */
    fun refreshLocationIfStale() { if (shouldRefresh(SCREEN_REFRESH_MS)) startLocationRefresh("prayer screen") }

    private fun shouldRefresh(minAgeMs: Long): Boolean {
        if (!prefs.useCurrentLocation || !locationHelper.hasLocationPermission()) return false
        val age = System.currentTimeMillis() - prefs.lastLocationFixMs
        if (age < minAgeMs) return false
        android.util.Log.i("FajrViewModel", "saved fix is ${age / 60_000} min old, refreshing")
        return true
    }

    private fun startLocationRefresh(reason: String) {
        if (!refreshing.compareAndSet(false, true)) {
            android.util.Log.i("FajrViewModel", "location refresh already running, skipping: $reason")
            return
        }
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try { updateLocationFromGpsInternal() } finally { refreshing.set(false) }
        }
    }

    /**
     * Awaits a quality-checked fix (see [LocationManagerHelper.getFreshLocation]), saves it, then
     * re-arms every time-based consumer from the NEW coordinates. Nothing schedules alarms while a
     * location update is still in flight, so a stale fix can never feed the Fajr alarm or the bells.
     */
    private suspend fun updateLocationFromGpsInternal() {
        _uiState.update { it.copy(isRefreshing = true) }
        val permitted = locationHelper.hasLocationPermission(); val gps = locationHelper.isGpsEnabled()
        _uiState.update { it.copy(isGpsAvailable = gps, hasLocationPermission = permitted) }
        if (permitted && gps) {
            var loc = locationHelper.getFreshLocation()
            if (loc == null) {
                // One automatic retry before telling the user anything: the first attempt may have
                // started GPS cold, and a second window usually lands.
                android.util.Log.w("FajrViewModel", "first location attempt returned nothing; retrying once")
                loc = locationHelper.getFreshLocation()
            }
            if (loc != null) {
                prefs.latitude = loc.latitude; prefs.longitude = loc.longitude
                // 4.2.5: one English geocode returns both the display name and the alias key,
                // so a location refresh costs two geocoder calls instead of three.
                var ar = locationHelper.getCityNameFromCoordinates(loc.latitude, loc.longitude, Locale("ar"))
                val english = locationHelper.resolveEnglishPlace(loc.latitude, loc.longitude)
                var en = english.first
                val key = english.second
                prefs.placeKey = key
                if (key != null) LocationAliasStore.aliasFor(getApplication(), key)?.let { ar = it; en = it }
                prefs.setCityNames(ar, en)
                val fixNow = System.currentTimeMillis()
                prefs.lastLocationFixMs = fixNow
                android.util.Log.i("FajrViewModel", "location saved: %.5f,%.5f provider=%s -> %s".format(Locale.US, loc.latitude, loc.longitude, loc.provider, en))
                _uiState.update { it.copy(cityName = if (L10n.lang.code == "ar") ar else en, latitude = loc.latitude,
                    longitude = loc.longitude, isGpsAvailable = true, hasLocationPermission = true, locationError = false, lastLocationFixMs = fixNow) }
            } else {
                // Nothing usable came back: say it instead of silently keeping the old city.
                android.util.Log.w("FajrViewModel", "location refresh failed: no fix passed the policy (permitted=$permitted gps=$gps)")
                _uiState.update { it.copy(locationError = true) }
            }
        } else {
            android.util.Log.w("FajrViewModel", "location refresh skipped: permitted=$permitted gps=$gps")
            _uiState.update { it.copy(locationError = false) }
        }
        refreshFajrTimeInternal()
        rescheduleAll()
        _uiState.update { it.copy(isRefreshing = false) }
    }

    /** Central re-arm after any location/calculation change: prayer bells, the Fajr alarm, all widgets. */
    private fun rescheduleAll() {
        val app = getApplication<Application>()
        try { com.example.prayer.alerts.PrayerAlertScheduler.scheduleAll(app) } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "alert reschedule failed", t) }
        try { if (prefs.isAlarmEnabled) scheduler.scheduleNextFajrAlarm() } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "fajr reschedule failed", t) }
        try { com.example.widget.WidgetUpdater.updateAll(app) } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "home widget update failed", t) }
        try { com.example.lockwidgets.LockWidgets.updateAll(app) } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "lock widget update failed", t) }
        try { com.example.utils.WearSync.push(app) } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "wear sync failed", t) }
    }

    /** Re-arms the Fajr alarm and prayer bells, e.g. after returning from system exact-alarm settings. */
    fun rescheduleAlarms() { viewModelScope.launch(Dispatchers.IO) {
        try { if (prefs.isAlarmEnabled) scheduler.scheduleNextFajrAlarm() } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "fajr reschedule failed", t) }
        try { com.example.prayer.alerts.PrayerAlertScheduler.scheduleAll(getApplication()) } catch (t: Throwable) { android.util.Log.w("FajrViewModel", "alert reschedule failed", t) }
    } }
    fun setCity(city: CityItem) {
        prefs.useCurrentLocation = false; prefs.latitude = city.latitude; prefs.longitude = city.longitude
        var ar = city.cityNameAr + "، " + city.countryNameAr; var en = city.cityNameEn + ", " + city.countryNameEn
        val key = String.format(Locale.US, "m|%.4f|%.4f", city.latitude, city.longitude); prefs.placeKey = key
        LocationAliasStore.aliasFor(getApplication(), key)?.let { ar = it; en = it }
        prefs.setCityNames(ar, en); prefs.countryName = city.countryNameAr
        _uiState.update { it.copy(useCurrentLocation = false, cityName = if (L10n.lang.code == "ar") ar else en, latitude = city.latitude, longitude = city.longitude) }
        refreshFajrTimeInternal()
        viewModelScope.launch(Dispatchers.IO) { rescheduleAll() }
    }
    fun setCalculationMethod(method: CalculationMethod) {
        prefs.calculationMethodId = method.id; _uiState.update { it.copy(calculationMethod = method) }
        refreshFajrTimeInternal()
        viewModelScope.launch(Dispatchers.IO) { rescheduleAll() }
    }
    fun setRingtone(uri: Uri, title: String) { prefs.ringtoneUri = uri.toString(); prefs.ringtoneTitle = title; _uiState.update { it.copy(ringtoneTitle = title) } }
    fun toggleVibration(enabled: Boolean) { prefs.isVibrationEnabled = enabled; _uiState.update { it.copy(isVibrationEnabled = enabled) } }
    fun setMaxDuration(minutes: Int) { prefs.maxDurationMinutes = minutes; _uiState.update { it.copy(maxDurationMinutes = minutes) } }
    fun setAlarmVolume(volume: Int) { prefs.alarmVolume = volume; _uiState.update { it.copy(alarmVolume = volume) } }
    fun refreshFajrTimeManually() {
        // The GPS path awaits the fix and re-arms everything itself, guarded by [refreshing] so
        // overlapping GPS requests cannot race.
        if (prefs.useCurrentLocation) { startLocationRefresh("manual"); return }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isRefreshing = true) }
            refreshFajrTimeInternal()
            rescheduleAll()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }
    private fun refreshFajrTimeInternal() {
        val state = _uiState.value; val calendar = Calendar.getInstance()
        var time = PrayerAdjustments.fajrTime(getApplication(), calendar, state.latitude, state.longitude, state.calculationMethod)
        val tomorrow = time <= System.currentTimeMillis()
        if (tomorrow) { calendar.add(Calendar.DAY_OF_YEAR, 1); time = PrayerAdjustments.fajrTime(getApplication(), calendar, state.latitude, state.longitude, state.calculationMethod) }
        val fmt = Calendar.getInstance().apply { timeInMillis = time }
        val hm = SimpleDateFormat("hh:mm", Locale.US).format(fmt.time)
        val marker = L10n.t(if (fmt.get(Calendar.AM_PM) == 0) S.AmMarker else S.PmMarker)
        val prefix = L10n.t(if (tomorrow) S.TomorrowAt else S.TodayAt)
        _uiState.update { it.copy(nextFajrTimeFormatted = "$prefix $hm $marker", nextFajrMillis = time) }
    }
    fun playRingtonePreview(uri: Uri) { ringtoneHelper.playPreview(uri, _uiState.value.alarmVolume / 100f) }
    fun stopRingtonePreview() { ringtoneHelper.stopPreview() }

    override fun onCleared() {
        ringtoneHelper.stopPreview()
        super.onCleared()
    }
}
