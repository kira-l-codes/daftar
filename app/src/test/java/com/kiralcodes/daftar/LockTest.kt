package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
