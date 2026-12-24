package com.example.prayer.alerts

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.example.receiver.NotificationActionReceiver
import com.example.utils.PrayerTrackerStore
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
 * 4.0.1, from his reports:
 * - the iqama bell must offer «تم أداء الصلاة» and mark the prayer when it is tapped;
 * - auto-DND must switch itself off 10 minutes after the iqama, must not touch a mode the user set
 *   by hand, and must still end after a reboot swallowed the alarm.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DndAndDoneActionTest {

    private val app: Context get() = RuntimeEnvironment.getApplication()
    private fun nm() = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before
    fun setUp() {
        app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().putString("language", "ar").commit()
        for (p in 0..5) PrayerAlertStore.setEnabled(app, p, true)
        shadowOf(nm()).setNotificationPolicyAccessGranted(true)
    }

    private fun fire(prayer: Int, kind: Int) {
        val i = Intent(app, PrayerAlertReceiver::class.java)
            .putExtra(PrayerAlertScheduler.EXTRA_PRAYER, prayer)
            .putExtra(PrayerAlertScheduler.EXTRA_KIND, kind)
            .putExtra(PrayerAlertScheduler.EXTRA_AT, System.currentTimeMillis())
        try {
            PrayerAlertReceiver().onReceive(app, i)
        } catch (t: Throwable) {
            // AlarmManager work can be unavailable under Robolectric; the notification is already out.
        }
    }

    // The receiver posts from a background dispatcher now (goAsync), so wait for the effect.
    private fun posted(prefix: String): Notification = awaitNotification(nm(), prefix)

    @Test
    fun iqamaBellOffersTheDoneActionAndMarksThePrayer() {
        fire(4, PrayerAlertScheduler.KIND_IQAMA)
        val iqama = posted(PrayerAlertReceiver.IQAMA_CHANNEL)
        val doneLabel = com.example.ui.i18n.L10n.rtl("تم أداء الصلاة").toString()
        val done = iqama.actions?.firstOrNull { it.title?.toString() == doneLabel }
        assertNotNull(
            "the iqama bell must offer «تم أداء الصلاة»; actions = " +
                iqama.actions?.map { it.title?.toString() },
            done
        )
        val saved = shadowOf(done!!.actionIntent).savedIntent
        assertEquals(NotificationActionReceiver.ACTION_PRAYER_DONE, saved.action)
        val index = PrayerTrackerStore.trackerIndexOfAlert(4)
        assertEquals(index, saved.getIntExtra(NotificationActionReceiver.EXTRA_PRAYER, -1))

        // Tapping it is what the receiver sees: the prayer is recorded and the bell is taken down.
        NotificationActionReceiver().onReceive(app, saved)
        val date = saved.getStringExtra(NotificationActionReceiver.EXTRA_DATE)!!
        // The action receiver records the prayer on a background dispatcher now, so wait for it.
        awaitUntil("the prayer to be recorded as done") { PrayerTrackerStore.isDone(app, date, index) }
        awaitUntil("the iqama bell to be taken down once the prayer is marked") {
            shadowOf(nm()).allNotifications.none { it.channelId.startsWith(PrayerAlertReceiver.IQAMA_CHANNEL) }
        }
    }

    @Test
    fun dndSwitchesOffTenMinutesAfterTheIqama() {
        val adhan = 1_000_000_000_000L
        val gap = com.example.lockwidgets.PrayerPhase.iqamaMinutes(4) * 60000L
        assertEquals(
            "DND must end 10 minutes after the iqama, not at it",
            adhan + gap + 10 * 60000L,
            PrayerAlertScheduler.dndOffAt(app, 4, adhan)
        )
        assertTrue(
            "the off moment must be strictly after the iqama",
            PrayerAlertScheduler.dndOffAt(app, 4, adhan) > adhan + gap
        )
    }

    @Test
    fun autoDndSchedulesItsOffAlarm() {
        PrayerAlertStore.setAutoDnd(app, 4, true)
        try {
            PrayerAlertScheduler.scheduleAll(app)
        } catch (t: Throwable) {
            throw AssertionError("scheduling failed under Robolectric: $t")
        }
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarms = shadowOf(am).scheduledAlarms
        val off = alarms.filter {
            val i = shadowOf(it.operation).savedIntent
            i.getIntExtra(PrayerAlertScheduler.EXTRA_KIND, -1) == PrayerAlertScheduler.KIND_DND_OFF &&
                i.getIntExtra(PrayerAlertScheduler.EXTRA_PRAYER, -1) == 4
        }
        assertTrue(
            "auto-DND must schedule its own switch-off alarm; alarms = " +
                alarms.map { shadowOf(it.operation).savedIntent.getIntExtra(PrayerAlertScheduler.EXTRA_KIND, -1) },
            off.isNotEmpty()
        )
    }

    @Test
    fun usersOwnDndChangeIsNeverTouched() {
        val offAt = System.currentTimeMillis() + 600_000L
        PrayerAlertReceiver.enableDnd(app, offAt)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, nm().currentInterruptionFilter)

        // The user picks their own mode in the middle of the window.
        nm().setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        PrayerAlertReceiver.restoreDnd(app)
        assertEquals(
            "a mode the user chose by hand must survive",
            NotificationManager.INTERRUPTION_FILTER_NONE, nm().currentInterruptionFilter
        )
        val p = app.getSharedPreferences(PrayerAlertReceiver.DND_PREFS, Context.MODE_PRIVATE)
        assertFalse("the app must stop claiming the silence", p.getBoolean(PrayerAlertReceiver.KEY_DND_BY_US, false))
    }

    @Test
    fun dndEndsAfterARebootEvenWhenTheAlarmIsGone() {
        val p = app.getSharedPreferences(PrayerAlertReceiver.DND_PREFS, Context.MODE_PRIVATE)
        p.edit()
            .putBoolean(PrayerAlertReceiver.KEY_DND_BY_US, true)
            .putInt(PrayerAlertReceiver.KEY_DND_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)
            .putLong(PrayerAlertReceiver.KEY_DND_OFF_AT, System.currentTimeMillis() - 60_000L)
            .commit()
        nm().setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)

        // What the app does on boot.
        PrayerAlertScheduler.scheduleAll(app)

        assertFalse(
            "an off moment that passed while the phone was off must be honoured",
            p.getBoolean(PrayerAlertReceiver.KEY_DND_BY_US, false)
        )
        assertEquals(
            NotificationManager.INTERRUPTION_FILTER_ALL, nm().currentInterruptionFilter
        )
    }

    @Test
    fun duplicateEnableDndDoesNotOverwriteOriginalFilter() {
        nm().setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        val offAt = System.currentTimeMillis() + 600_000L
        PrayerAlertReceiver.enableDnd(app, offAt, 4)
        // Second call while already in PRIORITY must keep KEY_DND_PREV == ALL.
        PrayerAlertReceiver.enableDnd(app, offAt + 60_000L, 4)
        PrayerAlertReceiver.restoreDnd(app)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm().currentInterruptionFilter)
    }

    @Test
    fun silentAndVibrateOnlyChannelsExplicitlyClearSound() {
        val ch = android.app.NotificationChannel("test_silent_410", "Silent", NotificationManager.IMPORTANCE_HIGH)
        val vibId = com.example.utils.NotifPrefs.configureChannel(app, nm(), ch, "", vib = true, vibOnly = true)
        assertEquals("vibrate-only channel must have null sound", null, nm().getNotificationChannel(vibId)?.sound)

        val silId = com.example.utils.NotifPrefs.configureChannel(app, nm(), ch, "", vib = false, vibOnly = false)
        assertEquals("silent channel must have null sound", null, nm().getNotificationChannel(silId)?.sound)
    }
}
