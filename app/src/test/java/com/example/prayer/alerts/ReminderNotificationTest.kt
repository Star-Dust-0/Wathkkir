package com.example.prayer.alerts

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 4.0.1, from his report: the pre-adhan reminder said «تقترب المغرب (بعد 10 دقيقة)» - a broken
 * sentence carrying a frozen minute count - and it rang the adhan recording because it was posted
 * on the adhan bell's channel. The reminder must now read «اقتربت صلاة المغرب» with no minutes, and
 * it must ring a notification tone. The iqama bell is checked the same way, and the adhan bell must
 * keep its own channel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderNotificationTest {

    private val app: Context get() = RuntimeEnvironment.getApplication()
    private fun nm() = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before
    fun setUp() {
        app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().putString("language", "ar").commit()
        // Default alert mode and default tone: the channel then has no explicit sound, which is the
        // system notification tone. A channel that carries a recording has a non-null sound.
        app.getSharedPreferences("notif_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        for (p in 0..5) PrayerAlertStore.setEnabled(app, p, true)
    }

    /** Fires one bell. The reschedule in onReceive's finally block is not what this test checks. */
    private fun fire(prayer: Int, kind: Int, at: Long) {
        val i = Intent(app, PrayerAlertReceiver::class.java)
            .putExtra(PrayerAlertScheduler.EXTRA_PRAYER, prayer)
            .putExtra(PrayerAlertScheduler.EXTRA_KIND, kind)
            .putExtra(PrayerAlertScheduler.EXTRA_AT, at)
        try {
            PrayerAlertReceiver().onReceive(app, i)
        } catch (t: Throwable) {
            // AlarmManager scheduling can be unavailable under Robolectric; the notification is
            // already posted by then, and that is what these assertions read.
        }
    }

    private fun posted(channelPrefix: String): Notification =
        shadowOf(nm()).allNotifications.firstOrNull { it.channelId.startsWith(channelPrefix) }
            ?: throw AssertionError("no notification posted on a channel starting with $channelPrefix")

    @Test
    fun reminderSaysTheApproachingSentenceWithoutMinutes() {
        fire(4, PrayerAlertScheduler.KIND_EARLY, System.currentTimeMillis() + 10 * 60_000L)
        val text = posted(PrayerAlertReceiver.EARLY_CHANNEL).extras.getString(Notification.EXTRA_TEXT)
        assertEquals("اقتربت صلاة المغرب", text)
        assertFalse("the frozen minutes must be gone", text!!.contains("بعد"))
        assertFalse("no digit belongs in the reminder text", Regex("\\d").containsMatchIn(text))
    }

    @Test
    fun reminderUsesItsOwnChannelAndNeverTheAdhanRecording() {
        fire(4, PrayerAlertScheduler.KIND_EARLY, System.currentTimeMillis() + 10 * 60_000L)
        fire(4, PrayerAlertScheduler.KIND_ADHAN, System.currentTimeMillis())
        val reminder = posted(PrayerAlertReceiver.EARLY_CHANNEL)
        val adhan = posted(PrayerAlertReceiver.ALERT_CHANNEL)
        assertTrue("the reminder must not share the adhan bell's channel", reminder.channelId != adhan.channelId)
        val reminderChannel = nm().getNotificationChannel(reminder.channelId)
        assertNotNull("the reminder channel was not created", reminderChannel)
        // No explicit sound = the phone's notification tone. The adhan bell keeps a recording, so a
        // regression back onto the adhan channel would show up here as a non-null sound.
        assertNull("the reminder must ring a notification tone, not an adhan recording", reminderChannel.sound)
        val adhanChannel = nm().getNotificationChannel(adhan.channelId)
        assertNotNull("the adhan channel was not created", adhanChannel)
        assertNotNull("the adhan bell must keep its own recording", adhanChannel.sound)
    }

    @Test
    fun iqamaBellAlsoRingsANotificationTone() {
        fire(4, PrayerAlertScheduler.KIND_IQAMA, System.currentTimeMillis())
        val iqama = posted(PrayerAlertReceiver.IQAMA_CHANNEL)
        assertTrue(iqama.channelId != PrayerAlertReceiver.ALERT_CHANNEL)
        val channel = nm().getNotificationChannel(iqama.channelId)
        assertNotNull("the iqama channel was not created", channel)
        assertNull("the iqama bell must not ring an adhan recording", channel.sound)
    }

    @Test
    fun adhanBellKeepsTheAdhanChannel() {
        fire(4, PrayerAlertScheduler.KIND_ADHAN, System.currentTimeMillis())
        val adhan = posted(PrayerAlertReceiver.ALERT_CHANNEL)
        assertEquals(PrayerAlertReceiver.ALERT_CHANNEL, adhan.channelId)
        assertEquals("المغرب", adhan.extras.getString(Notification.EXTRA_TITLE))
    }
}
