package com.example.utils

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * 4.0: the Do Not Disturb (notification policy) access the "auto silent during prayer" option needs.
 *
 * Before 4.0 the manifest never declared ACCESS_NOTIFICATION_POLICY, so the app was not eligible
 * for the DND access list at all: the user opened the system page from the prayer sheet and the app
 * was not in it, and the switch could never be turned on because isNotificationPolicyAccessGranted
 * stays false. The permission is declared now and this is the one place that reads it and opens the
 * right page.
 */
object NotificationAccess {
    /** Is the app allowed to change the interruption filter? */
    fun granted(c: Context): Boolean = try {
        val nm = c.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.isNotificationPolicyAccessGranted
    } catch (t: Throwable) {
        android.util.Log.w("NotificationAccess", "state unavailable", t)
        false
    }

    /**
     * Opens the system page for this app's own toggle, then falls back if that page does not exist:
     * the app's detail page (API 30+), the DND access list, the app's notification settings, and
     * finally the app's info page. Returns true when a page was opened.
     */
    fun open(c: Context): Boolean {
        // The alert channel has to exist before a notification settings page can show it.
        try { com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(c.applicationContext) } catch (t: Throwable) {
            android.util.Log.w("NotificationAccess", "channel refresh failed", t)
        }
        val pkg = c.packageName
        val pages = ArrayList<Intent>()
        if (Build.VERSION.SDK_INT >= 30) {
            // The per-app page. The action constant is not in the public SDK, so the string is used.
            pages.add(
                Intent("android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS")
                    .setData(Uri.parse("package:$pkg"))
                    .putExtra("android.provider.extra.APP_PACKAGE", pkg)
            )
        }
        pages.add(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        pages.add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        pages.add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
        for (i in pages) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                c.startActivity(i)
                android.util.Log.i("NotificationAccess", "opened ${i.action}")
                return true
            } catch (t: Throwable) {
                android.util.Log.w("NotificationAccess", "page unavailable: ${i.action}", t)
            }
        }
        return false
    }
}
