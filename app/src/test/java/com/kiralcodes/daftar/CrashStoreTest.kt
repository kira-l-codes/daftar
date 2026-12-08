package com.kiralcodes.daftar

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The saved report file and the crash-screen loop guard, on a real (Robolectric) context. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashStoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun saveLoadClear() {
        assertNull(CrashStore.load(context))
        CrashStore.save(context, "Daftar crash report\nApp: 1.16.0 (27)")
        assertEquals("Daftar crash report\nApp: 1.16.0 (27)", CrashStore.load(context))
        CrashStore.clear(context)
        assertNull(CrashStore.load(context))
    }

    @Test fun blankReportReadsAsMissing() {
        CrashStore.save(context, "   ")
        assertNull(CrashStore.load(context))
        CrashStore.clear(context)
    }

    @Test fun loopGuardAllowsThreeThenStops() {
        val now = 1_000_000L
        assertTrue(CrashStore.recordCrash(context, now - 20_000))
        assertTrue(CrashStore.recordCrash(context, now - 10_000))
        assertTrue(CrashStore.recordCrash(context, now))
        assertFalse(CrashStore.recordCrash(context, now + 1_000))
        // After the window passes it opens again.
        assertTrue(CrashStore.recordCrash(context, now + 5 * 60_000))
    }
}
