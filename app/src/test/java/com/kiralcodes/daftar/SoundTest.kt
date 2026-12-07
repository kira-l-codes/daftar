package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTest {
    private fun tx(id: String, k: TxKind) = Tx(id, k, "a1", "", Cur.USD, 500L, "x", "2026-12-01")
    private val base = LedgerData(txs = listOf(tx("t0", TxKind.EXPENSE)))

    @Test fun eachKindOfSavedMovementHasItsOwnSound() {
        assertEquals(Sfx.INCOME, SoundLogic.forChange(base, base.copy(txs = base.txs + tx("t1", TxKind.INCOME))))
        assertEquals(Sfx.EXPENSE, SoundLogic.forChange(base, base.copy(txs = base.txs + tx("t1", TxKind.EXPENSE))))
        assertEquals(Sfx.TRANSFER, SoundLogic.forChange(base, base.copy(txs = base.txs + tx("t1", TxKind.TRANSFER))))
        assertEquals(Sfx.SAVE, SoundLogic.forChange(base, base.copy(txs = base.txs + tx("t1", TxKind.GOAL))))
    }

    @Test fun deletingMakesTheDeleteSound() {
        assertEquals(Sfx.DELETE, SoundLogic.forChange(base, base.copy(txs = emptyList())))
    }

    @Test fun editingMakesTheSaveSoundAndNoChangeIsSilent() {
        assertEquals(Sfx.SAVE, SoundLogic.forChange(base, base.copy(txs = listOf(tx("t0", TxKind.EXPENSE).copy(a = 900L)))))
        assertNull(SoundLogic.forChange(base, base.copy()))
    }

    @Test fun addingAnAccountOrRateIsASave() {
        assertEquals(Sfx.SAVE, SoundLogic.forChange(base, base.copy(rate = 90000L)))
    }

    @Test fun everySoundIsShortQuietAndStartsAndEndsAtZero() {
        for (s in Sfx.entries) {
            val pcm = SoundLogic.render(s)
            val ms = pcm.size * 1000 / SoundLogic.RATE
            assertTrue("$s is $ms ms", ms in 15..400)
            val peak = pcm.maxOf { Math.abs(it.toInt()) }
            assertTrue("$s peak $peak", peak in 1000..(Short.MAX_VALUE * 0.5).toInt())
            assertTrue("$s start", Math.abs(pcm.first().toInt()) < 400)
            assertTrue("$s end", Math.abs(pcm.last().toInt()) < 400)
        }
    }

    @Test fun theSoundsDifferFromEachOther() {
        val all = Sfx.entries.map { SoundLogic.render(it).toList() }
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun allSoundsTogetherAreTiny() {
        val bytes = Sfx.entries.sumOf { SoundLogic.render(it).size * 2 }
        assertTrue("$bytes bytes", bytes < 100_000)
    }
}
