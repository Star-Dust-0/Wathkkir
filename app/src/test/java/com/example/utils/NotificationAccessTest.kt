package com.example.utils

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 4.0.1, his report from an Honor phone: asking for the DND access flashed a black screen and dropped
 * back into the app. Every page is now resolved before it is opened, so a page that does not exist on
 * that device is skipped instead of being launched into nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationAccessTest {

    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Test
    fun noPageIsLaunchedWhenNothingResolves() {
        // A device with none of these settings pages: nothing is opened, so no black screen.
        assertFalse(NotificationAccess.open(app))
        assertNull("nothing may be launched", shadowOf(app).nextStartedActivity)
    }

    @Test
    fun theFirstPageThatResolvesIsTheOneThatOpens() {
        val policyList = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        shadowOf(app.packageManager).addResolveInfoForIntent(
            policyList,
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = "com.android.settings"
                    name = "com.android.settings.Settings\$NotificationPolicyAccessSettingsActivity"
                }
            }
        )
        assertTrue(NotificationAccess.open(app))
        val started = shadowOf(app).nextStartedActivity
        assertEquals(
            "the per-app detail page does not exist here, so the access list is the page to open",
            Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, started?.action
        )
    }
}
