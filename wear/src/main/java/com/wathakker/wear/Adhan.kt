package com.wathakker.wear
import androidx.compose.ui.unit.dp

import android.app.AlarmManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay

/** One alert at the exact adhan time for the five prayers (no sunrise). One on/off switch in Settings. */
object Adhan {
    const val SHOW_SECONDS = 5
    // 2.1.4: a notification channel cannot be changed after it is created, so each sound/vibration
    // pair gets its own channel; the single 1.x channel is removed when the new ones are created.
    const val CH_SOUND_VIBRATE = "adhan_v2_sv"
    const val CH_SOUND = "adhan_v2_s"
    const val CH_VIBRATE = "adhan_v2_v"
    const val CH_SILENT = "adhan_v2_silent"
    private const val LEGACY_CHANNEL = "adhan_v1"
    private val VIBRATION = longArrayOf(0, 400, 200, 400)

    private fun prefs(c: Context) = c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)

    fun enabled(c: Context) = prefs(c).getBoolean("adhan", true)
    fun setEnabled(c: Context, v: Boolean) { prefs(c).edit().putBoolean("adhan", v).apply(); schedule(c) }
    /** Alert style: true = full-screen (current behavior, default), false = plain notification. */
    fun fullScreen(c: Context) = prefs(c).getBoolean("adhan_fullscreen", true)
    fun setFullScreen(c: Context, v: Boolean) { prefs(c).edit().putBoolean("adhan_fullscreen", v).apply() }

    /** 2.1.4: sound and vibration inside the alert, both on by default. */
    fun soundEnabled(c: Context) = prefs(c).getBoolean("adhan_sound", true)
    fun setSoundEnabled(c: Context, v: Boolean) { prefs(c).edit().putBoolean("adhan_sound", v).apply() }
    fun vibrateEnabled(c: Context) = prefs(c).getBoolean("adhan_vibrate", true)
    fun setVibrateEnabled(c: Context, v: Boolean) { prefs(c).edit().putBoolean("adhan_vibrate", v).apply() }

    fun channelFor(sound: Boolean, vibrate: Boolean) = when {
        sound && vibrate -> CH_SOUND_VIBRATE
        sound -> CH_SOUND
        vibrate -> CH_VIBRATE
        else -> CH_SILENT
    }

    /**
     * 2.1.6: the channel an alert starts on. A full-screen alert starts silent because AdhanActivity
     * plays the sound and vibration itself, so the alert never double-rings.
     */
    internal fun initialChannel(isFull: Boolean, sound: Boolean, vibrate: Boolean) =
        channelFor(sound && !isFull, vibrate && !isFull)

    /** 2.1.6: the exact alert time of the last AdhanActivity that actually opened, or -1. */
    internal val lastActivityAt = java.util.concurrent.atomic.AtomicLong(-1L)

    /** 2.1.6: the audible fallback is due only when no AdhanActivity opened for this exact alert. */
    internal fun fallbackDue(lastActivityAt: Long, at: Long) = lastActivityAt != at

    /** 2.1.6: only Wear OS 5+ builds that deny the full-screen intent need the fallback. */
    internal fun needsFallbackCheck(c: Context): Boolean {
        if (!fullScreen(c)) return false
        if (Build.VERSION.SDK_INT < 34) return false
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return !nm.canUseFullScreenIntent()
    }

    /** 2.1.6: whether this build may show a full-screen intent (always true below API 34). */
    fun canUseFullScreenIntent(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.canUseFullScreenIntent()
    }

    /** 2.1.6: the system screen that grants full-screen intents, or null when this build has none. */
    fun fullScreenIntentSettingsIntent(c: Context): Intent? {
        if (Build.VERSION.SDK_INT < 34) return null
        val i = Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${c.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (i.resolveActivity(c.packageManager) != null) i else null
    }

    /** 2.1.6: opens the full-screen intent screen, falling back to the app's own details page. */
    fun openFullScreenIntentSettings(c: Context) {
        val i = fullScreenIntentSettingsIntent(c)
            ?: Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { c.startActivity(i) } catch (_: Throwable) {}
    }

    /** 2.1.6: the last-resort audible alert, posted only when AdhanActivity never opened. */
    internal fun postAudibleFallbackIfNotShown(c: Context, id: Int, at: Long) {
        if (!fallbackDue(lastActivityAt.get(), at)) return
        if (!soundEnabled(c) && !vibrateEnabled(c)) return
        Loc.refresh(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = ensureChannel(c, sound = soundEnabled(c), vibrate = vibrateEnabled(c))
        val i = Intent(c, AdhanActivity::class.java)
            .putExtra("id", id)
            .putExtra("at", at)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val open = PendingIntent.getActivity(c, 7002, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val name = Prayer.names[id.coerceIn(0, 5)]
        val b = Notification.Builder(c, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(T("حان موعد أذان ", "Time for adhan: ") + name)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(300_000)
            .setFullScreenIntent(open, true)
        nm.notify(7000 + id, b.build())
    }

    /**
     * Creates the channel for these switches. Idempotent: an existing channel keeps its settings.
     * [isFull] selects the silent channel a full-screen alert starts on; the switches still describe
     * what AdhanActivity plays itself.
     */
    private fun ensureChannel(c: Context, sound: Boolean, vibrate: Boolean, isFull: Boolean = false): String {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.deleteNotificationChannel(LEGACY_CHANNEL) } catch (_: Throwable) {}
        val audible = !isFull
        val id = initialChannel(isFull, sound, vibrate)
        val ch = NotificationChannel(id, T("تنبيه الأذان", "Adhan alert"), NotificationManager.IMPORTANCE_HIGH)
        if (sound && audible) {
            ch.setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        } else {
            ch.setSound(null, null)
        }
        if (vibrate && audible) { ch.enableVibration(true); ch.vibrationPattern = VIBRATION } else { ch.enableVibration(false); ch.vibrationPattern = null }
        nm.createNotificationChannel(ch)
        return id
    }

    private fun pi(c: Context, id: Int, at: Long, flags: Int) = PendingIntent.getBroadcast(
        c, 7001, Intent(c, AdhanReceiver::class.java).putExtra("id", id).putExtra("at", at), flags or PendingIntent.FLAG_IMMUTABLE)

    /** Cancels the previous alarm and sets the next one. Safe to call any time (app open, boot, settings change, location sync, after each alert). */
    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // 4.2.5: cancel() on a FLAG_UPDATE_CURRENT PendingIntent created the intent just to drop it.
        // Ask for an existing one first and only cancel when there is something to cancel.
        val existing = PendingIntent.getBroadcast(
            c, 7001, Intent(c, AdhanReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) { am.cancel(existing); existing.cancel() }
        if (!enabled(c)) return
        val n = Prayer.nextAdhan(c) ?: return
        val p = pi(c, n.id, n.at, PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, p)
        } catch (_: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, p) }
        c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE).edit().putLong("adhan_next", n.at).putInt("adhan_next_id", n.id).apply()
    }

    /** Debug only: sets a real alarm for the Maghrib alert [sec] seconds from now, to test AlarmManager delivery. */
    fun testIn(c: Context, sec: Int) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = System.currentTimeMillis() + sec * 1000L
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, 4, at, PendingIntent.FLAG_UPDATE_CURRENT))
    }

    fun fire(c: Context, id: Int, at: Long) {
        Loc.refresh(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val isFull = fullScreen(c)
        // 2.1.6: the launch no longer waits for canUseFullScreenIntent(). Wear OS 5+ reports it as
        // denied for a sideloaded APK, and gating on it is what turned the 2.1.5 alert into a plain
        // notification. A full-screen alert still starts on the silent channel, because AdhanActivity
        // rings and buzzes itself; if that activity never opens, AdhanReceiver upgrades this same
        // notification to the audible channel a moment later, so the alert is never silent either.
        val channel = ensureChannel(c, sound = soundEnabled(c), vibrate = vibrateEnabled(c), isFull = isFull)
        val i = Intent(c, AdhanActivity::class.java).putExtra("id", id).putExtra("at", at).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val open = PendingIntent.getActivity(c, 7002, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val name = Prayer.names[id.coerceIn(0, 5)]
        // The notification removes itself 5 minutes after it appears, in both styles, so it
        // never lingers in the list.
        val b = Notification.Builder(c, channel).setSmallIcon(R.mipmap.ic_launcher).setContentTitle(T("حان موعد أذان ", "Time for adhan: ") + name)
            .setCategory(Notification.CATEGORY_ALARM).setContentIntent(open).setAutoCancel(true)
            .setTimeoutAfter(300_000)
        if (isFull) b.setFullScreenIntent(open, true)
        nm.notify(7000 + id, b.build())
        c.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE).edit().putLong("adhan_last_fire", System.currentTimeMillis()).apply()
        if (isFull) { try { c.startActivity(i) } catch (_: Throwable) {} }
    }
}

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val app = c.applicationContext
        // 2.1.6: fire here, synchronously, with the receiver's own Context, before the broadcast
        // returns. 2.1.5 moved Adhan.fire onto the complication executor, which pushed the
        // full-screen launch past the alarm broadcast's dispatch window.
        var fired = false
        var firedId = 0
        var firedAt = 0L
        if (i.hasExtra("id")) {
            val at = i.getLongExtra("at", 0L)
            // ignore a stale alarm delivered long after its time (e.g. watch was off)
            if (Adhan.enabled(c) && System.currentTimeMillis() - at < 5 * 60_000L) {
                firedId = i.getIntExtra("id", 0)
                firedAt = at
                Adhan.fire(c, firedId, firedAt)
                fired = true
            }
        }
        val pending = goAsync()
        PrayerComplicationService.complicationExecutor.execute {
            try {
                app.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE).edit().putLong("adhan_last_receive", System.currentTimeMillis()).apply()
                Adhan.schedule(app)
                // Prayer transition just happened: refresh complications & tile at zero extra wakeups.
                try { requestAllComplications(app) } catch (_: Throwable) {}
                try { androidx.wear.tiles.TileService.getUpdater(app).requestUpdate(PrayerTileService::class.java) } catch (_: Throwable) {}
                try { PrayerComplicationService.scheduleNextBoundary(app, force = true) } catch (_: Throwable) {}
                // 2.1.6: give AdhanActivity a moment to open. If it did not, upgrade the notification
                // to the audible channel so a blocked full-screen launch is never silent.
                if (fired && Adhan.needsFallbackCheck(app)) {
                    try { Thread.sleep(1500L) } catch (_: InterruptedException) {}
                    Adhan.postAudibleFallbackIfNotShown(app, firedId, firedAt)
                }
            } finally {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    // BOOT_COMPLETED / MY_PACKAGE_REPLACED / TIME_SET / TIMEZONE_CHANGED / DATE_CHANGED / LOCALE_CHANGED.
    // Pushes immediate complication & tile refresh and re-arms both Adhan and complication boundary alarms.
    override fun onReceive(c: Context, i: Intent) {
        val action = i.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        val app = c.applicationContext
        val pending = goAsync()
        PrayerComplicationService.complicationExecutor.execute {
            try {
                android.util.Log.i("WathakkerCd", "bootreceiver action=$action")
                requestAllComplications(app)
                try { androidx.wear.tiles.TileService.getUpdater(app).requestUpdate(PrayerTileService::class.java) } catch (_: Throwable) {}
                Adhan.schedule(app)
                PrayerComplicationService.scheduleNextBoundary(app, force = true)
                if ((action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) && Settings.locMode(app) == 1) {
                    refreshGps(app)
                }
            } finally {
                try { pending.finish() } catch (_: Throwable) {}
            }
        }
    }

    private companion object {
        val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED
        )
    }
}

class AdhanActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true); setTurnScreenOn(true)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Loc.refresh(this)
        Settings.load(this)
        Prayer.h24 = getSharedPreferences("wear_prefs", MODE_PRIVATE).getBoolean("h24", false)
        val id = intent.getIntExtra("id", 0).coerceIn(0, 5)
        val at = intent.getLongExtra("at", System.currentTimeMillis())
        // 2.1.6: tell Adhan the full-screen alert really opened, so the audible fallback stands down.
        Adhan.lastActivityAt.set(at)
        playFeedback()
        setContent { AdhanScreen(id, at) { finish() } }
    }

    /** 2.1.4: the full-screen alert rings and buzzes here, because its channel is silent. */
    private fun playFeedback() {
        if (Adhan.soundEnabled(this)) {
            try {
                val r = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                r.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                r.play()
                ringtone = r
            } catch (t: Throwable) { android.util.Log.w("AdhanActivity", "ringtone failed", t) }
        }
        if (Adhan.vibrateEnabled(this)) {
            try {
                val effect = VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1)
                if (Build.VERSION.SDK_INT >= 31) {
                    val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    val v = vm.defaultVibrator
                    v.vibrate(effect)
                    vibrator = v
                } else {
                    @Suppress("DEPRECATION")
                    val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                    v.vibrate(effect)
                    vibrator = v
                }
            } catch (t: Throwable) { android.util.Log.w("AdhanActivity", "vibration failed", t) }
        }
    }

    private fun stopFeedback() {
        try { ringtone?.stop() } catch (_: Throwable) {}
        ringtone = null
        try { vibrator?.cancel() } catch (_: Throwable) {}
        vibrator = null
    }

    override fun onDestroy() {
        stopFeedback()
        super.onDestroy()
    }
}

@androidx.compose.runtime.Composable
fun AdhanScreen(id: Int, at: Long, close: () -> Unit) {
    LaunchedEffect(Unit) { delay(Adhan.SHOW_SECONDS * 1000L); close() }
    CompositionLocalProvider(LocalLayoutDirection provides if (Loc.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable { close() }) {
            val w = maxWidth.value
            val t = WTheme.cur
            Canvas(Modifier.fillMaxSize()) {
                val m = size.minDimension; val sw = m * 0.035f
                drawCircle(Brush.radialGradient(listOf(t.main.copy(alpha = 0.28f), Color.Transparent), center, m * 0.55f), m * 0.55f, center)
                drawCircle(t.main.copy(alpha = 0.25f), m / 2 - sw, center, style = Stroke(sw * 0.4f))
                drawArc(t.brush(), -90f, 360f, false, Offset(sw, sw), androidx.compose.ui.geometry.Size(m - 2 * sw, m - 2 * sw), style = Stroke(sw, cap = StrokeCap.Round))
            }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text1(T("حان موعد أذان", "Time for adhan"), tx(w * 0.075f, Color(0xFFD0D0D4)))
                Spacer(Modifier.height((w * 0.02f).dp))
                Text1(Prayer.names[id], tx(w * 0.2f, Color.White, true))
                Spacer(Modifier.height((w * 0.03f).dp))
                Text1(Prayer.time12(at), tx(w * 0.085f, t.main))
            }
        }
    }
}
