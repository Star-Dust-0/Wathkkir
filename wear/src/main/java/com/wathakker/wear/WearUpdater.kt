package com.wathakker.wear

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.concurrent.thread

/**
 * 2.1.4: the watch finds a newer Wathkkir release on GitHub and installs it from inside the app.
 *
 * Built like the phone's UpdateChecker + UpdateFlow: nothing runs in the background (no worker, no
 * alarm, no service), a check happens only when the user taps the row in Settings > About this app,
 * one small HTTPS request with an ETag, short timeouts, then the thread ends. The APK is matched by
 * name, its sha256 is compared with the digest GitHub publishes and with the installed app's signing
 * certificate, and the file is handed to the system installer through a FileProvider.
 */
object WearUpdater {
    private const val PREFS = "wear_update_prefs"
    private const val K_ETAG = "etag"
    private const val K_LATEST = "latest_version"
    private const val K_URL = "latest_url"
    private const val K_SIZE = "latest_size"
    private const val K_SHA = "latest_sha256"
    private const val API = "https://api.github.com/repos/Star-Dust-0/Wathkkir/releases/latest"
    private const val APK_MIME = "application/vnd.android.package-archive"

    sealed class State {
        object Idle : State()
        object Checking : State()
        object UpToDate : State()
        object Failed : State()
        class Available(val version: String) : State()
        class Downloading(val percent: Int) : State()
        class Ready(val version: String) : State()
    }

    var state: State by mutableStateOf(State.Idle)
        private set

    private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private fun postState(next: State) {
        val mainLooper = try { android.os.Looper.getMainLooper() } catch (_: Throwable) { null }
        if (mainLooper == null || android.os.Looper.myLooper() == mainLooper) {
            state = next
        } else {
            mainHandler.post { state = next }
        }
    }

    /** The watch APK of the newest release: where to fetch it and what it must look like. */
    internal class Asset(val version: String, val url: String, val size: Long, val sha256: String?)

    private var asset: Asset? = null

    @Volatile private var inFlight = false
    @Volatile private var running = false
    @Volatile private var current: HttpURLConnection? = null

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    internal fun currentVersion(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"
    } catch (_: Throwable) { "0" }

    private fun storedAsset(p: android.content.SharedPreferences, version: String): Asset? {
        if (version.isBlank()) return null
        val url = p.getString(K_URL, null) ?: return null
        return Asset(version, url, p.getLong(K_SIZE, 0L), p.getString(K_SHA, null))
    }

    /** The Settings row: asks GitHub for the newest release and compares its watch version with the installed one. */
    fun check(c: Context) {
        if (inFlight || running) return
        inFlight = true
        postState(State.Checking)
        val app = c.applicationContext
        thread(name = "wear-update-check", isDaemon = true) {
            var next: State = State.Failed
            var conn: HttpURLConnection? = null
            try {
                val p = sp(app)
                conn = URL(API).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "Wathkkir")
                p.getString(K_ETAG, null)?.let { conn.setRequestProperty("If-None-Match", it) }
                when (conn.responseCode) {
                    304 -> {
                        // Nothing changed on GitHub: reuse what the last full answer stored.
                        val known = p.getString(K_LATEST, null)
                        asset = storedAsset(p, known ?: "")
                        next = if (known != null && newer(known, currentVersion(app))) State.Available(known) else State.UpToDate
                    }
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val found = watchAsset(JSONObject(body))
                        if (found != null) {
                            p.edit().putString(K_ETAG, conn.getHeaderField("ETag"))
                                .putString(K_LATEST, found.version)
                                .putString(K_URL, found.url)
                                .putLong(K_SIZE, found.size)
                                .putString(K_SHA, found.sha256)
                                .apply()
                            asset = found
                            next = if (newer(found.version, currentVersion(app))) State.Available(found.version) else State.UpToDate
                        }
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.w("WearUpdater", "check failed", t)
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
            postState(next)
            inFlight = false
        }
    }

    /** The same row once a version is known: downloads it, checks it, then opens the system installer. */
    fun downloadAndInstall(c: Context) {
        val app = c.applicationContext
        val s = state
        if (s is State.Ready) { install(app, fileFor(app, s.version)); return }
        val a = asset ?: return
        if (running || inFlight) return
        if (a.sha256.isNullOrBlank()) {
            // Without a digest there is nothing to verify the download against, so it is not offered.
            android.util.Log.w("WearUpdater", "refusing update without sha256 digest")
            postState(State.Failed)
            return
        }
        running = true
        postState(State.Downloading(0))
        thread(name = "wear-update-download", isDaemon = true) {
            val part = File(dir(app), "Wathkkir-watch-${a.version}.apk.part")
            val out = fileFor(app, a.version)
            var conn: HttpURLConnection? = null
            try {
                cleanOld(app, keep = a.version)
                val needed = if (a.size > 0) a.size + 10L * 1024 * 1024 else 50L * 1024 * 1024
                if (dir(app).usableSpace < needed) throw IllegalStateException("insufficient storage")
                conn = URL(a.url).openConnection() as HttpURLConnection
                current = conn
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.setRequestProperty("User-Agent", "Wathkkir")
                if (conn.responseCode != 200) throw IllegalStateException("http " + conn.responseCode)
                val total = if (a.size > 0) a.size else conn.contentLengthLong
                val md = MessageDigest.getInstance("SHA-256")
                var done = 0L
                var lastPct = -1
                conn.inputStream.use { ins ->
                    part.outputStream().use { os ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            os.write(buf, 0, n); md.update(buf, 0, n); done += n
                            val pct = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                            if (pct != lastPct) { lastPct = pct; postState(State.Downloading(pct)) }
                        }
                    }
                }
                if (a.size > 0 && done != a.size) throw IllegalStateException("size $done != ${a.size}")
                val sha = md.digest().joinToString("") { "%02x".format(it) }
                if (sha != a.sha256) throw IllegalStateException("sha256 mismatch")
                if (!verifyApkSignature(app, part)) throw SecurityException("APK signature mismatch")
                if (out.exists()) out.delete()
                if (!part.renameTo(out)) throw IllegalStateException("could not store the file")
                postState(State.Ready(a.version))
                install(app, out)
            } catch (t: Throwable) {
                part.delete()
                android.util.Log.w("WearUpdater", "download failed", t)
                postState(State.Failed)
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
                current = null
                running = false
            }
        }
    }

    private fun dir(c: Context) = File(c.applicationContext.cacheDir, "updates").apply { mkdirs() }

    internal fun fileFor(c: Context, version: String) = File(dir(c), "Wathkkir-watch-$version.apk")

    /** Drops APKs of versions that are not newer than the installed app, and this version's leftovers. */
    private fun cleanOld(c: Context, keep: String) {
        try {
            val cur = currentVersion(c)
            dir(c).listFiles()?.forEach { f ->
                val v = Regex("^Wathkkir-watch-(.+)\\.apk(\\.part)?$").find(f.name)?.groupValues?.get(1)
                if (v == null || (v != keep && !newer(v, cur))) f.delete()
            }
        } catch (t: Throwable) {
            android.util.Log.w("WearUpdater", "cleanup failed", t)
        }
    }

    /** "Install unknown apps" is off by default: the row shows that and sends the user to the switch. */
    fun canInstall(c: Context): Boolean = try {
        c.applicationContext.packageManager.canRequestPackageInstalls()
    } catch (_: Throwable) { false }

    fun openUnknownSources(c: Context) {
        val app = c.applicationContext
        val pkg = Uri.parse("package:" + app.packageName)
        try {
            app.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            try {
                app.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {}
        }
    }

    private fun install(c: Context, apk: File) {
        val app = c.applicationContext
        if (!canInstall(app)) { openUnknownSources(app); return }
        try {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".updates", apk)
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
        } catch (t: Throwable) {
            android.util.Log.w("WearUpdater", "install intent failed", t)
        }
    }

    private fun signerDigests(info: android.content.pm.PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        // minSdk is 30, so the signing-info API is always there.
        val s = info.signingInfo ?: return emptySet()
        val sigs = if (s.hasMultipleSigners()) s.apkContentsSigners else (s.signingCertificateHistory ?: s.apkContentsSigners)
        val md = MessageDigest.getInstance("SHA-256")
        return sigs.map { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /** The download must be signed by the same key as the installed watch app, or the installer would reject it anyway. */
    private fun verifyApkSignature(context: Context, apk: File): Boolean {
        return try {
            val pm = context.packageManager
            val flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            val archiveInfo = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return false
            if (archiveInfo.packageName != context.packageName) return false
            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            val archiveSigners = signerDigests(archiveInfo)
            val installedSigners = signerDigests(installedInfo)
            archiveSigners.isNotEmpty() && installedSigners.isNotEmpty() && archiveSigners.intersect(installedSigners).isNotEmpty()
        } catch (t: Throwable) {
            android.util.Log.w("WearUpdater", "signature verification failed", t)
            false
        }
    }

    /** Compiled once: a Regex compile per asset inspected was wasted work on the phone. */
    private val WATCH_APK_NAME = Regex("^Wathkkir-watch-([0-9]+(?:\\.[0-9]+)*)\\.apk$")
    private val SHA256_HEX = Regex("^[0-9a-f]{64}$")

    /** The release tags are dates, so the version comes from the watch APK's own name. */
    internal fun watchAsset(release: JSONObject): Asset? {
        val assets = release.optJSONArray("assets") ?: return null
        val rx = WATCH_APK_NAME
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

    /** Only this repo's own GitHub release download URLs and GitHub's asset CDN hosts are allowed. */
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
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
