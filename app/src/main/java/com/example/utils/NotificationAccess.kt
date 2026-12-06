package com.example.utils

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
 *
 * 4.0.1 (his report from an Honor phone): opening that page flashed a black screen and dropped back
 * into the app. Every candidate page is now resolved before it is launched, so a page this device
 * does not have is skipped instead of being started into nothing, and Huawei/Honor get their own
 * system-manager route before the generic ones.
 */
object NotificationAccess {

    /** System managers that ship their own DND page on Huawei and Honor phones. */
    private val OEM_PACKAGES = listOf("com.hihonor.systemmanager", "com.huawei.systemmanager")

    /** Is the app allowed to change the interruption filter? */
    fun granted(c: Context): Boolean = try {
        val nm = c.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.isNotificationPolicyAccessGranted
    } catch (t: Throwable) {
        android.util.Log.w("NotificationAccess", "state unavailable", t)
        false
    }

    /**
     * Opens the system page for this app's own toggle, and falls back page by page when the device
     * does not have the previous one: the app's own policy page (API 30+), the DND access list, the
     * Huawei/Honor system-manager route, the app's notification settings, and finally the app's info
     * page. Returns true when a page was actually opened. Never throws, and never opens a page that
     * cannot be resolved - that is what produced the black flash.
     */
    fun open(c: Context): Boolean {
        // The alert channels have to exist before a notification settings page can show them.
        try {
            com.example.prayer.alerts.PrayerAlertReceiver.refreshChannels(c.applicationContext)
        } catch (t: Throwable) {
            android.util.Log.w("NotificationAccess", "channel refresh failed", t)
        }
        val pkg = c.packageName
        val oem = oemPackages(c)
        val pages = ArrayList<Intent>()
        // The per-app policy page is the shortest route, but on the Huawei/Honor builds he reported
        // it is the one that lands on a black screen, so there the system-manager route is tried first.
        if (oem.isEmpty() && Build.VERSION.SDK_INT >= 30) {
            // The per-app page. The action constant is not in the public SDK, so the string is used.
            pages.add(
                Intent("android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS")
                    .setData(Uri.parse("package:$pkg"))
                    .putExtra("android.provider.extra.APP_PACKAGE", pkg)
            )
        }
        pages.add(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        for (o in oem) {
            // Only opens when that system manager really handles the action: an OEM package name is
            // not proof that this device has the page.
            pages.add(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).setPackage(o))
        }
        pages.add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        pages.add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
        for (i in pages) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!resolves(c, i)) {
                android.util.Log.i("NotificationAccess", "page not on this device: ${i.action} ${i.`package` ?: ""}")
                continue
            }
            try {
                c.startActivity(i)
                android.util.Log.i("NotificationAccess", "opened ${i.action} ${i.`package` ?: ""}")
                return true
            } catch (t: Throwable) {
                android.util.Log.w("NotificationAccess", "page unavailable: ${i.action}", t)
            }
        }
        return false
    }

    /** Does this device have an activity for that page? */
    private fun resolves(c: Context, i: Intent): Boolean = try {
        c.packageManager.queryIntentActivities(i, 0).isNotEmpty()
    } catch (t: Throwable) {
        android.util.Log.w("NotificationAccess", "could not resolve ${i.action}", t)
        false
    }

    /** The Huawei/Honor system managers that are actually installed here. */
    private fun oemPackages(c: Context): List<String> = OEM_PACKAGES.filter { p ->
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                c.packageManager.getPackageInfo(p, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                c.packageManager.getPackageInfo(p, 0)
            }
            true
        } catch (t: Throwable) {
            false
        }
    }
}
