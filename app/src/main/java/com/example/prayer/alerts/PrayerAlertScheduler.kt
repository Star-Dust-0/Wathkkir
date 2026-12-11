package com.example.prayer.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.fajr.calculation.CalculationMethod
import com.example.fajr.calculation.PrayerAdjustments
import com.example.fajr.data.FajrPreferences
import java.util.Calendar

/**
 * Schedules per-prayer alerts (bells) as exact alarms. Rescheduled after every fire,
 * on boot/timezone/time-set (BootReceiver hook), and on any settings change.
 * Request codes: adhan alert = 100+i, iqama reminder = 200+i (i = prayer index 0..5).
 */
object PrayerAlertScheduler {
    const val EXTRA_PRAYER = "prayer_index"
    const val EXTRA_KIND = "alert_kind"
    const val EXTRA_AT = "prayer_at"
    const val KIND_ADHAN = 0
    const val KIND_IQAMA = 1
    const val KIND_DND_OFF = 2

    /** 4.0.1 (his report): auto-DND switches itself back off this long after the iqama. */
    const val DND_OFF_AFTER_IQAMA_MIN = 10

    /** The moment auto-DND must switch itself off: 10 minutes after the iqama of that prayer. */
    fun dndOffAt(context: Context, prayer: Int, adhanAt: Long): Long {
        val gap = com.example.lockwidgets.PrayerPhase.iqamaMinutes(prayer) * 60000L
        return adhanAt + gap + DND_OFF_AFTER_IQAMA_MIN * 60000L
    }
    // Early reminder: an ADDITIONAL alarm before the adhan; the adhan-time alarm always fires.
    const val KIND_EARLY = 3

    /** 4.0.1: app notices (not prayers) - notification tone, never the adhan recording. */
    const val NOTICE_CHANNEL = "app_notices_channel"

    fun scheduleAll(context: Context) {
        // 4.0.1 (his report): a reboot or a killed process swallows the DND-off alarm. If its moment
        // passed while DND was still ours, put the phone back now instead of leaving it silent.
        PrayerAlertReceiver.restoreDndIfOverdue(context)
        PrayerAlertStore.migrate(context)
        // 4.0: the iqama gap is a per-prayer setting, so refresh it before scheduling.
        com.example.lockwidgets.IqamaMinutes.load(context)
        val prefs = FajrPreferences(context)
        val method = CalculationMethod.INSTANCE.fromId(prefs.calculationMethodId)
        val now = System.currentTimeMillis()
        val todayCal = Calendar.getInstance()
        val today = PrayerAdjustments.calculateAll(
            context, todayCal, prefs.latitude, prefs.longitude, method
        )
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DATE, -1) }
        val yesterday = PrayerAdjustments.calculateAll(
            context, yesterdayCal, prefs.latitude, prefs.longitude, method
        )
        val times = longArrayOf(today.fajr, today.sunrise, today.dhuhr, today.asr, today.maghrib, today.isha)
        val prevTimes = longArrayOf(yesterday.fajr, yesterday.sunrise, yesterday.dhuhr, yesterday.asr, yesterday.maghrib, yesterday.isha)
        for (i in 0..5) {
            scheduleOne(context, i, nextOccurrence(context, i, times, now, prefs, method), times[i], prevTimes[i], now)
        }
    }

    private fun nextOccurrence(
        context: Context, prayer: Int, times: LongArray, now: Long,
        prefs: FajrPreferences, method: CalculationMethod
    ): Long {
        // The base adhan alarm always fires at the true adhan time; the early reminder is a
        // separate second alarm (see scheduleOne), never a replacement.
        // 4.1.0: 2s grace margin prevents duplicate delivery when AlarmManager wakes 1ms early.
        var trigger = times[prayer]
        if (trigger <= now + JITTER_GRACE_MS) {
            val tomorrow = Calendar.getInstance().apply { add(Calendar.DATE, 1) }
            val t = PrayerAdjustments.calculateAll(context, tomorrow, prefs.latitude, prefs.longitude, method)
            val arr = longArrayOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
            trigger = arr[prayer]
        }
        return trigger
    }

    private fun scheduleOne(
        context: Context,
        prayer: Int,
        adhanTrigger: Long,
        todayAdhan: Long,
        yesterdayAdhan: Long,
        now: Long
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Always replace all pending intents for this prayer.
        am.cancel(pending(context, prayer, KIND_ADHAN))
        am.cancel(pending(context, prayer, KIND_IQAMA))
        am.cancel(pending(context, prayer, KIND_DND_OFF))
        am.cancel(pending(context, prayer, KIND_EARLY))
        if (!PrayerAlertStore.isEnabled(context, prayer)) {
            PrayerAlertReceiver.restoreDndIfOwnedBy(context, prayer)
            return
        }
        setExact(context, am, adhanTrigger, pending(context, prayer, KIND_ADHAN))
        // Additional early reminder: fires IN ADDITION to the adhan-time notification.
        val leadMs = PrayerAlertStore.offsetMinutes(context, prayer) * 60000L
        if (leadMs > 0 && adhanTrigger - leadMs > now + JITTER_GRACE_MS) {
            setExact(context, am, adhanTrigger - leadMs, pending(context, prayer, KIND_EARLY, adhanTrigger))
        }
        // Iqama anchors to yesterday's (midnight-crossing Isha), today's, or next adhan.
        val iqamaGapMs = com.example.lockwidgets.PrayerPhase.iqamaMinutes(prayer) * 60000L
        val iqamaBase = when {
            iqamaGapMs > 0 && yesterdayAdhan + iqamaGapMs > now + JITTER_GRACE_MS -> yesterdayAdhan
            iqamaGapMs > 0 && todayAdhan + iqamaGapMs > now + JITTER_GRACE_MS -> todayAdhan
            else -> adhanTrigger
        }
        val iqamaAt = iqamaBase + iqamaGapMs
        // Friday has no iqama: no iqama reminder for Jumu'a (3.3.3 behavior).
        val iqamaFriday = Calendar.getInstance().apply { timeInMillis = iqamaAt }
            .get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY && prayer == 2
        if (PrayerAlertStore.iqamaReminder(context, prayer) && iqamaGapMs > 0 && !iqamaFriday) {
            if (iqamaAt > now + JITTER_GRACE_MS) {
                setExact(context, am, iqamaAt, pending(context, prayer, KIND_IQAMA))
            }
        }
        // 4.1.0: Auto-DND-off anchors directly to dndOffAt(...) > now (checking yesterday for
        // midnight-crossing Isha, then today, then tomorrow). Previously anchoring to iqamaBase
        // cancelled today's DND-OFF alarm as soon as the iqama fired (or when iqamaGapMs == 0),
        // pushing DND-OFF to tomorrow and leaving the phone stuck in DND.
        if (PrayerAlertStore.autoDnd(context, prayer)) {
            val prevOff = dndOffAt(context, prayer, yesterdayAdhan)
            val todayOff = dndOffAt(context, prayer, todayAdhan)
            val offAt = when {
                prevOff > now + JITTER_GRACE_MS -> prevOff
                todayOff > now + JITTER_GRACE_MS -> todayOff
                else -> dndOffAt(context, prayer, adhanTrigger)
            }
            if (offAt > now + JITTER_GRACE_MS) {
                setExact(context, am, offAt, pending(context, prayer, KIND_DND_OFF))
            }
        } else {
            PrayerAlertReceiver.restoreDndIfOwnedBy(context, prayer)
        }
    }

    private fun setExact(context: Context, am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (se: SecurityException) {
            // Exact-alarm permission denied/revoked (mainly Android 12/12L): fall back to an
            // inexact alarm so the bell still fires, and tell the user once a day instead of
            // silently drifting.
            Log.w(TAG, "exact alarm denied; using inexact fallback", se)
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi) } catch (e: Exception) {
                Log.w(TAG, "inexact fallback failed", e)
            }
            notifyExactAlarmDenied(context)
        } catch (e: Exception) {
            Log.w(TAG, "setExact failed", e)
        }
    }

    /** One notification per day at most, pointing at the exact-alarm settings screen. */
    fun notifyExactAlarmDenied(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val last = prefs.getLong(KEY_EXACT_DENIED_NOTIFIED, 0L)
            val now = System.currentTimeMillis()
            if (now - last < 24L * 60 * 60 * 1000) return
            if (Build.VERSION.SDK_INT < 31) return
            com.example.ui.i18n.L10n.init(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            // 4.0.1 (his report): this notice used the ADHAN channel, so a settings reminder rang the
            // adhan recording. App notices get their own channel with the notification tone.
            val channelId = if (Build.VERSION.SDK_INT >= 26) {
                val channel = android.app.NotificationChannel(
                    NOTICE_CHANNEL,
                    com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.NotifReminder),
                    android.app.NotificationManager.IMPORTANCE_DEFAULT
                )
                com.example.utils.NotifPrefs.configureChannel(context, nm, channel)
            } else PrayerAlertReceiver.ALERT_CHANNEL
            val settingsIntent = PendingIntent.getActivity(
                context, 450,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val bodyRtl = com.example.ui.i18n.L10n.rtl(com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.ExactAlarmDeniedBody))
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(com.example.R.drawable.ic_stat_prayer)
                .setContentTitle(com.example.ui.i18n.L10n.rtl(com.example.ui.i18n.L10n.t(com.example.ui.i18n.S.ExactAlarmDeniedTitle)))
                .setContentText(bodyRtl)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyRtl))
                .setContentIntent(settingsIntent)
                .setAutoCancel(true)
                .build()
            nm.notify(450, notification)
            prefs.edit().putLong(KEY_EXACT_DENIED_NOTIFIED, now).apply()
        } catch (e: Exception) {
            Log.w(TAG, "exact-denied notification failed", e)
        }
    }

    private fun pending(context: Context, prayer: Int, kind: Int, at: Long = 0L): PendingIntent {
        val intent = Intent(context, PrayerAlertReceiver::class.java)
            .putExtra(EXTRA_PRAYER, prayer)
            .putExtra(EXTRA_KIND, kind)
            .putExtra(EXTRA_AT, at)
        return PendingIntent.getBroadcast(
            context, if (kind == KIND_ADHAN) 100 + prayer else if (kind == KIND_IQAMA) 200 + prayer else if (kind == KIND_DND_OFF) 300 + prayer else 400 + prayer,
            intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancelAll(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0..5) {
            am.cancel(pending(context, i, KIND_ADHAN))
            am.cancel(pending(context, i, KIND_IQAMA))
            am.cancel(pending(context, i, KIND_DND_OFF))
            am.cancel(pending(context, i, KIND_EARLY))
        }
    }

    private const val TAG = "PrayerAlertScheduler"
    private const val PREFS = "prayer_alert_scheduler"
    private const val KEY_EXACT_DENIED_NOTIFIED = "exact_denied_notified_at"
    private const val JITTER_GRACE_MS = 2_000L
}
