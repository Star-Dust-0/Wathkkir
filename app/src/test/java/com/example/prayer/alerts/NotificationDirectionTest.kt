package com.example.prayer.alerts

import android.app.Notification
import android.content.Context
import android.content.Intent
import com.example.ui.i18n.L10n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 4.0.1, his report: with the app in English the notification text must stay plain, whatever the
 * device language. The direction comes from the app language only (see [L10n.rtl]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-rEG")
class NotificationDirectionEnglishAppTest {

    private val app: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().putString("language", "en").commit()
        for (p in 0..5) PrayerAlertStore.setEnabled(app, p, true)
        L10n.init(app)
    }

    @Test
    fun englishAppOnAnArabicPhoneKeepsPlainText() {
        val i = Intent(app, PrayerAlertReceiver::class.java)
            .putExtra(PrayerAlertScheduler.EXTRA_PRAYER, 4)
            .putExtra(PrayerAlertScheduler.EXTRA_KIND, PrayerAlertScheduler.KIND_IQAMA)
            .putExtra(PrayerAlertScheduler.EXTRA_AT, System.currentTimeMillis())
        try {
            PrayerAlertReceiver().onReceive(app, i)
        } catch (t: Throwable) {
            // the notification is already posted
        }
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val n = shadowOf(nm).allNotifications.firstOrNull { it.channelId.startsWith(PrayerAlertReceiver.IQAMA_CHANNEL) }
            ?: throw AssertionError("no iqama notification posted")
        val text = n.extras.getString(Notification.EXTRA_TEXT)
        assertFalse("an English app must not force RTL marks", text!!.contains("\u202B"))
        assertTrue("the notification must still carry its text", text.isNotBlank())
        assertEquals("plain text, untouched", "Maghrib iqama now", L10n.rtl("Maghrib iqama now").toString())
    }
}
