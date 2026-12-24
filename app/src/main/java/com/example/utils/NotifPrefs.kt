package com.example.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri

/**
 * 3.3.0: the single source for notification tone and vibration across the whole app
 * (prayer alerts, iqama, azkar reminders, Hijri events). Backed by app_prefs, the same
 * keys the Settings > Notifications rows write. The per-prayer sheet reads and writes
 * these same values.
 */
object NotifPrefs {
    private const val APP = "app_prefs"
    private const val K_TONE = "notification_sound"          // "default" or a uri string
    private const val K_TITLE = "notification_sound_title"
    private const val K_VIB = "vibration_enabled"
    private const val K_VIB_ONLY = "vibration_only"
    private const val K_MIGRATED = "notif_unified_v330"
    private const val K_MODE = "alert_mode"
    private const val K_MODE_MIGRATED = "alert_mode_v370"
    private const val K_REMINDER_CARD = "prayer_reminder_card"

    // 3.7.0 (his call): one notification mode instead of two separate switches.
    const val MODE_SOUND_VIBRATE = 0
    const val MODE_VIBRATE_ONLY = 1
    const val MODE_SILENT = 2

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(APP, Context.MODE_PRIVATE)

    /** Once: carry over the tone/vibration the user had set in the prayer sheet (fajr_prefs),
     *  because those were the values that actually drove prayer alerts. Nothing is lost. */
    @JvmStatic
    fun migrate(c: Context) {
        val s = sp(c)
        if (s.getBoolean(K_MIGRATED, false)) return
        val old = c.applicationContext.getSharedPreferences("fajr_prefs", Context.MODE_PRIVATE)
        val e = s.edit()
        val oldTone = old.getString("ringtone_uri", "") ?: ""
        if (oldTone.isNotEmpty()) {
            e.putString(K_TONE, oldTone)
            e.putString(K_TITLE, old.getString("ringtone_title", "") ?: "")
        }
        if (old.contains("is_vibration_enabled")) e.putBoolean(K_VIB, old.getBoolean("is_vibration_enabled", true))
        e.putBoolean(K_MIGRATED, true).apply()
    }

    /** "" means the system default notification sound. */
    @JvmStatic
    fun tone(c: Context): String { migrate(c); val t = sp(c).getString(K_TONE, "default") ?: "default"; return if (t == "default") "" else t }

    @JvmStatic
    fun toneTitle(c: Context): String? { migrate(c); return sp(c).getString(K_TITLE, null)?.takeIf { it.isNotBlank() } }

    @JvmStatic
    fun setTone(c: Context, uri: String, title: String?) {
        migrate(c)
        sp(c).edit().putString(K_TONE, if (uri.isEmpty()) "default" else uri).putString(K_TITLE, title ?: "").apply()
        refreshChannels(c)
    }

    @JvmStatic
    fun titleFor(c: Context, uri: String): String? = try {
        android.media.RingtoneManager.getRingtone(c, Uri.parse(uri))?.getTitle(c)
    } catch (_: Throwable) { null }

    /** The notification mode: sound + vibration, vibration only, or a silent notification. */
    @JvmStatic
    fun alertMode(c: Context): Int {
        migrate(c)
        migrateMode(c)
        return sp(c).getInt(K_MODE, MODE_SOUND_VIBRATE).coerceIn(MODE_SOUND_VIBRATE, MODE_SILENT)
    }

    @JvmStatic
    fun setAlertMode(c: Context, mode: Int) {
        migrate(c)
        migrateMode(c)
        sp(c).edit().putInt(K_MODE, mode.coerceIn(MODE_SOUND_VIBRATE, MODE_SILENT)).apply()
        refreshChannels(c)
    }

    /** One-time: the two old switches (vibration on/off, vibration only) become one mode, so no
     *  existing install starts behaving differently under the user. */
    @JvmStatic
    fun migrateMode(c: Context) {
        val s = sp(c)
        if (s.getBoolean(K_MODE_MIGRATED, false)) return
        val mode = when {
            s.getBoolean(K_VIB_ONLY, false) -> MODE_VIBRATE_ONLY
            !s.getBoolean(K_VIB, true) -> MODE_SILENT
            else -> MODE_SOUND_VIBRATE
        }
        s.edit().putInt(K_MODE, mode).putBoolean(K_MODE_MIGRATED, true).apply()
    }

    private val _reminderCardRevision = kotlinx.coroutines.flow.MutableStateFlow(0)
    val reminderCardRevision: kotlinx.coroutines.flow.StateFlow<Int> = _reminderCardRevision

    /** 3.7.0 (his call): the prayer-tracker reminder card on the home screen, on by default.
     *  It only shows or hides the card; the notification action keeps marking the prayer
     *  whether it is on or off. */
    @JvmStatic
    fun prayerReminderCard(c: Context): Boolean = sp(c).getBoolean(K_REMINDER_CARD, true)

    @JvmStatic
    fun setPrayerReminderCard(c: Context, on: Boolean) {
        sp(c).edit().putBoolean(K_REMINDER_CARD, on).apply()
        _reminderCardRevision.value = _reminderCardRevision.value + 1
    }

    /** "" when the mode keeps notifications silent. */
    @JvmStatic
    fun effectiveTone(c: Context): String = if (alertMode(c) == MODE_SILENT) "" else tone(c)

    @JvmStatic
    fun vibration(c: Context): Boolean = alertMode(c) != MODE_SILENT

    @JvmStatic
    fun setVibration(c: Context, on: Boolean) {
        val mode = alertMode(c)
        setAlertMode(c, when {
            !on -> MODE_SILENT
            mode == MODE_SILENT -> MODE_SOUND_VIBRATE
            else -> mode
        })
    }

    /** 3.7.0: alerts vibrate and stay silent - no tone at all on the notification channels. */
    @JvmStatic
    fun vibrationOnly(c: Context): Boolean = alertMode(c) == MODE_VIBRATE_ONLY

    @JvmStatic
    fun setVibrationOnly(c: Context, on: Boolean) {
        val mode = alertMode(c)
        setAlertMode(c, when {
            on -> MODE_VIBRATE_ONLY
            mode == MODE_VIBRATE_ONLY -> MODE_SOUND_VIBRATE
            else -> mode
        })
    }

    /** Applies the current values to every notification channel right away. */
    @JvmStatic
    fun refreshChannels(c: Context) {
        try { com.example.alarm.AlarmReceiver.Companion.createNotificationChannel(c.applicationContext) } catch (t: Throwable) { android.util.Log.w("NotifPrefs", "operation failed", t) }
        com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(c.applicationContext)
    }

    /** Android restores a deleted channel's old sound/vibration when a channel with the same id is
     *  created again, so deleting and recreating one id can never change them. The tone/vibration
     *  are therefore part of the channel id: default values keep the original id, any other
     *  combination gets "<base>_s<hash>". Changing a setting means a different id (fresh channel). */
    @JvmStatic
    fun variantId(base: String, tone: String, vib: Boolean, vibOnly: Boolean = false): String =
        if (tone.isEmpty() && vib && !vibOnly) base else {
            val silentMode = vibOnly || (!vib && tone.isEmpty())
            val key = if (silentMode) "$tone|$vib|$vibOnly|v2" else "$tone|$vib|$vibOnly"
            base + "_s" + Integer.toHexString(key.hashCode())
        }

    /** Matches the "_s<hash>" channel variant suffix; compiled once. */
    private val VARIANT_SUFFIX = Regex("^_s[0-9a-f]{1,8}$")

    /** The channel id to post to, for the global tone/vibration. */
    @JvmStatic
    fun channelId(c: Context, base: String): String = variantId(base, effectiveTone(c), vibration(c), vibrationOnly(c))

    /** Deletes every variant of [base] (the plain id and "_s<hash>" ones) except [keep]. */
    @JvmStatic
    fun deleteVariants(nm: NotificationManager?, base: String, keep: String?) {
        if (nm == null || android.os.Build.VERSION.SDK_INT < 26) return
        // 4.2.5: hoisted - this ran a Regex compile for every channel on every refresh.
        val rx = VARIANT_SUFFIX
        for (x in nm.notificationChannels) {
            val id = x.id
            if (id == keep) continue
            if (id == base || (id.startsWith(base) && rx.matches(id.substring(base.length)))) nm.deleteNotificationChannel(id)
        }
    }

    /** Creates the channel with the global tone/vibration; returns the id to post to. */
    @JvmStatic
    fun configureChannel(c: Context, nm: NotificationManager?, ch: NotificationChannel): String =
        configureChannel(c, nm, ch, effectiveTone(c), vibration(c), vibrationOnly(c))

    /** Same, with explicit values (used for a prayer that has its own tone/vibration). */
    @JvmStatic
    fun configureChannel(
        c: Context,
        nm: NotificationManager?,
        ch: NotificationChannel,
        tone: String,
        vib: Boolean,
        vibOnly: Boolean = vibrationOnly(c),
        bypassDnd: Boolean = false,
        pruneOld: Boolean = false
    ): String {
        if (nm == null || android.os.Build.VERSION.SDK_INT < 26) return ""
        val id = variantId(ch.id, tone, vib, vibOnly)
        val created = nm.getNotificationChannel(id) == null
        if (created) {
            val n = NotificationChannel(id, ch.name, ch.importance)
            n.description = ch.description
            n.setShowBadge(ch.canShowBadge())
            // 4.1.0: Vibration-only and silent channels MUST explicitly clear sound with
            // setSound(null, null), otherwise Android assigns DEFAULT_NOTIFICATION_URI.
            val silentMode = vibOnly || (!vib && tone.isEmpty())
            if (silentMode) {
                n.setSound(null, null)
            } else if (tone.isNotEmpty()) {
                n.setSound(
                    Uri.parse(tone),
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build()
                )
            }
            n.enableVibration(vib || vibOnly)
            nm.createNotificationChannel(n)
            android.util.Log.i("NotifPrefs", "created channel $id vib=$vib vibOnly=$vibOnly tone=$tone silent=$silentMode")
        }
        // 4.0.1 (his report): with DND on, the iqama bell never appeared. bypassDnd is one of the
        // channel fields Android still lets us change after creation, so an existing channel is
        // updated in place instead of being left silent behind the filter.
        val existing = nm.getNotificationChannel(id)
        if (existing != null && existing.canBypassDnd() != bypassDnd) {
            if (!bypassDnd || NotificationAccess.granted(c)) {
                try {
                    existing.setBypassDnd(bypassDnd)
                    nm.createNotificationChannel(existing)
                } catch (t: Throwable) {
                    android.util.Log.w("NotifPrefs", "bypassDnd failed for $id", t)
                }
            }
        }
        if (created || pruneOld) deleteVariants(nm, ch.id, id)
        return id
    }
}
