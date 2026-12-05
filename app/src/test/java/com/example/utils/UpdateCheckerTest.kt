package com.example.utils

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateCheckerTest {
    @Test
    fun versionsCompareNumerically() {
        assertTrue(UpdateChecker.newer("3.7.1", "3.7"))
        assertTrue(UpdateChecker.newer("3.10", "3.9"))
        assertTrue(UpdateChecker.newer("4.0", "3.7.1"))
        assertFalse(UpdateChecker.newer("3.7", "3.7"))
        assertFalse(UpdateChecker.newer("3.7.0", "3.7"))
        assertFalse(UpdateChecker.newer("3.6.9", "3.7"))
    }

    @Test
    fun phoneVersionComesFromThePhoneApkName() {
        val r = JSONObject("""{"tag_name":"release-04.12.2026","assets":[{"name":"Wathkkir-watch-1.2.1.apk"},{"name":"Wathkkir-phone-3.7.1.apk"}]}""")
        assertEquals("3.7.1", UpdateChecker.phoneVersion(r))
        assertNull(UpdateChecker.phoneVersion(JSONObject("""{"assets":[{"name":"Wathkkir-watch-1.2.1.apk"}]}""")))
        assertNull(UpdateChecker.phoneVersion(JSONObject("""{"tag_name":"x"}""")))
    }

    @Test
    fun nothingRunsWithoutPermission() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        c.getSharedPreferences("update_prefs", 0).edit().clear().commit()
        UpdateChecker.init(c)
        assertFalse(UpdateChecker.allowed)
        UpdateChecker.manualCheck(c); UpdateChecker.autoCheck(c)
        assertTrue(UpdateChecker.state is UpdateChecker.State.Idle)
    }
}
