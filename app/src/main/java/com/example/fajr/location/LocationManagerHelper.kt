package com.example.fajr.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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
        val fineGranted = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return try {
            var location: Location? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.FUSED_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }
            if (location == null && lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                location = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            }
            location
        } catch (se: SecurityException) {
            Log.w("LocationHelper", "location permission rejected", se)
            null
        } catch (t: Throwable) {
            Log.w("LocationHelper", "location lookup failed", t)
            null
        }
    }

    private fun lookupAddresses(geocoder: Geocoder, latitude: Double, longitude: Double): List<Address>? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val result = AtomicReference<List<Address>?>(null)
            val latch = CountDownLatch(1)
            geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    result.set(addresses)
                    latch.countDown()
                }
                override fun onError(errorMessage: String?) {
                    Log.w("LocationHelper", "geocoder async error: $errorMessage")
                    latch.countDown()
                }
            })
            try {
                latch.await(5, TimeUnit.SECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            result.get()
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1)
        }
    }

    fun getCityNameFromCoordinates(latitude: Double, longitude: Double): String =
        getCityNameFromCoordinates(latitude, longitude, Locale("ar"))

    fun getCityNameFromCoordinates(latitude: Double, longitude: Double, locale: Locale): String {
        val ar = locale.language == "ar"
        val unknown = if (ar) "موقعك الحالي" else "Current location"
        return try {
            val geocoder = Geocoder(context, locale)
            val addresses = lookupAddresses(geocoder, latitude, longitude)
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

    /**
     * 4.2.5: the caller used to geocode the same fix three times (Arabic name, English name, place
     * key). One English pass now yields both the display name and the alias key.
     */
    fun resolveEnglishPlace(latitude: Double, longitude: Double): Pair<String, String?> {
        val unknown = "Current location"
        return try {
            val geocoder = Geocoder(context, Locale.ENGLISH)
            val addresses = lookupAddresses(geocoder, latitude, longitude)
            if (addresses.isNullOrEmpty()) {
                (unknown + " (" + String.format(Locale.US, "%.2f, %.2f", latitude, longitude) + ")") to null
            } else {
                val address = addresses[0]
                val city = address.locality ?: address.subAdminArea ?: address.adminArea
                val country = address.countryName
                val display = when {
                    !city.isNullOrEmpty() && !country.isNullOrEmpty() -> "$city, $country"
                    country != null -> city ?: country
                    else -> city ?: unknown
                }
                val key = if (address.countryCode == null && city == null) null else buildPlaceKey(address.countryCode, city)
                display to key
            }
        } catch (e: Exception) {
            Log.w("LocationHelper", "geocoder place+name failed", e)
            (unknown + " (" + String.format(Locale.US, "%.2f, %.2f", latitude, longitude) + ")") to null
        }
    }

    fun getPlaceKeyFromCoordinates(latitude: Double, longitude: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.ENGLISH)
            val addresses = lookupAddresses(geocoder, latitude, longitude)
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

    /** Ordered FUSED (API 31+) -> NETWORK -> GPS so indoor/prayer fixes land fast without parallel GPS drain. */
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
        add(LocationManager.NETWORK_PROVIDER)
        if (fine) add(LocationManager.GPS_PROVIDER)
        return out
    }

    private suspend fun requestFix(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            Log.w("LocationHelper", "no LocationManager")
            return null
        }
        val providers = fixProviders(lm)
        if (providers.isEmpty()) {
            Log.w("LocationHelper", "no enabled provider")
            return null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var bestFallback: Location? = null
            val deadline = android.os.SystemClock.elapsedRealtime() + FIX_TIMEOUT_MS
            for (provider in providers) {
                val remaining = deadline - android.os.SystemClock.elapsedRealtime()
                if (remaining <= 0L) break
                val providerBudget = when (provider) {
                    LocationManager.FUSED_PROVIDER -> 5_000L
                    LocationManager.NETWORK_PROVIDER -> 4_000L
                    else -> 6_000L
                }.coerceAtMost(remaining)
                val loc = requestCurrentLocationApi30(lm, provider, providerBudget)
                if (loc != null) {
                    if (LocationPolicy.isAcceptable(ageMs(loc), loc.hasAccuracy(), loc.accuracy)) {
                        return loc
                    }
                    val prev = bestFallback
                    if (prev == null || (loc.hasAccuracy() && (!prev.hasAccuracy() || loc.accuracy < prev.accuracy))) {
                        bestFallback = loc
                    }
                }
            }
            return bestFallback
        }
        return requestFixLegacy(lm, providers, android.os.SystemClock.elapsedRealtime() + FIX_TIMEOUT_MS)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private suspend fun requestCurrentLocationApi30(lm: LocationManager, provider: String, timeoutMs: Long): Location? =
        suspendCancellableCoroutine { cont ->
            val cancel = CancellationSignal()
            val handler = mainHandler
            val done = AtomicBoolean(false)
            var timeoutRunnable: Runnable? = null
            fun finish(loc: Location?) {
                if (!done.compareAndSet(false, true)) return
                timeoutRunnable?.let { handler.removeCallbacks(it) }
                if (cont.isActive) cont.resumeWith(Result.success(loc))
            }
            try {
                lm.getCurrentLocation(
                    provider,
                    cancel,
                    ContextCompat.getMainExecutor(context)
                ) { location -> finish(location) }
                val timeout = Runnable {
                    cancel.cancel()
                    finish(null)
                }
                timeoutRunnable = timeout
                handler.postDelayed(timeout, timeoutMs)
                cont.invokeOnCancellation {
                    timeoutRunnable?.let { handler.removeCallbacks(it) }
                    cancel.cancel()
                }
            } catch (e: SecurityException) {
                Log.w("LocationHelper", "location denied for $provider", e)
                finish(null)
            } catch (t: Throwable) {
                Log.w("LocationHelper", "getCurrentLocation failed for $provider", t)
                finish(null)
            }
        }

    private suspend fun requestFixLegacy(lm: LocationManager, providers: List<String>, deadlineElapsedMs: Long): Location? =
        suspendCancellableCoroutine { cont ->
            val handler = mainHandler
            val done = AtomicBoolean(false)
            var listener: android.location.LocationListener? = null
            var bestFallback: Location? = null
            var timeoutRunnable: Runnable? = null
            fun finish(loc: Location?) {
                if (!done.compareAndSet(false, true)) return
                timeoutRunnable?.let { handler.removeCallbacks(it) }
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
                    lm.requestLocationUpdates(p, 2000L, 0f, active, android.os.Looper.getMainLooper())
                    registeredCount++
                    Log.i("LocationHelper", "listening for a fix from $p")
                } catch (e: SecurityException) {
                    Log.w("LocationHelper", "location denied for $p", e)
                } catch (t: Throwable) {
                    Log.w("LocationHelper", "location request failed for $p", t)
                }
            }
            if (registeredCount == 0) {
                finish(null)
                return@suspendCancellableCoroutine
            }
            val remaining = (deadlineElapsedMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            val timeout = Runnable {
                Log.w("LocationHelper", "fix timed out after ${FIX_TIMEOUT_MS}ms total; providers=$providers")
                finish(bestFallback)
            }
            timeoutRunnable = timeout
            handler.postDelayed(timeout, remaining)
            cont.invokeOnCancellation { finish(null) }
        }

    companion object {
        /** 4.2.5: one main-looper handler for every fix request instead of a new Handler each time. */
        private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

        /** Longest a fresh-fix request may take before it falls back to the best cached fix. */
        const val FIX_TIMEOUT_MS = 15_000L

        @JvmStatic
        fun buildPlaceKey(countryCode: String?, cityField: String?): String =
            "g|" + normPlacePart(countryCode) + "|" + normPlacePart(cityField)

        private fun normPlacePart(s: String?): String =
            s?.trim()?.lowercase(Locale.US)?.replace(Regex("\\s+"), " ") ?: ""
    }
}
