package com.kiralcodes.daftar

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The app lock's PIN rules. Only a salted hash is kept on the phone, never the PIN itself.
 * Pure JVM, so the unit tests can cover it without a device.
 */
object LockLogic {
    fun validPin(pin: String): Boolean = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hash(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest((salt + ":" + pin).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun verify(pin: String, salt: String, expected: String): Boolean = expected.isNotEmpty() && hash(pin, salt) == expected

    /** Wrong PINs in a row that cost nothing; the fifth starts the waits. */
    const val FREE_TRIES = 4

    /** How long to wait after this many wrong PINs in a row: 0 up to 4, then 30 s, 1 min, 5 min, 15 min, and 1 hour from the ninth on. */
    fun delayMs(failures: Int): Long = when {
        failures <= FREE_TRIES -> 0L
        failures == 5 -> 30_000L
        failures == 6 -> 60_000L
        failures == 7 -> 5 * 60_000L
        failures == 8 -> 15 * 60_000L
        else -> 60 * 60_000L
    }

    /**
     * Time still left to wait. Only the count and the time of the last wrong PIN are stored, so the wait survives closing the app and
     * rebooting. If the clock was moved back past the last wrong PIN, the whole wait applies again.
     */
    fun remainingMs(failures: Int, lastFailMs: Long, nowMs: Long): Long {
        val delay = delayMs(failures)
        if (delay == 0L) return 0L
        val elapsed = nowMs - lastFailMs
        return if (elapsed < 0) delay else maxOf(0L, delay - elapsed)
    }

    /** Minutes and seconds with Western digits, rounded up so it never shows 0:00 while still locked: 0:30, 4:12, 60:00. */
    fun clock(ms: Long): String {
        val secs = (ms + 999) / 1000
        return "%d:%02d".format(secs / 60, secs % 60)
    }
}

/** Hides the app from the recent-apps preview and from screenshots while the lock is on. */
object ScreenSecurity {
    fun apply(window: android.view.Window, lockOn: Boolean) {
        if (lockOn) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
}
