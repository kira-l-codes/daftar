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
}
