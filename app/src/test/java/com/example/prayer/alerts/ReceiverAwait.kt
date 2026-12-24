package com.example.prayer.alerts

import android.app.Notification
import android.app.NotificationManager
import org.robolectric.Shadows.shadowOf

/**
 * 4.2.5: PrayerAlertReceiver now does its work behind goAsync() on a background dispatcher, so the
 * notification is no longer posted by the time onReceive() returns. Tests wait for the effect
 * instead of asserting on a race.
 */
internal fun awaitNotification(nm: NotificationManager, channelPrefix: String): Notification {
    val deadline = System.currentTimeMillis() + 5_000L
    while (System.currentTimeMillis() < deadline) {
        shadowOf(nm).allNotifications.firstOrNull { it.channelId.startsWith(channelPrefix) }?.let { return it }
        Thread.sleep(10L)
    }
    throw AssertionError("no notification posted on a channel starting with $channelPrefix")
}
