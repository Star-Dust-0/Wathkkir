package com.wathakker.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

object LocationSync {
    fun save(
        c: Context,
        lat: Double,
        lon: Double,
        city: String?,
        h24: Boolean = false,
        lang: String? = null,
        iqama: String? = null,
        calcMethod: Int? = null,
        asrJuristic: Int? = null,
        highLatRule: Int? = null,
        adj: String? = null,
        hijriOffset: Int? = null
    ) {
        val sp = c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
        val latBits = java.lang.Double.doubleToLongBits(lat)
        val lonBits = java.lang.Double.doubleToLongBits(lon)
        val newCity = city ?: ""
        val changed =
            !sp.contains("lat") || sp.getLong("lat", 0L) != latBits ||
            !sp.contains("lon") || sp.getLong("lon", 0L) != lonBits ||
            sp.getString("city", "") != newCity ||
            sp.getBoolean("h24", false) != h24 ||
            (lang != null && sp.getString("phone_lang", null) != lang) ||
            (!iqama.isNullOrBlank() && sp.getString(IqamaSync.KEY, null) != iqama) ||
            (calcMethod != null && (!sp.contains("calc_method") || sp.getInt("calc_method", -1) != calcMethod)) ||
            (asrJuristic != null && (!sp.contains("asr_juristic") || sp.getInt("asr_juristic", -1) != asrJuristic)) ||
            (highLatRule != null && (!sp.contains("high_lat_rule") || sp.getInt("high_lat_rule", -1) != highLatRule)) ||
            (adj != null && sp.getString("adj", null) != adj) ||
            (hijriOffset != null && (!sp.contains("hijri_offset") || sp.getInt("hijri_offset", Int.MIN_VALUE) != hijriOffset))
        if (!changed) return
        val ed = sp.edit()
            .putLong("lat", latBits)
            .putLong("lon", lonBits)
            .putString("city", newCity)
            .putBoolean("h24", h24)
        if (lang != null) ed.putString("phone_lang", lang)
        if (!iqama.isNullOrBlank()) ed.putString(IqamaSync.KEY, iqama)
        if (calcMethod != null) ed.putInt("calc_method", calcMethod)
        if (asrJuristic != null) ed.putInt("asr_juristic", asrJuristic)
        if (highLatRule != null) ed.putInt("high_lat_rule", highLatRule)
        if (adj != null) ed.putString("adj", adj)
        if (hijriOffset != null) ed.putInt("hijri_offset", hijriOffset)
        ed.apply()
        if (lang != null) Loc.refresh(c)
        bumpWearPrefsTick()
        try { Adhan.schedule(c) } catch (_: Throwable) {}
        try { requestAllComplications(c) } catch (_: Throwable) {}
        try { PrayerComplicationService.scheduleNextBoundary(c, force = true) } catch (_: Throwable) {}
        try { androidx.wear.tiles.TileService.getUpdater(c).requestUpdate(PrayerTileService::class.java) } catch (_: Throwable) {}
    }

    internal fun saveFromMap(c: Context, m: com.google.android.gms.wearable.DataMap) {
        if (!m.containsKey("lat") || !m.containsKey("lon")) return
        val lat = m.getDouble("lat")
        val lon = m.getDouble("lon")
        if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return
        save(
            c = c,
            lat = lat,
            lon = lon,
            city = m.getString("city"),
            h24 = m.getBoolean("h24", false),
            lang = m.getString("lang"),
            iqama = m.getString("iqama"),
            calcMethod = if (m.containsKey("calc_method")) m.getInt("calc_method") else null,
            asrJuristic = if (m.containsKey("asr_juristic")) m.getInt("asr_juristic") else null,
            highLatRule = if (m.containsKey("high_lat_rule")) m.getInt("high_lat_rule") else null,
            adj = if (m.containsKey("adj")) m.getString("adj") else null,
            hijriOffset = if (m.containsKey("hijri_offset")) m.getInt("hijri_offset") else null
        )
    }

    /** Reads the newest item the phone sent (also works if the phone synced while the watch app was closed). */
    fun refresh(c: Context) {
        try {
            Wearable.getDataClient(c).getDataItems(Uri.parse("wear://*/wathakker/location")).addOnSuccessListener { items ->
                try {
                    var newestMap: com.google.android.gms.wearable.DataMap? = null
                    var newestTs = Long.MIN_VALUE
                    for (item in items) {
                        if (item.uri.path == "/wathakker/location") {
                            val map = DataMapItem.fromDataItem(item).dataMap
                            val ts = map.getLong("ts", 0L)
                            if (newestMap == null || ts >= newestTs) {
                                newestMap = map
                                newestTs = ts
                            }
                        }
                    }
                    if (newestMap != null) saveFromMap(c, newestMap)
                } finally { items.release() }
            }
        } catch (_: Throwable) {}
    }
}

class LocationListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (e in events) {
            if (e.type == DataEvent.TYPE_CHANGED && e.dataItem.uri.path == "/wathakker/location") {
                LocationSync.saveFromMap(this, DataMapItem.fromDataItem(e.dataItem).dataMap)
            }
        }
    }
}
