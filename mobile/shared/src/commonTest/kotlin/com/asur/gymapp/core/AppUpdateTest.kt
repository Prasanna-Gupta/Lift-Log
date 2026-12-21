package com.asur.gymapp.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppUpdateTest {

    @Test
    fun parsesVersionsWithOrWithoutV() {
        assertEquals(listOf(1, 2, 3), parseVersion("v1.2.3"))
        assertEquals(listOf(1, 2, 3), parseVersion("1.2.3"))
        assertEquals(listOf(1, 4, 0), parseVersion("1.4"))
        assertNull(parseVersion("1"))
        assertNull(parseVersion("1.2.3.4"))
        assertNull(parseVersion("latest"))
        assertNull(parseVersion("1.2.x"))
    }

    @Test
    fun comparesEachPartAsANumber() {
        assertTrue(isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(isNewerVersion("1.10.0", "1.9.9"))
        assertTrue(isNewerVersion("v2.0", "1.99.99"))
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(isNewerVersion("nightly", "1.0.0"))
        assertFalse(isNewerVersion("1.0.1", "0.0.0-dev"))
    }

    @Test
    fun picksTheApkAssetFromALatestRelease() {
        val body = """
            {"tag_name":"v1.0.1","draft":false,"prerelease":false,
             "html_url":"https://github.com/o/r/releases/tag/v1.0.1",
             "assets":[
               {"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
               {"name":"KineZen-1.0.1.apk","browser_download_url":"https://x/KineZen-1.0.1.apk"}
             ]}
        """.trimIndent()
        assertEquals(AppRelease("1.0.1", "https://x/KineZen-1.0.1.apk"), parseLatestRelease(body))
    }

    @Test
    fun fallsBackToTheReleasePageWithoutAnApk() {
        val body = """{"tag_name":"1.2","html_url":"https://github.com/o/r/releases/tag/1.2","assets":[]}"""
        assertEquals(AppRelease("1.2.0", "https://github.com/o/r/releases/tag/1.2"), parseLatestRelease(body))
    }

    @Test
    fun ignoresDraftsPreReleasesBadTagsAndJunk() {
        assertNull(parseLatestRelease("""{"tag_name":"v9.0.0","draft":true,"html_url":"u"}"""))
        assertNull(parseLatestRelease("""{"tag_name":"v9.0.0","prerelease":true,"html_url":"u"}"""))
        assertNull(parseLatestRelease("""{"tag_name":"beta","html_url":"u"}"""))
        assertNull(parseLatestRelease("""{"message":"Not Found"}"""))
        assertNull(parseLatestRelease("not json"))
    }
}
