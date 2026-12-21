package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetTickScheduler.ACTION_TICK) {
            val pending = goAsync()
            val app = context.applicationContext
            com.example.lockwidgets.LockWidgets.widgetExecutor.execute {
                try {
                    WidgetUpdater.updateAll(app)
                    WidgetTickScheduler.schedule(app)
                } finally {
                    pending?.finish()
                }
            }
        }
    }
}
