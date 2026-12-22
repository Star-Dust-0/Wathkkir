package com.example.prayer.alerts

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * The user granted (or revoked) "Alarms & reminders" in system settings. Re-arm every
 * time-based alert right away so a grant takes effect without waiting for the next fire,
 * boot or app open (a revocation cancels all exact alarms system-side).
 */
class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) return
        val pending = goAsync()
        try {
            // BootRecovery restores every scheduler once on its IO dispatcher.
            com.example.receiver.BootRecovery.restore(context.applicationContext, pending)
        } catch (t: Throwable) {
            Log.w(TAG, "alarm recovery failed", t)
            pending.finish()
        }
    }

    private companion object {
        const val TAG = "ExactAlarmPermRcvr"
    }
}
