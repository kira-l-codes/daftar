package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import androidx.test.core.app.ApplicationProvider

class LockTest {
    @Test fun pinsAreFourToEightDigits() {
        for (ok in listOf("1234", "123456", "12345678")) assertTrue(ok, LockLogic.validPin(ok))
        for (bad in listOf("", "123", "123456789", "12a4", "12 4", "١٢٣٤")) assertFalse(bad, LockLogic.validPin(bad))
    }

    @Test fun hashIsDeterministicAndSalted() {
        val s1 = LockLogic.newSalt()
        val s2 = LockLogic.newSalt()
        assertEquals(LockLogic.hash("4321", s1), LockLogic.hash("4321", s1))
        assertNotEquals(LockLogic.hash("4321", s1), LockLogic.hash("4321", s2))
        assertEquals(64, LockLogic.hash("4321", s1).length)
        assertEquals(32, s1.length)
    }

    @Test fun verifyAcceptsOnlyTheRightPin() {
        val salt = LockLogic.newSalt()
        val h = LockLogic.hash("4321", salt)
        assertTrue(LockLogic.verify("4321", salt, h))
        assertFalse(LockLogic.verify("0000", salt, h))
        assertFalse(LockLogic.verify("4321", LockLogic.newSalt(), h))
        assertFalse(LockLogic.verify("4321", salt, ""))
    }

    @Test fun firstFourWrongPinsCostNothingThenTheWaitsGrow() {
        for (n in 0..4) assertEquals(0L, LockLogic.delayMs(n))
        assertEquals(30_000L, LockLogic.delayMs(5))
        assertEquals(60_000L, LockLogic.delayMs(6))
        assertEquals(300_000L, LockLogic.delayMs(7))
        assertEquals(900_000L, LockLogic.delayMs(8))
        assertEquals(3_600_000L, LockLogic.delayMs(9))
        assertEquals(3_600_000L, LockLogic.delayMs(40))
    }

    @Test fun waitCountsDownFromTheLastWrongPin() {
        val last = 1_000_000L
        assertEquals(0L, LockLogic.remainingMs(0, 0L, last))
        assertEquals(0L, LockLogic.remainingMs(4, last, last))
        assertEquals(30_000L, LockLogic.remainingMs(5, last, last))
        assertEquals(10_000L, LockLogic.remainingMs(5, last, last + 20_000))
        assertEquals(0L, LockLogic.remainingMs(5, last, last + 30_000))
        assertEquals(0L, LockLogic.remainingMs(5, last, last + 999_000))
        assertEquals(240_000L, LockLogic.remainingMs(7, last, last + 60_000))
    }

    @Test fun movingTheClockBackDoesNotShortenTheWait() {
        val last = 1_000_000L
        assertEquals(60_000L, LockLogic.remainingMs(6, last, last - 5 * 60_000))
    }

    @Test fun clockShowsMinutesAndSecondsAndNeverZeroWhileWaiting() {
        assertEquals("0:30", LockLogic.clock(30_000))
        assertEquals("0:01", LockLogic.clock(1))
        assertEquals("0:01", LockLogic.clock(1_000))
        assertEquals("4:12", LockLogic.clock(252_000))
        assertEquals("60:00", LockLogic.clock(3_600_000))
        assertEquals("14:59", LockLogic.clock(898_001))
    }
}

/** The wait lives on disk (so a restart or reboot keeps it) and the secure flag follows the lock. */
@RunWith(RobolectricTestRunner::class)
class LockStateTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun failuresArePersistedAndResetOnSuccess() {
        Store.resetLockFails(ctx)
        assertEquals(0, Store.lockFails(ctx))
        Store.recordLockFail(ctx, 5_000L)
        Store.recordLockFail(ctx, 6_000L)
        assertEquals(2, Store.lockFails(ctx))
        assertEquals(6_000L, Store.lockLastFailMs(ctx))
        // A fresh read of the same prefs file, as after the app is killed and reopened.
        val again = ctx.getSharedPreferences("daftar", android.content.Context.MODE_PRIVATE)
        assertEquals(2, again.getInt("lock.fails", -1))
        Store.resetLockFails(ctx)
        assertEquals(0, Store.lockFails(ctx))
        assertEquals(0L, Store.lockLastFailMs(ctx))
    }

    @Test fun turningTheLockOffForgetsTheFailures() {
        Store.setLock(ctx, "s", "h")
        repeat(6) { Store.recordLockFail(ctx, 1_000L) }
        Store.clearLock(ctx)
        assertEquals(0, Store.lockFails(ctx))
    }

    @Test fun fifthWrongPinStartsAThirtySecondWaitThatSurvivesReopening() {
        Store.resetLockFails(ctx)
        val t0 = 10_000_000L
        repeat(4) { Store.recordLockFail(ctx, t0) }
        assertEquals(0L, LockLogic.remainingMs(Store.lockFails(ctx), Store.lockLastFailMs(ctx), t0))
        Store.recordLockFail(ctx, t0)
        assertEquals(30_000L, LockLogic.remainingMs(Store.lockFails(ctx), Store.lockLastFailMs(ctx), t0))
        assertEquals(5_000L, LockLogic.remainingMs(Store.lockFails(ctx), Store.lockLastFailMs(ctx), t0 + 25_000))
        Store.resetLockFails(ctx)
    }

    @Test fun secureFlagFollowsTheLock() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).create().get()
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        assertEquals(0, activity.window.attributes.flags and flag)
        ScreenSecurity.apply(activity.window, true)
        assertEquals(flag, activity.window.attributes.flags and flag)
        ScreenSecurity.apply(activity.window, false)
        assertEquals(0, activity.window.attributes.flags and flag)
    }
}
