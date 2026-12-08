package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** The crash report: only the error type, the app's frames, and version/device facts. Never user data. */
class CrashLogicTest {
    private val meta = CrashLogic.Meta("1.16.0", 27, "samsung SM-A525F", "14", 34, 1733755845000L, ZoneId.of("Asia/Beirut"))

    private fun error(message: String?, frames: Array<StackTraceElement>): Throwable =
        IllegalStateException(message).apply { stackTrace = frames }

    private fun appFrame(method: String = "onSave", line: Int = 123) =
        StackTraceElement("com.kiralcodes.daftar.FinanceKt", method, "Finance.kt", line)

    private fun osFrame() = StackTraceElement("android.app.ActivityThread", "main", "ActivityThread.java", 9000)

    @Test fun reportHasTheFactsAndNothingElse() {
        val e = error("الرصيد 50000 لعبد الرحمن", arrayOf(osFrame(), appFrame()))
        val r = CrashLogic.report(e, meta, "main")
        assertTrue(r.contains("App: 1.16.0 (27)"))
        assertTrue(r.contains("Device: samsung SM-A525F"))
        assertTrue(r.contains("Android: 14 (API 34)"))
        assertTrue(r.contains("Thread: main"))
        assertTrue(r.contains("java.lang.IllegalStateException"))
        assertTrue(r.contains("at com.kiralcodes.daftar.FinanceKt.onSave(Finance.kt:123)"))
        // Never the message: no names, no amounts, no user data.
        assertFalse(r.contains("الرصيد"))
        assertFalse(r.contains("50000"))
        assertFalse(r.contains("عبد"))
        // Library and Android frames are left out.
        assertFalse(r.contains("ActivityThread"))
    }

    @Test fun causesAreListedByNameOnly() {
        val cause = error("secret amount 12345", arrayOf(appFrame("decode", 55)))
        val e = IllegalStateException("top secret").apply {
            stackTrace = arrayOf(appFrame())
            initCause(cause)
        }
        val r = CrashLogic.report(e, meta, "main")
        assertTrue(r.contains("Caused by: java.lang.IllegalStateException"))
        assertTrue(r.contains("decode(Finance.kt:55)"))
        assertFalse(r.contains("secret"))
        assertFalse(r.contains("12345"))
    }

    @Test fun framesAreCapped() {
        val many = (1..200).map { appFrame("m$it", it) }.toTypedArray()
        val r = CrashLogic.report(error(null, many), meta, "main")
        assertEquals(40, r.lines().count { it.startsWith("    at ") })
        assertTrue(r.contains("m1("))
        assertFalse(r.contains("m200("))
    }

    @Test fun noAppFramesStillReports() {
        val r = CrashLogic.report(error(null, arrayOf(osFrame())), meta, "main")
        assertTrue(r.contains("java.lang.IllegalStateException"))
        assertFalse(r.contains("    at "))
    }

    @Test fun screenStopsOpeningInALoop() {
        val now = 1_000_000L
        assertTrue(CrashLogic.shouldShowScreen(listOf(now), now))
        assertTrue(CrashLogic.shouldShowScreen(listOf(now - 10_000, now), now))
        assertTrue(CrashLogic.shouldShowScreen(listOf(now - 20_000, now - 10_000, now), now))
        assertFalse(CrashLogic.shouldShowScreen(listOf(now - 30_000, now - 20_000, now - 10_000, now), now))
        // An old crash outside the window does not count.
        assertTrue(CrashLogic.shouldShowScreen(listOf(now - 600_000), now))
        assertEquals(listOf(now - 10_000, now), CrashLogic.recordCrash(listOf(now - 600_000, now - 10_000), now))
    }
}
