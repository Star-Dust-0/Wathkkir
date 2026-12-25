package com.wathakker.wear

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.4: the watch update check reads the release payload, so the three pieces that decide what gets
 * downloaded are pinned here: which asset is the watch APK, which URLs may be fetched, and how
 * versions compare.
 */
class WearUpdaterTest {
    private val sha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    private val url = "https://github.com/Star-Dust-0/Wathkkir/releases/download/release-4.2.5-watch-2.1.4/Wathkkir-watch-2.1.4.apk"

    @Test
    fun watchVersionComesFromTheWatchApkName() {
        val r = JSONObject(
            """{"tag_name":"release-4.2.5-watch-2.1.4","assets":[
              {"name":"Wathkkir-phone-4.2.5.apk","browser_download_url":"https://github.com/Star-Dust-0/Wathkkir/releases/download/release-4.2.5-watch-2.1.4/Wathkkir-phone-4.2.5.apk","size":2860291},
              {"name":"Wathkkir-watch-2.1.4.apk","browser_download_url":"$url","size":1234,"digest":"sha256:$sha"}]}"""
        )
        val a = WearUpdater.watchAsset(r)
        assertEquals("2.1.4", a!!.version)
        assertEquals(url, a.url)
        assertEquals(1234L, a.size)
        assertEquals(sha, a.sha256)
    }

    @Test
    fun aReleaseWithoutAWatchApkYieldsNothing() {
        assertNull(WearUpdater.watchAsset(JSONObject("""{"assets":[{"name":"Wathkkir-phone-4.2.5.apk","browser_download_url":"https://github.com/Star-Dust-0/Wathkkir/releases/download/release-4.2.5/Wathkkir-phone-4.2.5.apk"}]}""")))
        assertNull(WearUpdater.watchAsset(JSONObject("""{"tag_name":"x"}""")))
        // A name that only looks like a watch APK is not one.
        assertNull(WearUpdater.watchAsset(JSONObject("""{"assets":[{"name":"Wathkkir-watch-2.1.4.apk.bak","browser_download_url":"$url"}]}""")))
    }

    @Test
    fun anAssetOnAnotherHostIsIgnored() {
        val r = JSONObject("""{"assets":[{"name":"Wathkkir-watch-2.1.4.apk","browser_download_url":"https://example.com/Wathkkir-watch-2.1.4.apk","digest":"sha256:$sha"}]}""")
        assertNull(WearUpdater.watchAsset(r))
    }

    @Test
    fun onlyThisReposReleaseHostsAreAllowed() {
        assertTrue(WearUpdater.safeUrl(url))
        assertTrue(WearUpdater.safeUrl("https://objects.githubusercontent.com/github-production-release-asset/x/y"))
        assertTrue(WearUpdater.safeUrl("https://release-assets.githubusercontent.com/github-production-release-asset/x/y"))
        assertFalse(WearUpdater.safeUrl("http://github.com/Star-Dust-0/Wathkkir/releases/download/t/x.apk"))
        assertFalse(WearUpdater.safeUrl("https://github.com/SomeOneElse/Wathkkir/releases/download/t/x.apk"))
        assertFalse(WearUpdater.safeUrl("https://github.com/Star-Dust-0/Wathkkir/raw/main/x.apk"))
        assertFalse(WearUpdater.safeUrl("https://objects.githubusercontent.com.evil.example/x.apk"))
        assertFalse(WearUpdater.safeUrl(""))
    }

    @Test
    fun aMissingOrMalformedDigestIsNotCarried() {
        val noDigest = WearUpdater.watchAsset(JSONObject("""{"assets":[{"name":"Wathkkir-watch-2.1.4.apk","browser_download_url":"$url"}]}"""))
        assertNull(noDigest!!.sha256)
        val short = WearUpdater.watchAsset(JSONObject("""{"assets":[{"name":"Wathkkir-watch-2.1.4.apk","browser_download_url":"$url","digest":"sha256:abc"}]}"""))
        assertNull(short!!.sha256)
    }

    @Test
    fun versionsCompareNumerically() {
        assertTrue(WearUpdater.newer("2.1.4", "2.1.3"))
        assertTrue(WearUpdater.newer("2.1.10", "2.1.9"))
        assertTrue(WearUpdater.newer("2.2", "2.1.9"))
        assertTrue(WearUpdater.newer("3.0", "2.9.9"))
        assertFalse(WearUpdater.newer("2.1.3", "2.1.3"))
        assertFalse(WearUpdater.newer("2.1.3.0", "2.1.3"))
        assertFalse(WearUpdater.newer("2.1.2", "2.1.3"))
        assertFalse(WearUpdater.newer("2.9", "2.10"))
    }
}
