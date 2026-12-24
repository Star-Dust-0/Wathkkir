package com.example.fajr.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.fajr.data.FajrPreferences
import com.example.fajr.ui.FajrAlarmActivity
import com.example.prayer.alerts.PrayerAlertStore
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S
import com.example.utils.AppScopes
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fires the Fajr alarm (main slot, before/after offsets, or a snooze): posts the
 * full-screen alarm notification and launches [FajrAlarmActivity], then schedules the
 * next day. Kotlin replacement for the recovered decompiled Java.
 *
 * 4.2.5: the whole body runs on [AppScopes.io] behind `goAsync()` and waits for the DataStore
 * hydration first. On a cold process start the preferences were read on the main thread before
 * hydration, every getter returned its default, `isAlarmEnabled` read as false and the alarm was
 * dropped without ringing or rescheduling.
 */
class FajrAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext ?: context
        val pending = goAsync()
        AppScopes.io.launch {
            try {
                L10n.init(appContext)
                val prefs = FajrPreferences(appContext)
                // Never read a preference before the store is hydrated (see class comment).
                prefs.awaitLoaded()
                handle(appContext, prefs, intent)
            } catch (t: Throwable) {
                Log.w(TAG, "fajr alarm handling failed", t)
            } finally {
                try {
                    pending.finish()
                } catch (t: Throwable) {
                    Log.w(TAG, "finishing the alarm broadcast failed", t)
                }
            }
        }
    }

    private fun handle(context: Context, prefs: FajrPreferences, intent: Intent) {
        if (!PrayerAlertStore.isFajrAlarmActive(context)) return

        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val slot = intent.getStringExtra("slot") ?: "main"
        val isSnooze = intent.action == FajrAlarmScheduler.ACTION_SNOOZE_TRIGGER

        // This slot already fired today (e.g. a stale duplicate alarm): just re-arm for tomorrow.
        if (!isSnooze && prefs.getSlotDate(slot) == todayDate) {
            FajrAlarmScheduler(context).scheduleNextFajrAlarm()
            return
        }
        if (!isSnooze) {
            prefs.setSlotDate(slot, todayDate)
            prefs.lastAlarmTriggeredDate = todayDate
            prefs.snoozeCount = 0
        }

        val alarmIntent = Intent(context, FajrAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context, 0, alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                val channel = NotificationChannel(
                    FAJR_CHANNEL, L10n.t(S.FajrAlarm), NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = L10n.t(S.NotifChannelFajr)
                    setBypassDnd(true)
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(true)
                }
                notificationManager.createNotificationChannel(channel)
                notificationManager.deleteNotificationChannel("fajr_alarm_channel")
            }

            val canFullScreen = Build.VERSION.SDK_INT < 34 || notificationManager.canUseFullScreenIntent()
            val builder = NotificationCompat.Builder(context, FAJR_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_prayer)
                .setContentTitle(L10n.rtl(L10n.t(S.FajrPrayer)))
                .setContentText(L10n.rtl(L10n.t(S.FajrNow)))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(fullScreenPendingIntent)
                .setAutoCancel(true)
            if (canFullScreen) {
                builder.setFullScreenIntent(fullScreenPendingIntent, true)
            } else {
                Log.w(TAG, "full-screen intent permission denied; posting high-priority alarm notification")
            }
            notificationManager.notify(FajrAlarmScheduler.ALARM_REQUEST_CODE, builder.build())
        } catch (t: Throwable) {
            Log.w(TAG, "posting Fajr alarm notification failed", t)
        } finally {
            FajrAlarmScheduler(context).scheduleNextFajrAlarm()
        }
    }

    private companion object {
        const val TAG = "FajrAlarmReceiver"
        const val FAJR_CHANNEL = "fajr_alarm_silent_channel"
    }
}
