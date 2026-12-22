package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.lockwidgets.LockWidgets

class FaceWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REQUEST) {
            val pageId = intent.getStringExtra("pageId")
            if (pageId != null) {
                val pending = goAsync()
                LockWidgets.widgetExecutor.execute {
                    try {
                        WidgetUpdater.pushFaceWidget(context.applicationContext, pageId)
                    } catch (t: Throwable) {
                        android.util.Log.w("FaceWidgetReceiver", "face widget update failed", t)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REQUEST = "com.samsung.android.intent.action.REQUEST_SERVICEBOX_REMOTEVIEWS"
        const val ACTION_RESPONSE = "com.samsung.android.intent.action.RESPONSE_SERVICEBOX_REMOTEVIEWS"
        const val PAGE_ID_PRAYER = "wathakker_prayer"
    }
}
