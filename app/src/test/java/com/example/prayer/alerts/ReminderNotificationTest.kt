package com.example.prayer.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 4.0.1, from his report. Three things are pinned here:
 *
 * 1. The pre-adhan reminder said «تقترب المغرب (بعد 10 دقيقة)»: a broken sentence carrying a frozen
 *    minute count. It now reads «اقتربت صلاة المغرب» with no minutes, and the live countdown is the
 *    notification's own chronometer, which ticks on its own.
 * 2. That reminder rang the adhan recording, because it was posted on the adhan bell's channel. It
 *    now has its own channel that carries the app's notification tone.
 * 3. The iqama bell and the "exact alarm denied" app notice had the same fault; both are checked here.
 *
 * The adhan bell must keep its own channel and its own recording.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderNotificationTest {

    private val app: Context get() = RuntimeEnvironment.getApplication()
    private fun nm() = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before
    fun setUp() {
        app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().putString("language", "ar").commit()
        for (p in 0..5) PrayerAlertStore.setEnabled(app, p, true)
        shadowOf(nm()).setNotificationPolicyAccessGranted(true)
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

    /**
     * The requirement is "a notification tone, never an adhan recording". An adhan recording is an
     * app asset/file URI; the app's own notification tone is either no explicit sound (the phone's
     * tone) or a system/media ringtone URI. This fails on anything that points at an adhan file.
     */
    private fun assertNoAdhanRecording(ch: NotificationChannel, what: String) {
        val sound = ch.sound?.toString()
        val looksLikeAdhan = sound != null && (
            sound.contains("/raw/") || sound.contains("adhan", ignoreCase = true) ||
                sound.contains(".mkv", ignoreCase = true) || sound.contains("/assets/")
            )
        assertFalse(
            "$what must ring a notification tone, not an adhan recording (channel=${ch.id}, sound=$sound)",
            looksLikeAdhan
        )
    }

    @Test
    fun reminderSaysTheApproachingSentenceWithoutMinutes() {
        val at = System.currentTimeMillis() + 10 * 60_000L
        fire(4, PrayerAlertScheduler.KIND_EARLY, at)
        val reminder = posted(PrayerAlertReceiver.EARLY_CHANNEL)
        val text = reminder.extras.getString(Notification.EXTRA_TEXT)
        // Arabic app text is isolated for RTL (his report: it laid out left-to-right on an
        // English phone), so the notification carries RLE...PDF around it.
        assertEquals(com.example.ui.i18n.L10n.rtl("اقتربت صلاة المغرب").toString(), text)
        assertTrue("the reminder text must be RTL-isolated", text!!.startsWith("\u202B") && text.endsWith("\u202C"))
        assertFalse("the frozen minutes must be gone", text!!.contains("بعد"))
        assertFalse("no digit belongs in the reminder text", Regex("\\d").containsMatchIn(text))
        // The countdown is the notification's own chronometer: it counts down to the adhan and ticks
        // by itself, so no minute value is ever frozen into the text.
        assertTrue(
            "the reminder must count down with the notification chronometer",
            reminder.extras.getBoolean(NotificationCompat.EXTRA_SHOW_CHRONOMETER, false)
        )
        assertTrue(
            "the chronometer must count down, not up",
            reminder.extras.getBoolean(NotificationCompat.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        )
        assertEquals(at, reminder.`when`)
    }

    @Test
    fun reminderUsesItsOwnChannelAndNeverTheAdhanRecording() {
        fire(4, PrayerAlertScheduler.KIND_EARLY, System.currentTimeMillis() + 10 * 60_000L)
        // Read the reminder before the adhan bell fires: the adhan notification replaces it.
        val reminder = posted(PrayerAlertReceiver.EARLY_CHANNEL)
        assertEquals(
            "the reminder must post on its own channel, not the adhan bell's",
            PrayerAlertReceiver.EARLY_CHANNEL, reminder.channelId
        )
        assertTrue(
            "the reminder channel must not be the adhan channel",
            !reminder.channelId.startsWith(PrayerAlertReceiver.ALERT_CHANNEL)
        )
        val reminderChannel = nm().getNotificationChannel(reminder.channelId)
        assertNotNull("the reminder channel was not created", reminderChannel)
        assertNoAdhanRecording(reminderChannel, "the pre-adhan reminder channel")
        assertFalse(
            "the pre-adhan reminder must not break a silence the user chose",
            reminderChannel.canBypassDnd()
        )

        // The adhan bell keeps the adhan channel, and it takes the reminder's place.
        fire(4, PrayerAlertScheduler.KIND_ADHAN, System.currentTimeMillis())
        val adhan = posted(PrayerAlertReceiver.ALERT_CHANNEL)
        // The adhan channel carries the recording, so its id is the base plus a variant suffix;
        // startsWith is the honest check (the release build ships the adhan files, CI does not).
        assertTrue(
            "the adhan bell must post on the adhan channel",
            adhan.channelId.startsWith(PrayerAlertReceiver.ALERT_CHANNEL)
        )
        assertTrue(
            "the adhan bell must replace the reminder it follows",
            shadowOf(nm()).allNotifications.none { it.channelId.startsWith(PrayerAlertReceiver.EARLY_CHANNEL) }
        )
    }

    @Test
    fun iqamaBellAlsoRingsANotificationTone() {
        fire(4, PrayerAlertScheduler.KIND_IQAMA, System.currentTimeMillis())
        val iqama = posted(PrayerAlertReceiver.IQAMA_CHANNEL)
        assertTrue(iqama.channelId != PrayerAlertReceiver.ALERT_CHANNEL)
        assertFalse(iqama.channelId.startsWith(PrayerAlertReceiver.ALERT_CHANNEL))
        val channel = nm().getNotificationChannel(iqama.channelId)
        assertNotNull("the iqama channel was not created", channel)
        assertNoAdhanRecording(channel, "the iqama bell channel")
        assertTrue(
            "with the DND access granted, the iqama bell must break through DND",
            channel.canBypassDnd()
        )
    }

    @Test
    fun adhanBellKeepsTheAdhanChannel() {
        fire(4, PrayerAlertScheduler.KIND_ADHAN, System.currentTimeMillis())
        val adhan = posted(PrayerAlertReceiver.ALERT_CHANNEL)
        assertTrue(
            "the adhan bell must keep its own channel",
            adhan.channelId.startsWith(PrayerAlertReceiver.ALERT_CHANNEL)
        )
        assertEquals(com.example.ui.i18n.L10n.rtl("المغرب").toString(), adhan.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun exactAlarmNoticeUsesTheNoticesChannelNotTheAdhanBell() {
        PrayerAlertScheduler.notifyExactAlarmDenied(app)
        val notice = shadowOf(nm()).allNotifications.firstOrNull { it.channelId.startsWith(PrayerAlertScheduler.NOTICE_CHANNEL) }
            ?: throw AssertionError(
                "the exact-alarm notice did not post on ${PrayerAlertScheduler.NOTICE_CHANNEL}; " +
                    "posted channels = " + shadowOf(nm()).allNotifications.map { it.channelId }
            )
        assertFalse(
            "an app notice must not ride the adhan bell's channel",
            notice.channelId.startsWith(PrayerAlertReceiver.ALERT_CHANNEL)
        )
        val channel = nm().getNotificationChannel(notice.channelId)
        assertNotNull("the notices channel was not created", channel)
        assertEquals(
            "an app notice is not an alarm: default importance, not the bell's high importance",
            NotificationManager.IMPORTANCE_DEFAULT, channel.importance
        )
        assertNoAdhanRecording(channel, "the app notices channel")
    }
}
