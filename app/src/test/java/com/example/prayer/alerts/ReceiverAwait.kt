package com.example.prayer.alerts

import android.app.Notification
import android.app.NotificationManager
import org.robolectric.Shadows.shadowOf

/**
 * 4.2.5: PrayerAlertReceiver and NotificationActionReceiver now do their work behind goAsync() on a
 * background dispatcher, so neither the notification nor the database write is finished when
 * onReceive() returns. Tests wait for the effect instead of asserting on a race.
 */
internal fun awaitUntil(what: String, timeoutMs: Long = 5_000L, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return
        Thread.sleep(10L)
    }
    throw AssertionError("timed out waiting for $what")
}

internal fun awaitNotification(nm: NotificationManager, channelPrefix: String): Notification {
    var found: Notification? = null
    awaitUntil("a notification on a channel starting with $channelPrefix") {
        found = shadowOf(nm).allNotifications.firstOrNull { it.channelId.startsWith(channelPrefix) }
        found != null
    }
    return found!!
}
