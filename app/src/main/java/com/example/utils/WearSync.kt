package com.example.utils

import android.content.Context
import com.example.fajr.data.FajrPreferences
import com.example.lockwidgets.IqamaMinutes
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable

/** Sends the saved prayer location and watch display options to a paired watch (Data Layer item /wathakker/location). */
object WearSync {
    private const val PREFS = "wear_sync"

    fun is24h(c: Context): Boolean = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("h24", false)
    fun setHour24(c: Context, v: Boolean) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("h24", v).apply()
        push(c)
    }

    /** Time of the last successful hand-off to the Data Layer on this phone; 0 if never. */
    fun lastSyncMillis(c: Context): Long = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("last_sync", 0L)

    fun push(context: Context, onDone: ((Boolean) -> Unit)? = null, force: Boolean = false) {
        try {
            val app = context.applicationContext
            val p = FajrPreferences(app)
            val fp = app.getSharedPreferences("fajr_prefs", Context.MODE_PRIVATE)
            val lat = p.latitude
            val lon = p.longitude
            val city = p.cityName
            val h24 = is24h(app)
            val lang = app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).getString("language", "ar") ?: "ar"
            // 4.0: the per-prayer iqama gap travels with the location item, so the watch counts the
            // same gap the phone shows. An older watch simply ignores the extra key.
            IqamaMinutes.load(app)
            val iqama = (0..5).joinToString(",") { IqamaMinutes.get(it).toString() }
            // 4.1.0 / Watch 2.0.0: sync calculation method, juristic Asr, high-lat rule,
            // per-prayer minute adjustments, and Hijri offset so watch times match the phone.
            val calcMethod = p.calculationMethodId
            val asrJuristic = fp.getInt("asr_juristic", 0)
            val highLatRule = fp.getInt("high_lat_rule", 0)
            val adj = arrayOf("adj_fajr", "adj_shuruq", "adj_dhuhr", "adj_asr", "adj_maghrib", "adj_isha")
                .joinToString(",") { fp.getInt(it, 0).toString() }
            val hijriOff = fp.getInt("hijri_offset", 0)
            val signature = "$lat|$lon|$city|$h24|$lang|$iqama|$calcMethod|$asrJuristic|$highLatRule|$adj|$hijriOff"
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!force && prefs.getString("last_sig", null) == signature) {
                onDone?.invoke(true)
                return
            }
            val req = PutDataMapRequest.create("/wathakker/location")
            req.dataMap.putDouble("lat", lat)
            req.dataMap.putDouble("lon", lon)
            req.dataMap.putString("city", city)
            req.dataMap.putBoolean("h24", h24)
            req.dataMap.putString("lang", lang)
            req.dataMap.putString("iqama", iqama)
            req.dataMap.putInt("calc_method", calcMethod)
            req.dataMap.putInt("asr_juristic", asrJuristic)
            req.dataMap.putInt("high_lat_rule", highLatRule)
            req.dataMap.putString("adj", adj)
            req.dataMap.putInt("hijri_offset", hijriOff)
            req.dataMap.putLong("ts", System.currentTimeMillis())
            Wearable.getDataClient(app).putDataItem(req.asPutDataRequest().setUrgent())
                .addOnSuccessListener {
                    prefs.edit().putLong("last_sync", System.currentTimeMillis()).putString("last_sig", signature).apply()
                    onDone?.invoke(true)
                }
                .addOnFailureListener { onDone?.invoke(false) }
        } catch (_: Throwable) {
            onDone?.invoke(false)
        }
    }

    /** Names of the currently connected watches (empty when none is connected). */
    fun connectedWatches(context: Context, onResult: (List<String>) -> Unit) {
        try {
            Wearable.getNodeClient(context.applicationContext).connectedNodes
                .addOnSuccessListener { nodes -> onResult(nodes.map { it.displayName }) }
                .addOnFailureListener { onResult(emptyList()) }
        } catch (_: Throwable) {
            onResult(emptyList())
        }
    }
}
