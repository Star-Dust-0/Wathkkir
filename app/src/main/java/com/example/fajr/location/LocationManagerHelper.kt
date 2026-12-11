package com.example.fajr.location

import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale

class LocationManagerHelper(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == 0
        val coarse = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == 0
        return fine || coarse
    }

    fun isGpsEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER))
        } catch (t: Throwable) {
            Log.w("LocationHelper", "provider check failed", t)
            false
        }
    }

    fun getLastKnownLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return try {
            var location: Location? = null
            // The platform fused cache first: it holds the last fix from any source (GPS, Wi-Fi, cell).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.FUSED_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            }
            location
        } catch (t: Throwable) {
            // OEM providers can throw more than SecurityException (IllegalArgumentException for a
            // provider that disappeared, NPE on some builds). Never let the lookup kill the refresh.
            Log.w("LocationHelper", "location lookup failed", t)
            null
        }
    }

    fun getCityNameFromCoordinates(latitude: Double, longitude: Double): String =
        getCityNameFromCoordinates(latitude, longitude, Locale("ar"))

    fun getCityNameFromCoordinates(latitude: Double, longitude: Double, locale: Locale): String {
        val ar = locale.language == "ar"
        val unknown = if (ar) "موقعك الحالي" else "Current location"
        return try {
            val geocoder = Geocoder(context, locale)
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                var city = address.locality
                if (city == null) city = address.subAdminArea
                if (city == null) city = address.adminArea
                val country = address.countryName
                if (!city.isNullOrEmpty() && !country.isNullOrEmpty()) {
                    return if (ar) "$city، $country" else "$city, $country"
                }
                if (country == null) {
                    return city ?: unknown
                }
                country
            } else {
                unknown + " (" + String.format(Locale.US, "%.2f, %.2f", latitude, longitude) + ")"
            }
        } catch (e: Exception) {
            Log.w("LocationHelper", "geocoder failed", e)
            unknown + " (" + String.format(Locale.US, "%.2f, %.2f", latitude, longitude) + ")"
        }
    }

    /** Identity of the geocoded place = EXACTLY the fields the display name is built from
     * (city = locality, else subAdminArea, else adminArea; country as locale-stable ISO code),
     * geocoded in English so the key survives UI-language switches. Null when the geocoder
     * cannot resolve - callers must skip alias save/apply in that case. */
    fun getPlaceKeyFromCoordinates(latitude: Double, longitude: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.ENGLISH)
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            if (addresses.isNullOrEmpty()) {
                null
            } else {
                val address = addresses[0]
                var city = address.locality
                if (city == null) city = address.subAdminArea
                if (city == null) city = address.adminArea
                val country = address.countryCode
                if (country == null && city == null) null else buildPlaceKey(country, city)
            }
        } catch (e: Exception) {
            Log.w("LocationHelper", "geocoder place key failed", e)
            null
        }
    }

    /**
     * The location the prayer calculation should use: the last-known fix when it passes
     * [LocationPolicy], otherwise a fresh fix from every provider that can deliver one (bounded by
     * [FIX_TIMEOUT_MS]) that must pass the same policy.
     *
     * When no fresh fix arrives, the best last-known fix is returned instead of null: an old fix
     * from the same place beats keeping coordinates for a city the user left. Null now means the
     * phone really has no location at all, which callers show to the user.
     */
    suspend fun getFreshLocation(): Location? {
        if (!hasLocationPermission()) {
            Log.w("LocationHelper", "no location permission")
            return null
        }
        val last = getLastKnownLocation()
        if (last != null && LocationPolicy.isAcceptable(ageMs(last), last.hasAccuracy(), last.accuracy)) {
            Log.i("LocationHelper", "last-known fix accepted: age=${ageMs(last)}ms acc=${accuracy(last)} provider=${last.provider}")
            return last
        }
        Log.i("LocationHelper", "no acceptable cached fix (${last?.let { "age=${ageMs(it)}ms acc=${accuracy(it)} provider=${it.provider}" } ?: "none"}); asking for a fresh one")
        val fresh = requestFix()
        if (fresh != null && LocationPolicy.isAcceptable(ageMs(fresh), fresh.hasAccuracy(), fresh.accuracy)) {
            Log.i("LocationHelper", "fresh fix accepted: age=${ageMs(fresh)}ms acc=${accuracy(fresh)} provider=${fresh.provider}")
            return fresh
        }
        val fallback = fresh ?: last ?: getLastKnownLocation()
        if (fallback == null) {
            Log.w("LocationHelper", "no fix at all - nothing to fall back to")
        } else {
            Log.w("LocationHelper", "no acceptable fresh fix; falling back to age=${ageMs(fallback)}ms acc=${accuracy(fallback)} provider=${fallback.provider}")
        }
        return fallback
    }

    private fun accuracy(loc: Location): String = if (loc.hasAccuracy()) "%.0fm".format(Locale.US, loc.accuracy) else "unknown"

    private fun ageMs(loc: Location): Long = (System.currentTimeMillis() - loc.time).coerceAtLeast(0L)

    /** Every provider that can deliver a fix right now, best first. The platform fused provider
     *  (API 31+) fuses GPS, Wi-Fi and cell, so it lands indoors where GPS alone never does; GPS
     *  needs the fine permission, NETWORK also works with the coarse permission. */
    private fun fixProviders(lm: LocationManager): List<String> {
        val fine = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == 0
        val out = ArrayList<String>(3)
        fun add(p: String) {
            try {
                if (lm.isProviderEnabled(p) && !out.contains(p)) out.add(p)
            } catch (t: Throwable) {
                Log.w("LocationHelper", "provider $p unavailable", t)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        if (fine) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        return out
    }

    /**
     * A fresh fix from every enabled provider at once - the first one that arrives wins - with a
     * hard timeout. Continuous updates rather than the deprecated single-shot request, which only
     * reports fixes received after the call and so could wait forever on a cold or indoor start.
     */
    private suspend fun requestFix(): Location? = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            Log.w("LocationHelper", "no LocationManager")
            cont.resumeWith(Result.success(null)); return@suspendCancellableCoroutine
        }
        val providers = fixProviders(lm)
        if (providers.isEmpty()) {
            Log.w("LocationHelper", "no enabled provider (gps/network/fused all off or unavailable)")
            cont.resumeWith(Result.success(null)); return@suspendCancellableCoroutine
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        var listener: android.location.LocationListener? = null
        var bestFallback: Location? = null
        fun finish(loc: Location?) {
            if (!done.compareAndSet(false, true)) return
            handler.removeCallbacksAndMessages(null) // local Handler: only this fix's timeout
            listener?.let { l -> try { lm.removeUpdates(l) } catch (t: Throwable) { Log.w("LocationHelper", "removeUpdates failed", t) } }
            if (cont.isActive) cont.resumeWith(Result.success(loc))
        }
        val active: android.location.LocationListener = object : android.location.LocationListener {
            override fun onLocationChanged(location: Location) {
                Log.i("LocationHelper", "fix received from ${location.provider} acc=${accuracy(location)}")
                if (LocationPolicy.isAcceptable(ageMs(location), location.hasAccuracy(), location.accuracy)) {
                    finish(location)
                } else {
                    val prev = bestFallback
                    if (prev == null || (location.hasAccuracy() && (!prev.hasAccuracy() || location.accuracy < prev.accuracy))) {
                        bestFallback = location
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        listener = active
        var registeredCount = 0
        for (p in providers) {
            try {
                lm.requestLocationUpdates(p, 0L, 0f, active, android.os.Looper.getMainLooper())
                registeredCount++
                Log.i("LocationHelper", "listening for a fix from $p")
            } catch (e: SecurityException) {
                Log.w("LocationHelper", "location denied for $p", e)
            } catch (t: Throwable) {
                Log.w("LocationHelper", "location request failed for $p", t)
            }
        }
        if (registeredCount == 0) {
            Log.w("LocationHelper", "no provider registered successfully; aborting immediately")
            finish(null)
            return@suspendCancellableCoroutine
        }
        handler.postDelayed({
            Log.w("LocationHelper", "fix timed out after ${FIX_TIMEOUT_MS}ms; providers=$providers")
            finish(bestFallback)
        }, FIX_TIMEOUT_MS)
        cont.invokeOnCancellation { finish(null) }
    }

    companion object {
        /** Longest a fresh-fix request may take before it falls back to the best cached fix. */
        const val FIX_TIMEOUT_MS = 45_000L
        /** Production identity seam: same field selection and normalization as the display name. */
        @JvmStatic
        fun buildPlaceKey(countryCode: String?, cityField: String?): String =
            "g|" + normPlacePart(countryCode) + "|" + normPlacePart(cityField)

        private fun normPlacePart(s: String?): String =
            s?.trim()?.lowercase(Locale.US)?.replace(Regex("\\s+"), " ") ?: ""
    }
}
