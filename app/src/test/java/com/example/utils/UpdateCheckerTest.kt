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

    @Test
    fun assetCarriesDirectLinkSizeAndSha() {
        val sha = "3f13d8b1ba37d881ecc11294e96a289ea31f87c8e62bc18a40a953a7fcee131d"
        val r = JSONObject("""{"assets":[{"name":"Wathkkir-watch-1.2.1.apk"},{"name":"Wathkkir-phone-3.8.apk","size":123,"digest":"sha256:$sha","browser_download_url":"https://github.com/Star-Dust-0/Wathkkir/releases/download/x/Wathkkir-phone-3.8.apk"}]}""")
        val a = UpdateChecker.phoneAsset(r)!!
        assertEquals("3.8", a.version); assertEquals(123L, a.size); assertEquals(sha, a.sha256)
        assertTrue(a.url.startsWith("https://github.com/"))
    }

    @Test
    fun onlyGithubHttpsLinksAreDownloaded() {
        assertFalse(UpdateChecker.safeUrl("https://github.com/a/b/c.apk"))
        assertTrue(UpdateChecker.safeUrl("https://github.com/Star-Dust-0/Wathkkir/releases/download/release-12.12.2026/Wathkkir-phone-4.2.0.apk"))
        assertTrue(UpdateChecker.safeUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(UpdateChecker.safeUrl("https://release-assets.githubusercontent.com/x"))
        assertFalse(UpdateChecker.safeUrl("https://raw.githubusercontent.com/Star-Dust-0/Wathkkir/main/a.apk"))
        assertFalse(UpdateChecker.safeUrl("http://github.com/a.apk"))
        assertFalse(UpdateChecker.safeUrl("https://evil.example/github.com"))
        assertFalse(UpdateChecker.safeUrl("https://githubusercontent.com.evil.example/x"))
        val bad = JSONObject("""{"assets":[{"name":"Wathkkir-phone-3.8.apk","browser_download_url":"https://evil.example/a.apk"}]}""")
        assertNull(UpdateChecker.phoneAsset(bad))
    }
}
