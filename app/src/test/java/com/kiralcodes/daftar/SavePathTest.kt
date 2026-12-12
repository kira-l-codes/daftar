package com.kiralcodes.daftar

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 1.30.6: the whole local path, end to end, with the real store.
 *
 * The other tests check the reading and the gate separately. This one runs the sentence through everything a spoken
 * movement actually touches, parse, gate, rows, the store's own encode and write, and then reads it back out. It also
 * keeps the number: how long a sentence takes to become a saved movement on the JVM, so the next latency claim has a
 * figure behind it instead of an adjective.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavePathTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val context: Context = RuntimeEnvironment.getApplication()
    private var n = 0

    // Robolectric hands every test in this class the same application, so the store starts clean each time.
    @Before fun cleanStore() {
        Store.save(context, LedgerData())
    }

    private fun empty() = LedgerData(
        accounts = listOf(Account("a1", "كاش", openUsd = 5_000_00L, openLbp = 50_000_000L)),
        cats = emptyList(),
    )

    /** The same steps the chat runs: read, default the account, gate, build the rows, save to the store. */
    private fun save(sentence: String, data: LedgerData): LedgerData? {
        val rows = LocalSay.read(sentence, data, today) ?: return null
        val withAccounts = SaveGate.withDefaults(rows, data)
        if (SaveGate.verdict(withAccounts, data) !is SaveGate.Verdict.Save) return null
        val txs = MovementRows.txs(withAccounts, { "t" + (n++) }, "12:00")
        val next = data.copy(txs = data.txs + txs)
        Store.save(context, next)
        return next
    }

    @Test fun aSpokenSentenceLandsInTheStoreWithItsOwnNumbers() {
        val next = save("صرفت اليوم خمسين دولار على مطعم", empty())
        assertNotNull(next)
        val readBack = Store.load(context)
        assertEquals(1, readBack.txs.size)
        val tx = readBack.txs[0]
        assertEquals(5000L, tx.a)
        assertEquals(Cur.USD, tx.c)
        assertEquals("food.restaurant", tx.cat)
        assertEquals("a1", tx.acc)
        assertEquals(today.toString(), tx.d)
    }

    @Test fun threeMovementsInOneBreathLandAsThree() {
        val next = save("صرفت خمسين دولار عالمطعم و تلاتين ألف عالمازوت و عشرة دولار عالقهوة", empty())
        assertNotNull(next)
        val txs = Store.load(context).txs
        assertEquals(3, txs.size)
        assertEquals(5000L, txs[0].a)
        assertEquals(30_000L, txs[1].a)
        assertEquals(Cur.LBP, txs[1].c)
        assertEquals(1000L, txs[2].a)
    }

    @Test fun timeToSaveIsSmallEnoughToFeelInstant() {
        val sentences = listOf(
            "صرفت اليوم خمسين دولار على مطعم", "تلاتين ألف عالمازوت", "دفعت ألف ليرة عالمواصلات",
            "قبضت خمسمية دولار راتب", "دفعت عشرة دولار تاكسي",
        )
        // Warm the JIT and the store once, then measure the whole path: read, gate, rows, encode, write, read back.
        repeat(10) { sentences.forEach { s -> save(s, empty()) } }
        val rounds = 40
        val start = System.nanoTime()
        repeat(rounds) { sentences.forEach { s -> save(s, empty()) } }
        val ms = (System.nanoTime() - start) / 1_000_000.0 / (rounds * sentences.size)
        println("SavePath: %.2f ms from sentence to saved movement".format(ms))
        assertTrue("a sentence must reach the store in well under 100 ms", ms < 100.0)
    }
}
