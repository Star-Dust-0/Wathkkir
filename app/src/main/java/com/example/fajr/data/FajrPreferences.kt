package com.example.fajr.data

import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.WeakHashMap

/**
 * Jetpack DataStore (Preferences) wrapper replacing SharedPreferences for FajrPreferences keys.
 *
 * Sibling keys in legacy `fajr_prefs` (calculation adjustments, widget_* settings, HijriEvents,
 * LocationAliasStore) are intentionally excluded via an explicit `keysToMigrate` allowlist.
 * Latitude and longitude are migrated from legacy Float keys to full-precision Double keys.
 */
class FajrPreferences(context: Context) {
    private val appCtx: Context = context.applicationContext ?: context
    private val holder: StoreHolder = getOrCreateHolder(appCtx)

    /** True once the DataStore snapshot has been loaded at least once. */
    val isHydrated: Boolean get() = holder.hydrated

    private fun currentPrefs(): Preferences {
        if (!holder.hydrated) {
            // Never block first composition; UI callers collect the exposed flows instead.
            if (Looper.myLooper() == Looper.getMainLooper()) {
                Log.w("FajrPreferences", "Synchronous getter used on main thread before DataStore hydration")
                return holder.snapshot.value
            }
            // Background/receiver compatibility fallback only.
            synchronized(holder) {
                if (!holder.hydrated) {
                    val loaded = runBlocking(Dispatchers.IO) {
                        withTimeoutOrNull(1_500L) {
                            holder.dataStore.data
                                .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
                                .first()
                        }
                    }
                    if (loaded != null) {
                        holder.snapshot.update { loaded }
                        holder.hydrated = true
                    } else {
                        Log.w("FajrPreferences", "DataStore hydration timed out; leaving hydrated=false for retry")
                    }
                }
            }
        }
        return holder.snapshot.value
    }

    private fun <T> update(key: Preferences.Key<T>, value: T) {
        holder.snapshot.update { current -> current.toMutablePreferences().apply { this[key] = value }.toPreferences() }
        holder.ioScope.launch {
            holder.dataStore.edit { prefs -> prefs[key] = value }
        }
    }

    private fun updateBlock(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        holder.snapshot.update { current -> current.toMutablePreferences().apply(block).toPreferences() }
        holder.ioScope.launch {
            holder.dataStore.edit { prefs -> block(prefs) }
        }
    }

    /** Reactive DataStore streams. */
    val preferencesFlow: Flow<Preferences> get() = holder.snapshot
    val latitudeFlow: Flow<Double> get() = holder.snapshot.map { it[KEY_LATITUDE] ?: DEFAULT_LAT }
    val longitudeFlow: Flow<Double> get() = holder.snapshot.map { it[KEY_LONGITUDE] ?: DEFAULT_LON }
    val isAlarmEnabledFlow: Flow<Boolean> get() = holder.snapshot.map { it[KEY_ALARM_ENABLED] ?: false }
    val calculationMethodIdFlow: Flow<Int> get() = holder.snapshot.map { it[KEY_CALC_METHOD] ?: 1 }
    val cityNameFlow: Flow<String> get() = holder.snapshot.map { it[KEY_CITY_NAME] ?: DEFAULT_CITY }
    val alarmAfterMinFlow: Flow<Int> get() = holder.snapshot.map { it[KEY_ALARM_AFTER_MIN] ?: 0 }
    val alarmBeforeMinFlow: Flow<Int> get() = holder.snapshot.map { it[KEY_ALARM_BEFORE_MIN] ?: 0 }
    val snoozeMinutesFlow: Flow<Int> get() = holder.snapshot.map { it[KEY_SNOOZE_MIN] ?: 10 }
    val countryNameFlow: Flow<String> get() = holder.snapshot.map { it[KEY_COUNTRY_NAME] ?: DEFAULT_COUNTRY }

    suspend fun awaitLoaded() {
        if (holder.hydrated) return
        val loaded = holder.dataStore.data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()
        holder.snapshot.update { loaded }
        holder.hydrated = true
    }

    var alarmAfterMin: Int
        get() = currentPrefs()[KEY_ALARM_AFTER_MIN] ?: 0
        set(value) = update(KEY_ALARM_AFTER_MIN, value)

    var alarmBeforeMin: Int
        get() = currentPrefs()[KEY_ALARM_BEFORE_MIN] ?: 0
        set(value) = update(KEY_ALARM_BEFORE_MIN, value)

    var alarmVolume: Int
        get() = currentPrefs()[KEY_ALARM_VOLUME] ?: 80
        set(value) = update(KEY_ALARM_VOLUME, value)

    var calculationMethodId: Int
        get() = currentPrefs()[KEY_CALC_METHOD] ?: 1
        set(value) = update(KEY_CALC_METHOD, value)

    var cityName: String
        get() = currentPrefs()[KEY_CITY_NAME] ?: DEFAULT_CITY
        set(value) = update(KEY_CITY_NAME, value)

    var cityNameArOrig: String?
        get() = currentPrefs()[KEY_CITY_NAME_AR_ORIG]
        set(value) = if (value == null) updateBlock { it.remove(KEY_CITY_NAME_AR_ORIG) } else update(KEY_CITY_NAME_AR_ORIG, value)

    var cityNameEnOrig: String?
        get() = currentPrefs()[KEY_CITY_NAME_EN_ORIG]
        set(value) = if (value == null) updateBlock { it.remove(KEY_CITY_NAME_EN_ORIG) } else update(KEY_CITY_NAME_EN_ORIG, value)

    var countryName: String
        get() = currentPrefs()[KEY_COUNTRY_NAME] ?: DEFAULT_COUNTRY
        set(value) = update(KEY_COUNTRY_NAME, value)

    var lastAlarmTriggeredDate: String
        get() = currentPrefs()[KEY_LAST_ALARM_DATE] ?: ""
        set(value) = update(KEY_LAST_ALARM_DATE, value)

    var lastCalculatedFajrTimeMillis: Long
        get() = currentPrefs()[KEY_LAST_FAJR_TIME] ?: 0L
        set(value) = update(KEY_LAST_FAJR_TIME, value)

    /** When the coordinates in this file last came from a real fix; 0 means never. */
    var lastLocationFixMs: Long
        get() = currentPrefs()[KEY_LAST_LOC_FIX_MS] ?: 0L
        set(value) = update(KEY_LAST_LOC_FIX_MS, value)

    var latitude: Double
        get() = currentPrefs()[KEY_LATITUDE] ?: DEFAULT_LAT
        set(value) = update(KEY_LATITUDE, value)

    var longitude: Double
        get() = currentPrefs()[KEY_LONGITUDE] ?: DEFAULT_LON
        set(value) = update(KEY_LONGITUDE, value)

    var maxDurationMinutes: Int
        get() = currentPrefs()[KEY_MAX_DURATION_MIN] ?: 5
        set(value) = update(KEY_MAX_DURATION_MIN, value)

    var placeKey: String?
        get() = currentPrefs()[KEY_PLACE_KEY]
        set(value) = if (value == null) updateBlock { it.remove(KEY_PLACE_KEY) } else update(KEY_PLACE_KEY, value)

    var ringtoneTitle: String
        get() = currentPrefs()[KEY_RINGTONE_TITLE] ?: DEFAULT_RINGTONE
        set(value) = update(KEY_RINGTONE_TITLE, value)

    var ringtoneUri: String
        get() = currentPrefs()[KEY_RINGTONE_URI] ?: ""
        set(value) = update(KEY_RINGTONE_URI, value)

    var snoozeCount: Int
        get() = currentPrefs()[KEY_SNOOZE_COUNT] ?: 0
        set(value) = update(KEY_SNOOZE_COUNT, value)

    var snoozeMinutes: Int
        get() = currentPrefs()[KEY_SNOOZE_MIN] ?: 10
        set(value) = update(KEY_SNOOZE_MIN, value)

    var useCurrentLocation: Boolean
        get() = currentPrefs()[KEY_USE_CURRENT_LOC] ?: true
        set(value) = update(KEY_USE_CURRENT_LOC, value)

    var widgetBarColor: String
        get() = currentPrefs()[KEY_WIDGET_BAR_COLOR] ?: "default"
        set(value) = update(KEY_WIDGET_BAR_COLOR, value)

    var isAlarmEnabled: Boolean
        get() = currentPrefs()[KEY_ALARM_ENABLED] ?: false
        set(value) = update(KEY_ALARM_ENABLED, value)

    var isVibrationEnabled: Boolean
        get() = currentPrefs()[KEY_VIBRATION_ENABLED] ?: true
        set(value) = update(KEY_VIBRATION_ENABLED, value)

    fun clearCityNamesOrig() {
        updateBlock {
            it.remove(KEY_CITY_NAME_AR_ORIG)
            it.remove(KEY_CITY_NAME_EN_ORIG)
        }
    }

    fun getCityNameLocalized(lang: String?): String {
        val prefs = currentPrefs()
        val fallback = prefs[KEY_CITY_NAME] ?: DEFAULT_CITY
        return if ("ar" == lang) {
            prefs[KEY_CITY_NAME_AR] ?: fallback
        } else {
            prefs[KEY_CITY_NAME_EN] ?: prefs[KEY_CITY_NAME_AR] ?: fallback
        }
    }

    fun getSlotDate(slot: String): String =
        currentPrefs()[stringPreferencesKey("alarm_slot_date_$slot")] ?: ""

    fun setCityNames(ar: String, en: String) {
        updateBlock {
            it[KEY_CITY_NAME] = ar
            it[KEY_CITY_NAME_AR] = ar
            it[KEY_CITY_NAME_EN] = en
        }
    }

    fun setCityNamesOrig(ar: String, en: String) {
        updateBlock {
            it[KEY_CITY_NAME_AR_ORIG] = ar
            it[KEY_CITY_NAME_EN_ORIG] = en
        }
    }

    fun setSlotDate(slot: String, value: String) {
        update(stringPreferencesKey("alarm_slot_date_$slot"), value)
    }

    private class StoreHolder(
        val dataStore: DataStore<Preferences>,
        val ioScope: CoroutineScope
    ) {
        val snapshot = MutableStateFlow(emptyPreferences())
        @Volatile var hydrated: Boolean = false

        init {
            ioScope.launch {
                dataStore.data
                    .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
                    .collect { prefs ->
                        snapshot.update { prefs }
                        hydrated = true
                    }
            }
        }
    }

    private class NotifPrefsPreMigration(private val appCtx: Context) : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean =
            currentData[KEY_NOTIF_PRE_DONE] != true

        override suspend fun migrate(currentData: Preferences): Preferences {
            com.example.utils.NotifPrefs.migrate(appCtx)
            val m = currentData.toMutablePreferences()
            m[KEY_NOTIF_PRE_DONE] = true
            return m.toPreferences()
        }

        override suspend fun cleanUp() {}
    }

    private object FloatCoordsToDoubleMigration : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean =
            currentData.contains(OLD_LAT_FLOAT) || currentData.contains(OLD_LON_FLOAT)

        override suspend fun migrate(currentData: Preferences): Preferences {
            val m = currentData.toMutablePreferences()
            m[OLD_LAT_FLOAT]?.let { f ->
                if (!m.contains(KEY_LATITUDE)) m[KEY_LATITUDE] = f.toDouble()
                m.remove(OLD_LAT_FLOAT)
            }
            m[OLD_LON_FLOAT]?.let { f ->
                if (!m.contains(KEY_LONGITUDE)) m[KEY_LONGITUDE] = f.toDouble()
                m.remove(OLD_LON_FLOAT)
            }
            return m.toPreferences()
        }

        override suspend fun cleanUp() {}
    }

    companion object {
        private const val DATASTORE_NAME = "fajr_datastore"
        private const val LEGACY_PREFS = "fajr_prefs"
        private const val DEFAULT_CITY = "القاهرة"
        private const val DEFAULT_COUNTRY = "مصر"
        private const val DEFAULT_RINGTONE = "الافتراضي"
        private const val DEFAULT_LAT = 30.0444
        private const val DEFAULT_LON = 31.2357

        private val KEY_ALARM_AFTER_MIN = intPreferencesKey("alarm_after_min")
        private val KEY_ALARM_BEFORE_MIN = intPreferencesKey("alarm_before_min")
        private val KEY_ALARM_VOLUME = intPreferencesKey("alarm_volume")
        private val KEY_CALC_METHOD = intPreferencesKey("calculation_method")
        private val KEY_CITY_NAME = stringPreferencesKey("city_name")
        private val KEY_CITY_NAME_AR = stringPreferencesKey("city_name_ar")
        private val KEY_CITY_NAME_EN = stringPreferencesKey("city_name_en")
        private val KEY_CITY_NAME_AR_ORIG = stringPreferencesKey("city_name_ar_orig")
        private val KEY_CITY_NAME_EN_ORIG = stringPreferencesKey("city_name_en_orig")
        private val KEY_COUNTRY_NAME = stringPreferencesKey("country_name")
        private val KEY_LAST_ALARM_DATE = stringPreferencesKey("last_alarm_triggered_date")
        private val KEY_LAST_FAJR_TIME = longPreferencesKey("last_fajr_time")
        private val KEY_LAST_LOC_FIX_MS = longPreferencesKey("last_location_fix_ms")
        private val OLD_LAT_FLOAT = floatPreferencesKey("latitude")
        private val OLD_LON_FLOAT = floatPreferencesKey("longitude")
        private val KEY_LATITUDE = doublePreferencesKey("latitude_deg")
        private val KEY_LONGITUDE = doublePreferencesKey("longitude_deg")
        private val KEY_MAX_DURATION_MIN = intPreferencesKey("max_duration_minutes")
        private val KEY_PLACE_KEY = stringPreferencesKey("place_key")
        private val KEY_RINGTONE_TITLE = stringPreferencesKey("ringtone_title")
        private val KEY_RINGTONE_URI = stringPreferencesKey("ringtone_uri")
        private val KEY_SNOOZE_COUNT = intPreferencesKey("snooze_count")
        private val KEY_SNOOZE_MIN = intPreferencesKey("snooze_minutes")
        private val KEY_USE_CURRENT_LOC = booleanPreferencesKey("use_current_location")
        private val KEY_WIDGET_BAR_COLOR = stringPreferencesKey("widget_bar_color")
        private val KEY_ALARM_ENABLED = booleanPreferencesKey("is_alarm_enabled")
        private val KEY_VIBRATION_ENABLED = booleanPreferencesKey("is_vibration_enabled")
        private val KEY_NOTIF_PRE_DONE = booleanPreferencesKey("_notif_pre_migrated")

        // Explicit allowlist: ONLY FajrPreferences' own keys. Sibling keys in fajr_prefs
        // (asr_juristic, high_lat_rule, adj_*, hijri_offset, opt_*, widget_tap_*, widget_bg_*,
        // widget_oneui_*, alias_*, HijriEvents) must remain in fajr_prefs untouched.
        private val MIGRATED_KEYS = setOf(
            "alarm_after_min",
            "alarm_before_min",
            "alarm_volume",
            "calculation_method",
            "city_name",
            "city_name_ar",
            "city_name_en",
            "city_name_ar_orig",
            "city_name_en_orig",
            "country_name",
            "last_alarm_triggered_date",
            "last_fajr_time",
            "last_location_fix_ms",
            "latitude",
            "longitude",
            "max_duration_minutes",
            "place_key",
            "ringtone_title",
            "ringtone_uri",
            "snooze_count",
            "snooze_minutes",
            "use_current_location",
            "is_alarm_enabled",
            "is_vibration_enabled",
            "alarm_slot_date_before",
            "alarm_slot_date_main",
            "alarm_slot_date_after"
        )

        private val holders = WeakHashMap<Context, StoreHolder>()

        private fun getOrCreateHolder(appCtx: Context): StoreHolder = synchronized(holders) {
            holders[appCtx] ?: run {
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val ds = PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    migrations = listOf(
                        NotifPrefsPreMigration(appCtx),
                        SharedPreferencesMigration(
                            context = appCtx,
                            sharedPreferencesName = LEGACY_PREFS,
                            keysToMigrate = MIGRATED_KEYS
                        ),
                        FloatCoordsToDoubleMigration
                    ),
                    scope = scope,
                    produceFile = { appCtx.preferencesDataStoreFile(DATASTORE_NAME) }
                )
                StoreHolder(ds, scope).also { holders[appCtx] = it }
            }
        }

        /** Warms up DataStore asynchronously so subsequent getters read from the in-memory snapshot. */
        fun preload(context: Context) {
            getOrCreateHolder(context.applicationContext ?: context)
        }
    }
}
