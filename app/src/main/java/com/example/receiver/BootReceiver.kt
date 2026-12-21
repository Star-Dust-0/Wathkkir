package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms everything time-based after boot, time/timezone changes and app updates:
 * prayer bells, the Fajr alarm, then the dhikr reminders (async via [BootRecovery]).
 * Kotlin replacement for the recovered decompiled Java.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
                val pending = goAsync()
                val app = context.applicationContext
                BootRecovery.restore(app, pending)
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
