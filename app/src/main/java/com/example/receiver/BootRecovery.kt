package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.util.Log
import com.example.alarm.AlarmScheduler
import com.example.data.AppDatabase
import com.example.fajr.alarm.FajrAlarmScheduler
import com.example.prayer.HijriEvents
import com.example.prayer.alerts.PrayerAlertScheduler
import com.example.utils.AppScopes
import kotlinx.coroutines.launch

object BootRecovery {
    private const val TAG = "BootRecovery"

    @JvmStatic
    fun restore(context: Context, pending: BroadcastReceiver.PendingResult?) {
        val app = context.applicationContext
        AppScopes.io.launch {
            try {
                try { com.example.fajr.data.FajrPreferences(app).awaitLoaded() } catch (t: Throwable) {
                    Log.w(TAG, "preferences hydration failed", t)
                }
                try { PrayerAlertScheduler.scheduleAll(app) } catch (t: Throwable) {
                    Log.w(TAG, "prayer alerts reschedule failed", t)
                }
                try { FajrAlarmScheduler(app).scheduleNextFajrAlarm() } catch (t: Throwable) {
                    Log.w(TAG, "fajr alarm reschedule failed", t)
                }
                try { HijriEvents.scheduleAll(app) } catch (t: Throwable) {
                    Log.w(TAG, "hijri events reschedule failed", t)
                }
                val scheduler = AlarmScheduler(app)
                AppDatabase.getDatabase(app).dhikrDao().getEnabledDhikrSync().forEach { scheduler.schedule(it) }
            } catch (t: Throwable) {
                Log.w(TAG, "restore failed", t)
            } finally {
                pending?.finish()
            }
        }
    }
}
