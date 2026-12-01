package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class UpdateTest {
    private val apk = "https://github.com/kira-l-codes/daftar/releases/download/v1.2.0/app-release.apk"

    private fun release(tag: String = "v1.2.0", body: String = "\"- A\\n- B\"", assetName: String = "app-release.apk", url: String = apk, extra: String = "", digest: String = "\"digest\":\"sha256:ABCDEF\",") =
        """{"tag_name":"$tag","body":$body,$extra"assets":[{"name":"01-list.png","browser_download_url":"https://github.com/x/y.png"},
           {"name":"$assetName",$digest"size":1526784,"browser_download_url":"$url"}]}"""

    @Test fun versionsCompareNumerically() {
        assertTrue(UpdateLogic.isNewer("v1.2.0", "1.1.0"))
        assertTrue(UpdateLogic.isNewer("1.10.0", "1.9.9"))
        assertTrue(UpdateLogic.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateLogic.isNewer("1.2.0", "1.2.0"))
        assertFalse(UpdateLogic.isNewer("1.2", "1.2.0"))
        assertFalse(UpdateLogic.isNewer("1.1.9", "1.2.0"))
    }

    @Test fun garbageVersionsNeverOfferAnUpdate() {
        assertFalse(UpdateLogic.isNewer("latest", "1.2.0"))
        assertFalse(UpdateLogic.isNewer("1.3.0-beta", "1.2.0"))
        assertFalse(UpdateLogic.isNewer("", "1.2.0"))
        assertFalse(UpdateLogic.isNewer("9.9.9", "dev"))
        assertNull(UpdateLogic.parseVersion("1.2.3.4.5"))
        assertNull(UpdateLogic.parseVersion("1..2"))
    }

    @Test fun checksOnEveryOpenButNotWithinAFewMinutes() {
        val gap = UpdateLogic.MIN_GAP_MS
        assertTrue(UpdateLogic.due(0, 1000))
        assertFalse(UpdateLogic.due(1000, 1000 + gap - 1))
        assertTrue(UpdateLogic.due(1000, 1000 + gap))
        assertTrue(UpdateLogic.due(5000, 1000))
    }

    @Test fun readsAReleaseWithAnApk() {
        val info = UpdateLogic.parseRelease(release())!!
        assertEquals("1.2.0", info.version)
        assertEquals(apk, info.apkUrl)
        assertEquals(1526784L, info.size)
        assertEquals("abcdef", info.sha256)
        assertEquals(listOf("A", "B"), UpdateLogic.notesLines(info.notes))
    }

    @Test fun releaseWithoutDigestOrNotesStillReads() {
        val info = UpdateLogic.parseRelease(release(body = "null", digest = ""))!!
        assertNull(info.sha256)
        assertEquals("", info.notes)
        assertTrue(UpdateLogic.notesLines(info.notes).isEmpty())
    }

    @Test fun refusesReleasesItShouldNotUse() {
        assertNull(UpdateLogic.parseRelease(release(assetName = "other.apk")))
        assertNull(UpdateLogic.parseRelease(release(url = "https://example.com/app-release.apk")))
        assertNull(UpdateLogic.parseRelease(release(url = "http://github.com/kira-l-codes/daftar/releases/download/v1.2.0/app-release.apk")))
        assertNull(UpdateLogic.parseRelease(release(tag = "nightly")))
        assertNull(UpdateLogic.parseRelease(release(extra = "\"draft\":true,")))
        assertNull(UpdateLogic.parseRelease(release(extra = "\"prerelease\":true,")))
        assertNull(UpdateLogic.parseRelease("not json"))
        assertNull(UpdateLogic.parseRelease("{}"))
    }

    @Test fun notesFallBackToPlainLines() {
        assertEquals(listOf("Fixes a bug"), UpdateLogic.notesLines("## 1.2.0\n\nFixes a bug\n"))
        assertEquals(6, UpdateLogic.notesLines((1..9).joinToString("\n") { "- item $it" }).size)
    }

    @Test fun progressText() {
        assertEquals("0.8 / 1.5 MB", UpdateLogic.progressText(838_861, 1_526_784))
        assertEquals("0.0 MB", UpdateLogic.progressText(0, 0))
        assertEquals(0.5f, UpdateLogic.fraction(50, 100), 0.0001f)
        assertEquals(0f, UpdateLogic.fraction(5, 0), 0f)
        assertEquals(1f, UpdateLogic.fraction(500, 100), 0f)
    }

    @Test fun lastCheckedText() {
        val zone = ZoneId.of("UTC")
        val now = LocalDateTime.of(2026, 11, 28, 16, 40)
        fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()
        assertEquals("لم يتم بعد", UpdateLogic.lastCheckedText(0, now, zone))
        assertEquals("اليوم، 09:41", UpdateLogic.lastCheckedText(ms(2026, 11, 28, 9, 41), now, zone))
        assertEquals("2026-11-27، 23:05", UpdateLogic.lastCheckedText(ms(2026, 11, 27, 23, 5), now, zone))
    }

    @Test fun wordsMatchTheDesign() {
        assertEquals("النسخة 1.2.0 جاهزة", UpdateStrings.available("1.2.0"))
        assertEquals("جاري التنزيل 0.8 / 1.5 MB", UpdateStrings.downloading(838_861, 1_526_784))
    }
}
