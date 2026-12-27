package com.example.prayer.alerts

import android.app.NotificationChannel
import java.util.Calendar
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.fajr.data.FajrPreferences
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.utils.AppScopes
import kotlinx.coroutines.launch

/**
 * Fires a per-prayer bell. Bells are always ordinary notifications (no alarm UX):
 * the adhan bell posts a high-priority notification and the iqama bell a normal one
 * on its own channel; both follow the shared sound/vibration settings.
 * Always reschedules the next occurrence afterwards.
 */
class PrayerAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext ?: context
        // 4.2.5: on a cold process start every FajrPreferences getter returned its default because
        // DataStore was not hydrated yet and the read happened on the main thread. The Fajr bell was
        // therefore never suppressed and scheduleAll() re-armed the bells from the Cairo fallback
        // coordinates. goAsync() + an awaited read fixes both.
        val pending = goAsync()
        AppScopes.io.launch {
            try {
                L10n.init(appContext)
                val prefs = FajrPreferences(appContext)
                prefs.awaitLoaded()
                handle(appContext, prefs, intent)
            } catch (t: Throwable) {
                Log.w("PrayerAlertReceiver", "alert handling failed", t)
            } finally {
                try {
                    pending.finish()
                } catch (t: Throwable) {
                    Log.w("PrayerAlertReceiver", "finishing the alert broadcast failed", t)
                }
            }
        }
    }

    private fun handle(context: Context, prefs: FajrPreferences, intent: Intent) {
        val prayer = intent.getIntExtra(PrayerAlertScheduler.EXTRA_PRAYER, -1)
        val kind = intent.getIntExtra(PrayerAlertScheduler.EXTRA_KIND, PrayerAlertScheduler.KIND_ADHAN)
        if (prayer !in 0..5) return

        if (kind == PrayerAlertScheduler.KIND_DND_OFF) {
            restoreDndIfOwnedBy(context, prayer, allowUnowned = true)
            return
        }
        // 3.3.0: while the full-screen Fajr alarm is on, the Fajr bell does not also notify at the adhan.
        if (prayer == 0 && kind == PrayerAlertScheduler.KIND_ADHAN && prefs.isAlarmEnabled) {
            android.util.Log.i("FajrBellSuppressed", "fajr adhan bell skipped, full-screen alarm is on")
            PrayerAlertScheduler.scheduleAll(context)
            return
        }
        if (!PrayerAlertStore.isEnabled(context, prayer)) return

        val nameKey = when (prayer) {
            0 -> S.PrayerFajr; 1 -> S.PrayerShuruq; 2 -> S.PrayerDhuhr
            3 -> S.PrayerAsr; 4 -> S.PrayerMaghrib; else -> S.PrayerIsha
        }
        val prayerName = if (prayer == 2 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) L10n.t(S.PrayerJumuah) else L10n.t(nameKey)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val isIqama = kind == PrayerAlertScheduler.KIND_IQAMA
        val isEarly = kind == PrayerAlertScheduler.KIND_EARLY
        val wantFullScreen = kind == PrayerAlertScheduler.KIND_ADHAN && PrayerAlertStore.fullScreen(context, prayer)
        val canFullScreen = wantFullScreen && (Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent())
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        val screenAwakeUnlocked = (pm?.isInteractive == true) && (km?.isKeyguardLocked != true)
        val willAutoLaunchFullScreen = canFullScreen && !screenAwakeUnlocked
        // 4.0.1 (his report): the pre-adhan reminder used the ADHAN channel, so it rang with the adhan
        // recording instead of a notification tone. It gets its own channel, like the iqama bell.
        // 4.2.6: when full-screen intent will auto-launch PrayerAlertActivity (screen off or locked),
        // the activity plays audio and vibration itself, so the notification uses a silent channel to
        // prevent double audio/vibration. When unlocked (heads-up banner) or denied on Android 14+,
        // it uses the audible adhan channel so the user still hears the alert.
        val baseId = when {
            isIqama -> IQAMA_CHANNEL
            isEarly -> EARLY_CHANNEL
            willAutoLaunchFullScreen -> ALERT_CHANNEL + "_fs"
            else -> ALERT_CHANNEL
        }
        // A prayer with its own tone/vibration gets its own channel, so it never touches the others.
        val channelBase = if (!willAutoLaunchFullScreen && PrayerAlertStore.hasOverride(context, prayer)) baseId + "_p" + prayer else baseId
        val channelId = if (willAutoLaunchFullScreen) ensureFullScreenSilentChannel(context, nm) else ensureChannel(context, nm, channelBase, prayer, prayerName)
        val openIntent = PendingIntent.getActivity(
            context, 500 + prayer + kind * 10,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val shuruq = prayer == 1
        val at = intent.getLongExtra(PrayerAlertScheduler.EXTRA_AT, 0L)
        val now = System.currentTimeMillis()
        // 4.0 (real bug, his report): the early reminder's text carries TWO arguments (%1$s and
        // %2$d) and only the prayer name was passed, so String.format threw
        // MissingFormatArgumentException inside onReceive. The notification was never posted and the
        // reschedule at the end of onReceive never ran: the pre-adhan reminder could not arrive at
        // all, in any language, for the five prayers (sunrise used a plain string and worked).
        // 4.0.1 (his report): the text said "تقترب المغرب (بعد 10 دقيقة)". Two problems: the
        // sentence was wrong, and the minutes were a frozen snapshot that stopped being true the
        // next minute. The reminder now always reads "اقتربت صلاة المغرب"; the live countdown is the
        // notification's own chronometer (setUsesChronometer below), which ticks every second, so a
        // minute-by-minute text would only duplicate it and cost a wakeup per minute.
        val text = try {
            if (isIqama) {
                L10n.t(S.IqamaNowFmt).format(prayerName)
            } else if (isEarly) {
                if (shuruq) L10n.t(S.ShuruqApproaching) else L10n.t(S.PrayerApproachingLateFmt).format(prayerName)
            } else {
                if (shuruq) L10n.t(S.ShuruqNow) else L10n.t(S.PrayerNowFmt).format(prayerName)
            }
        } catch (t: Throwable) {
            // A broken translation must never cost the user the notification.
            android.util.Log.w("PrayerAlertReceiver", "alert text failed, posting the prayer name", t)
            prayerName
        }
        // No setLargeIcon: BitmapFactory.decodeResource on the adaptive-XML launcher icon
        // returns null on Android 8+, so it never rendered anything.
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(L10n.rtl(prayerName))
            .setContentText(L10n.rtl(text))
            .setPriority(if (isIqama) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
        if (isEarly && at > now) {
            // Native live countdown to the prayer. It never removes itself (3.3.0 behavior):
            // the adhan notification replaces it when it arrives. A late (deferred) early alarm has
            // nothing left to count down to, so it posts as a plain reminder.
            builder.setShowWhen(true).setWhen(at).setUsesChronometer(true).setChronometerCountDown(true)
        }
        else {
            // Adhan and iqama notifications remove themselves 5 minutes after they appear. The system
            // enforces the timeout (API 26+), so it also works when the app process is gone. This applies
            // to the full-screen style too: the alert never lingers in the notification list.
            builder.setTimeoutAfter(5 * 60 * 1000L)
            // 3.7.0 (his request): "تم أداء الصلاة" straight from the adhan and the iqama notification,
            // marking the prayer in متتبع الصلوات for the day the notification belongs to.
            // 4.1.0: If Isha iqama crosses midnight (e.g. 00:15), attribute "Prayed" to yesterday.
            val doneDateKey = if (prayer == 5 && Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < 4) {
                com.example.utils.PrayerTrackerStore.dateKey(Calendar.getInstance().apply { add(Calendar.DATE, -1) })
            } else {
                com.example.utils.PrayerTrackerStore.todayKey()
            }
            val doneIntent = PendingIntent.getBroadcast(
                context, 800 + prayer + kind * 10,
                Intent(context, com.example.receiver.NotificationActionReceiver::class.java)
                    .setAction(com.example.receiver.NotificationActionReceiver.ACTION_PRAYER_DONE)
                    .putExtra(com.example.receiver.NotificationActionReceiver.EXTRA_PRAYER, com.example.utils.PrayerTrackerStore.trackerIndexOfAlert(prayer))
                    .putExtra(com.example.receiver.NotificationActionReceiver.EXTRA_DATE, doneDateKey)
                    .putExtra("NOTIFICATION_ID", 400 + prayer + kind * 10),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (com.example.utils.PrayerTrackerStore.trackerIndexOfAlert(prayer) >= 0) builder.addAction(0, L10n.rtl(L10n.t(S.PrayerDone)), doneIntent)
        }
        if (wantFullScreen) {
            val fsIntent = PendingIntent.getActivity(
                context, 600 + prayer,
                Intent(context, com.example.prayer.PrayerAlertActivity::class.java)
                    .putExtra(PrayerAlertScheduler.EXTRA_PRAYER, prayer)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(fsIntent)
            if (canFullScreen) {
                builder.setFullScreenIntent(fsIntent, true)
            } else {
                android.util.Log.w("PrayerAlertReceiver", "full-screen intent permission denied; posting audible alarm notification")
            }
        }
        // 4.0: posting the alert can fail (a channel problem, a bad translation, an OEM quirk). The
        // next occurrence is re-armed in finally so one bad alert never leaves the app silent for
        // the rest of the day.
        try {
            val notification = builder.build()
            if (kind == PrayerAlertScheduler.KIND_ADHAN) nm.cancel(400 + prayer + PrayerAlertScheduler.KIND_EARLY * 10)
            nm.notify(400 + prayer + kind * 10, notification)
            if (kind == PrayerAlertScheduler.KIND_ADHAN && PrayerAlertStore.autoDnd(context, prayer)) {
                // 4.1.0: Load customized iqama minutes before computing dndOffAt on a cold process.
                com.example.lockwidgets.IqamaMinutes.load(context)
                // DND stays on through the iqama and switches itself off 10 minutes later.
                enableDnd(context, PrayerAlertScheduler.dndOffAt(context, prayer, now), prayer)
            }
        } catch (t: Throwable) {
            android.util.Log.w("PrayerAlertReceiver", "posting the alert failed (kind=$kind prayer=$prayer)", t)
        } finally {
            // Schedule the next occurrence (tomorrow or later today).
            PrayerAlertScheduler.scheduleAll(context)
        }
    }

    /** Silent high-importance channel for full-screen alerts where PrayerAlertActivity handles audio & vibration. */
    private fun ensureFullScreenSilentChannel(context: Context, nm: NotificationManager): String {
        val id = ALERT_CHANNEL + "_fs"
        if (Build.VERSION.SDK_INT < 26) return id
        val channel = NotificationChannel(id, L10n.t(S.AdhanReminder), NotificationManager.IMPORTANCE_HIGH).apply {
            setShowBadge(true)
            setSound(null, null)
            enableVibration(false)
            if (com.example.utils.NotificationAccess.granted(context)) setBypassDnd(true)
        }
        nm.createNotificationChannel(channel)
        return id
    }

    /**
     * Creates the bell channels, applying the shared tone/vibration settings. Channel
     * sound/vibration is sticky after creation, so when those settings change the channel
     * is deleted and recreated (tracked by a stored signature).
     */
    internal fun ensureChannel(context: Context, nm: NotificationManager, channelId: String, prayer: Int, prayerName: String, pruneOld: Boolean = false): String {
        if (Build.VERSION.SDK_INT < 26) return channelId
        val isIqama = channelId.startsWith(IQAMA_CHANNEL)
        val isEarly = channelId.startsWith(EARLY_CHANNEL)
        val own = Regex(".*_p\\d$").matches(channelId)
        val base = L10n.t(
            when {
                isIqama -> S.IqamaReminder
                isEarly -> S.NotifReminder
                else -> S.AdhanReminder
            }
        )
        val name = if (own) "$base - $prayerName" else base
        val channel = NotificationChannel(
            channelId, name,
            if (isIqama) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_HIGH
        )
        channel.setShowBadge(true)
        // 3.7.0: a prayer with its own choice gets its own channel and follows it exactly - a custom
        // adhan, the app settings it follows, or silence. Channels without an own choice stay shared
        // and follow the app settings, so one prayer's custom adhan never leaks into the others.
        // The adhan bell rings the chosen adhan recording. The iqama bell and the pre-adhan reminder
        // are ordinary notifications: they take the app's notification tone, never an adhan file.
        val appTone = if (com.example.utils.NotifPrefs.alertMode(context) == com.example.utils.NotifPrefs.MODE_SILENT) ""
        else if (isIqama || isEarly) com.example.utils.NotifPrefs.tone(context)
        else com.example.utils.AdhanSounds.toneFor(context).ifEmpty { com.example.utils.NotifPrefs.tone(context) }
        // 4.0.1 (his report): with DND on, the iqama bell never appeared. The adhan and iqama bells
        // ask to bypass DND, which Android honours only when the app holds the notification policy
        // access (the same permission the auto-silence option needs). The pre-adhan reminder stays a
        // quiet notification: it is not a prayer bell and must not break a silence the user chose.
        val bypass = !isEarly && com.example.utils.NotificationAccess.granted(context)
        val appVibOnly = com.example.utils.NotifPrefs.vibrationOnly(context)
        val appVib = com.example.utils.NotifPrefs.vibration(context)
        if (own) {
            // 4.0: silence now has two shapes - "no sound + vibration" and a fully silent
            // notification - so the channel takes both values from the prayer's own mode.
            val mode = PrayerAlertStore.soundMode(context, prayer)
            val silent = if (isIqama) mode == PrayerAlertStore.SOUND_NOTIFY_ONLY || mode == PrayerAlertStore.SOUND_SILENT
            else PrayerAlertStore.alertSilent(context, prayer)
            // A prayer with its own adhan choice keeps it for the adhan bell only; its reminder and
            // iqama bells stay on the notification tone.
            val tone = if (silent) "" else if (isIqama || isEarly) appTone else PrayerAlertStore.alertTone(context, prayer)
            return com.example.utils.NotifPrefs.configureChannel(
                context, nm, channel, tone,
                PrayerAlertStore.alertVibrate(context, prayer),
                PrayerAlertStore.alertVibOnly(context, prayer),
                bypass,
                pruneOld
            )
        }
        return com.example.utils.NotifPrefs.configureChannel(context, nm, channel, appTone, appVib, appVibOnly, bypass, pruneOld)
    }

    private fun enableDnd(context: Context, offAt: Long, prayer: Int = -1) = Companion.enableDnd(context, offAt, prayer)
    private fun restoreDnd(context: Context) = Companion.restoreDnd(context)

    companion object {
        const val ALERT_CHANNEL = "prayer_alerts_channel"
        const val IQAMA_CHANNEL = "iqama_reminders_channel"
        /** 4.0.1: the pre-adhan reminder's own channel, so it rings a notification tone, not the adhan. */
        const val EARLY_CHANNEL = "prayer_early_channel"
        private const val CHANNEL_PREFS = "bell_channels"
        internal const val DND_PREFS = "prayer_dnd_state"
        internal const val KEY_DND_BY_US = "dnd_enabled_by_app"
        internal const val KEY_DND_PREV = "dnd_previous_filter"
        internal const val KEY_DND_OFF_AT = "dnd_off_at"
        internal const val KEY_DND_PRAYER = "dnd_owner_prayer"

        /**
         * Auto-DND at the adhan: remembers the interruption filter the phone was in and that THIS
         * app turned DND on, so [restoreDnd] can put the user's own mode back instead of blindly
         * forcing INTERRUPTION_FILTER_ALL over whatever the phone had before.
         */
        /** Kept for callers that do not know the off moment (0 = no deadline stored). */
        @JvmStatic internal fun enableDnd(context: Context) = enableDnd(context, 0L, -1)

        @JvmStatic internal fun enableDnd(context: Context, offAt: Long) = enableDnd(context, offAt, -1)

        @JvmStatic internal fun enableDnd(context: Context, offAt: Long, prayer: Int) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.isNotificationPolicyAccessGranted) {
                    val p = context.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
                    // 4.1.0: Never overwrite KEY_DND_PREV if DND is already owned by us (prevents
                    // locking the phone in PRIORITY on overlapping/duplicate adhan broadcasts).
                    val alreadyOurs = p.getBoolean(KEY_DND_BY_US, false) &&
                        nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    val prev = if (alreadyOurs) {
                        p.getInt(KEY_DND_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)
                    } else {
                        nm.currentInterruptionFilter
                    }
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    p.edit()
                        .putBoolean(KEY_DND_BY_US, true)
                        .putInt(KEY_DND_PREV, prev)
                        .putLong(KEY_DND_OFF_AT, offAt)
                        .putInt(KEY_DND_PRAYER, prayer)
                        .commit()
                }
            } catch (t: Throwable) {
                android.util.Log.w("PrayerAlertReceiver", "enable DND failed", t)
            }
        }

        /**
         * Iqama-time DND-off. Only acts when this app turned DND on (otherwise it was never ours to
         * undo - e.g. the full-screen Fajr alarm suppressed the adhan bell, so DND was never enabled).
         * If the user changed the mode by hand meanwhile (anything other than the PRIORITY we set) that choice is kept.
         */
        @JvmStatic internal fun restoreDnd(context: Context) {
            try {
                val p = context.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
                if (!p.getBoolean(KEY_DND_BY_US, false)) return
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                // 4.1.0: Check policy access BEFORE clearing KEY_DND_BY_US so a temporary revoke
                // does not make the app forget it enabled DND.
                if (!nm.isNotificationPolicyAccessGranted) return
                val prev = p.getInt(KEY_DND_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)
                p.edit()
                    .putBoolean(KEY_DND_BY_US, false)
                    .putLong(KEY_DND_OFF_AT, 0L)
                    .putInt(KEY_DND_PRAYER, -1)
                    .commit()
                // Only undo what we set: any other current mode (ALL, ALARMS, NONE...) is the user's own choice.
                if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY) return
                nm.setInterruptionFilter(
                    if (prev in NotificationManager.INTERRUPTION_FILTER_ALL..NotificationManager.INTERRUPTION_FILTER_ALARMS)
                        prev else NotificationManager.INTERRUPTION_FILTER_ALL
                )
            } catch (t: Throwable) {
                android.util.Log.w("PrayerAlertReceiver", "restore DND failed", t)
            }
        }

        /** Restores DND immediately if the user turned off auto-DND or disabled the prayer that enabled it,
         *  or when [KIND_DND_OFF] fires for the owning prayer (never letting an earlier prayer cancel a newer window). */
        @JvmStatic internal fun restoreDndIfOwnedBy(context: Context, prayer: Int, allowUnowned: Boolean = false) {
            try {
                val p = context.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
                if (!p.getBoolean(KEY_DND_BY_US, false)) return
                val owner = p.getInt(KEY_DND_PRAYER, -1)
                if (owner == prayer || (allowUnowned && owner == -1)) restoreDnd(context)
            } catch (t: Throwable) {
                android.util.Log.w("PrayerAlertReceiver", "owner DND restore failed", t)
            }
        }

        /**
         * After a reboot the DND-off alarm is gone (alarms do not survive a restart). If the moment
         * this app was going to switch DND off has already passed, do it now instead of leaving the
         * phone silent. Never touches a mode the user set by hand: [restoreDnd] checks that.
         */
        @JvmStatic internal fun restoreDndIfOverdue(context: Context) {
            try {
                val p = context.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
                if (!p.getBoolean(KEY_DND_BY_US, false)) return
                val offAt = p.getLong(KEY_DND_OFF_AT, 0L)
                val now = System.currentTimeMillis()
                // Also catch backward clock jumps where offAt is unreasonably far (> 3h) ahead.
                if (offAt > 0L && (now >= offAt || offAt - now > 3L * 60 * 60 * 1000)) restoreDnd(context)
            } catch (t: Throwable) {
                android.util.Log.w("PrayerAlertReceiver", "DND catch-up failed", t)
            }
        }

        /** Applies the current tone/vibration to the prayer channels right away (shared channels,
         *  plus one channel per prayer that has its own choice; stale per-prayer channels are removed). */
        fun refreshChannels(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            try {
                L10n.init(context)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val r = PrayerAlertReceiver()
                r.ensureChannel(context, nm, ALERT_CHANNEL, 0, "", pruneOld = true)
                r.ensureChannel(context, nm, IQAMA_CHANNEL, 0, "", pruneOld = true)
                r.ensureChannel(context, nm, EARLY_CHANNEL, 0, "", pruneOld = true)
                for (p in 0..5) {
                    if (PrayerAlertStore.hasOverride(context, p)) {
                        val nameKey = when (p) {
                            0 -> S.PrayerFajr; 1 -> S.PrayerShuruq; 2 -> S.PrayerDhuhr
                            3 -> S.PrayerAsr; 4 -> S.PrayerMaghrib; else -> S.PrayerIsha
                        }
                        r.ensureChannel(context, nm, ALERT_CHANNEL + "_p" + p, p, L10n.t(nameKey), pruneOld = true)
                        r.ensureChannel(context, nm, IQAMA_CHANNEL + "_p" + p, p, L10n.t(nameKey), pruneOld = true)
                        r.ensureChannel(context, nm, EARLY_CHANNEL + "_p" + p, p, L10n.t(nameKey), pruneOld = true)
                    } else {
                        com.example.utils.NotifPrefs.deleteVariants(nm, ALERT_CHANNEL + "_p" + p, null)
                        com.example.utils.NotifPrefs.deleteVariants(nm, IQAMA_CHANNEL + "_p" + p, null)
                        com.example.utils.NotifPrefs.deleteVariants(nm, EARLY_CHANNEL + "_p" + p, null)
                    }
                }
            } catch (t: Throwable) { android.util.Log.e("NotifPrefs", "prayer channels failed", t) }
        }
    }
}
