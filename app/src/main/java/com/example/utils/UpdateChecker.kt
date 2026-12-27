package com.example.utils

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Looks for a newer Wathkkir release on GitHub. Built to cost almost nothing:
 *  - nothing runs in the background: no worker, no alarm, no service. A check happens only when the
 *    app is opened, at most once a day, or when the user taps the button;
 *  - no connection is opened until the user has allowed it (onboarding or Settings > Updates);
 *  - one small HTTPS request with an ETag, so "nothing new" is an empty 304 reply;
 *  - short timeouts, one thread, and it ends right after.
 * Only the version number is compared; nothing about the user or the device is sent.
 */
object UpdateChecker {
    private const val PREFS = "update_prefs"
    private const val K_ALLOWED = "internet_allowed"
    private const val K_AUTO = "auto_check"
    private const val K_DAY = "last_check_day"
    private const val K_ETAG = "etag"
    private const val K_LATEST = "latest_version"
    private const val K_URL = "latest_url"
    private const val K_SIZE = "latest_size"
    private const val K_SHA = "latest_sha256"
    private const val API = "https://api.github.com/repos/Star-Dust-0/Wathkkir/releases/latest"
    const val PAGE = "https://github.com/Star-Dust-0/Wathkkir/releases/latest"

    sealed class State {
        object Idle : State()
        object Checking : State()
        object UpToDate : State()
        object Failed : State()
        class Available(val version: String) : State()
    }

    var state: State by mutableStateOf(State.Idle)
        private set
    var allowed: Boolean by mutableStateOf(false)
        private set
    var auto: Boolean by mutableStateOf(true)
        private set

    /** The phone APK of the newest release: where to fetch it and what it must look like (size, sha256). */
    class Asset(val version: String, val url: String, val size: Long, val sha256: String?)

    @Volatile
    var asset: Asset? = null
        private set

    @Volatile private var inFlight = false

    private fun postUi(block: () -> Unit) {
        val looper = try { android.os.Looper.getMainLooper() } catch (_: Throwable) { null }
        if (looper == null || android.os.Looper.myLooper() === looper) block()
        else android.os.Handler(looper).post(block)
    }

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(c: Context) {
        val p = sp(c)
        val isAllowed = p.getBoolean(K_ALLOWED, false)
        val isAuto = p.getBoolean(K_AUTO, true)
        val known = p.getString(K_LATEST, null)
        // With the automatic check off, an old finding is not shown again on its own.
        val foundAvailable = isAllowed && isAuto && known != null && newer(known, currentVersion(c))
        val stored = if (foundAvailable) storedAsset(p, known!!) else null
        if (foundAvailable) asset = stored
        postUi {
            allowed = isAllowed
            auto = isAuto
            if (foundAvailable) state = State.Available(known!!)
        }
        UpdateFlow.init(c)
    }

    private fun storedAsset(p: android.content.SharedPreferences, version: String): Asset? {
        val url = p.getString(K_URL, null) ?: return null
        return Asset(version, url, p.getLong(K_SIZE, 0L), p.getString(K_SHA, null))
    }

    fun setAllowed(c: Context, on: Boolean) { sp(c).edit().putBoolean(K_ALLOWED, on).apply(); postUi { allowed = on } }
    fun setAuto(c: Context, on: Boolean) { sp(c).edit().putBoolean(K_AUTO, on).apply(); postUi { auto = on } }

    fun currentVersion(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"
    } catch (_: Throwable) { "0" }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Called when the app opens. Does nothing unless allowed, switched on, and not yet checked today. */
    fun autoCheck(c: Context) {
        if (!allowed || !auto) return
        if (sp(c).getString(K_DAY, "") == today()) return
        run(c)
    }

    /** The button: always checks (if allowed), whatever the day. */
    fun manualCheck(c: Context) { if (allowed) run(c) }

    private fun run(c: Context) {
        if (inFlight) return
        inFlight = true
        postUi { state = State.Checking }
        val app = c.applicationContext
        thread(name = "update-check", isDaemon = true) {
            var next: State = State.Failed
            var conn: HttpURLConnection? = null
            try {
                val p = sp(app)
                conn = URL(API).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "Wathkkir")
                p.getString(K_ETAG, null)?.let { conn.setRequestProperty("If-None-Match", it) }
                val code = conn.responseCode
                if (code == 304) {
                    val known = p.getString(K_LATEST, null)
                    next = if (known != null && newer(known, currentVersion(app))) State.Available(known) else State.UpToDate
                    if (next is State.Available) asset = storedAsset(p, known!!)
                } else if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val found = phoneAsset(JSONObject(body))
                    if (found != null) {
                        val latest = found.version
                        p.edit().putString(K_LATEST, latest).putString(K_ETAG, conn.getHeaderField("ETag"))
                            .putString(K_URL, found.url).putLong(K_SIZE, found.size).putString(K_SHA, found.sha256).apply()
                        asset = found
                        next = if (newer(latest, currentVersion(app))) State.Available(latest) else State.UpToDate
                    }
                }
                // The day counts only when GitHub answered, so a failed try is retried at the next open.
                if (next !is State.Failed) p.edit().putString(K_DAY, today()).apply()
            } catch (t: Throwable) {
                android.util.Log.w("UpdateChecker", "check failed", t)
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
                inFlight = false
            }
            val finalState = next
            postUi { state = finalState }
        }
    }

    /** Compiled once: these ran a Regex compile on every release asset inspected. */
    private val PHONE_APK_NAME = Regex("^Wathkkir-phone-([0-9]+(?:\\.[0-9]+)*)\\.apk$")
    private val SHA256_HEX = Regex("^[0-9a-f]{64}$")

    /** The release tags are dates, so the version comes from the phone APK's name: Wathkkir-phone-3.7.apk. */
    internal fun phoneVersion(release: JSONObject): String? {
        val assets = release.optJSONArray("assets") ?: return null
        val rx = PHONE_APK_NAME
        for (i in 0 until assets.length()) {
            val m = rx.find(assets.getJSONObject(i).optString("name"))
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    /** The phone APK with its direct download link, size and sha256 (GitHub lists it as "sha256:<hex>"). */
    internal fun phoneAsset(release: JSONObject): Asset? {
        val assets = release.optJSONArray("assets") ?: return null
        val rx = PHONE_APK_NAME
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val m = rx.find(a.optString("name")) ?: continue
            val url = a.optString("browser_download_url")
            if (!safeUrl(url)) continue
            val sha = a.optString("digest").removePrefix("sha256:").lowercase(Locale.ROOT).takeIf { SHA256_HEX.matches(it) }
            return Asset(m.groupValues[1], url, a.optLong("size", 0L), sha)
        }
        return null
    }

    /** Only this repo's official GitHub release download URLs and GitHub asset CDN hosts are allowed. */
    internal fun safeUrl(u: String): Boolean = try {
        val x = URL(u)
        x.protocol == "https" && (
            (x.host == "github.com" && x.path.startsWith("/Star-Dust-0/Wathkkir/releases/download/")) ||
            x.host == "objects.githubusercontent.com" ||
            x.host == "release-assets.githubusercontent.com"
        )
    } catch (_: Throwable) { false }

    internal fun newer(candidate: String, current: String): Boolean {
        val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
