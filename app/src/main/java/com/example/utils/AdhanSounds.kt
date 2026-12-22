package com.example.utils

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * 3.7.0: the adhan recordings the app plays with the prayer alert.
 *
 * The owner asked for a list of adhans (مكي، مدني، مصري، قدس، راشد العفاسي، القطامي) with the
 * Madinah one as the default, a custom "add your own" option, and a "تكبير فقط" variant
 * beside every entry (only the الله أكبر part of that same recording).
 *
 * Every entry names the raw resource it expects (`adhan_masri`, `adhan_masri_takbir`, ...).
 * Nothing is bundled yet because recorded adhans carry rights; the owner is supplying the
 * files. Until a file exists [uriFor] returns null for that entry, the settings screen marks
 * it as not bundled yet, and the prayer channel keeps the app's normal notification tone -
 * so dropping the files into app/src/main/res/raw turns the feature on with no code change.
 */
object AdhanSounds {
    // Optional recordings are supplied separately; cache each resource-name lookup once.
    private val rawIdCache = ConcurrentHashMap<String, Int>()
    private const val PREFS = "adhan_prefs"
    private const val K_SELECTED = "selected"
    private const val K_CUSTOM_URI = "custom_uri"
    private const val K_CUSTOM_TITLE = "custom_title"
    private const val K_TAKBIR = "takbir_"

    const val CUSTOM = "custom"
    const val DEFAULT = "madani"

    /** [full] is the whole adhan; [takbir] is its الله أكبر only part. */
    data class Entry(val id: String, val full: String, val takbir: String)

    val entries: List<Entry> = listOf(
        Entry("makki", "adhan_makki", "adhan_makki_takbir"),
        Entry("madani", "adhan_madani", "adhan_madani_takbir"),
        Entry("masri", "adhan_masri", "adhan_masri_takbir"),
        Entry("qudsi", "adhan_qudsi", "adhan_qudsi_takbir"),
        Entry("alafasy", "adhan_alafasy", "adhan_alafasy_takbir"),
        Entry("qatami", "adhan_qatami", "adhan_qatami_takbir")
    )

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun selected(c: Context): String = sp(c).getString(K_SELECTED, DEFAULT) ?: DEFAULT

    fun setSelected(c: Context, id: String) {
        sp(c).edit().putString(K_SELECTED, id).apply()
        com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(c.applicationContext)
    }

    /** true = play only the تكبير part of this recording. */
    fun takbirOnly(c: Context, id: String): Boolean = sp(c).getBoolean(K_TAKBIR + id, false)

    fun setTakbirOnly(c: Context, id: String, on: Boolean) {
        sp(c).edit().putBoolean(K_TAKBIR + id, on).apply()
        com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(c.applicationContext)
    }

    fun customUri(c: Context): String = sp(c).getString(K_CUSTOM_URI, "") ?: ""

    fun customTitle(c: Context): String? = sp(c).getString(K_CUSTOM_TITLE, "")?.takeIf { it.isNotBlank() }

    fun hasCustom(c: Context): Boolean = customUri(c).isNotBlank()

    fun setCustom(c: Context, uri: String, title: String?) {
        sp(c).edit().putString(K_CUSTOM_URI, uri).putString(K_CUSTOM_TITLE, title ?: "").apply()
        setSelected(c, CUSTOM)
    }

    /** android.resource:// uri for a bundled recording, or null when it is not in this build. */
    fun resourceUri(c: Context, rawName: String): String? {
        val key = c.packageName + ":" + rawName
        val id = rawIdCache.getOrPut(key) {
            c.resources.getIdentifier(rawName, "raw", c.packageName)
        }
        return if (id != 0) "android.resource://" + c.packageName + "/" + id else null
    }

    /** The uri to play for [id], or null when that recording is not available yet. */
    fun uriFor(c: Context, id: String): String? = when (id) {
        CUSTOM -> customUri(c).takeIf { it.isNotBlank() }
        else -> {
            val e = entries.firstOrNull { it.id == id }
            if (e == null) null
            else (if (takbirOnly(c, id)) resourceUri(c, e.takbir) else null) ?: resourceUri(c, e.full)
        }
    }

    fun isBundled(c: Context, id: String): Boolean = uriFor(c, id) != null

    /** The tone for the adhan notification channel; "" keeps the app's own notification tone. */
    fun toneFor(c: Context): String = uriFor(c, selected(c)) ?: ""

    fun label(c: Context, id: String): String = when (id) {
        CUSTOM -> customTitle(c) ?: com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanCustomTitle)
        "makki" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanMakki)
        "madani" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanMadani)
        "masri" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanMasri)
        "qudsi" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanQudsi)
        "alafasy" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanAlafasy)
        "qatami" -> com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.AdhanQatami)
        else -> id
    }
}
