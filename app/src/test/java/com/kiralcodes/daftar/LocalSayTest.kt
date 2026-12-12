package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 1.30.5: what the phone can read on its own, and what it must leave to the model.
 *
 * The sentences here are the ones Kira actually says, plus the ordinary shapes around them. Every one of them has to
 * come back with the same amount, currency and category a person would write down, and the ones the phone cannot place
 * have to come back null so the model still gets its chance.
 */
class LocalSayTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val accounts = listOf(
        Account("a1", "كاش", openUsd = 5_000_00L, openLbp = 50_000_000L),
        Account("a2", "بنك", openUsd = 1_000_00L, openLbp = 1_000_000L),
    )
    private val data = LedgerData(accounts = accounts, cats = emptyList(), txs = emptyList())

    private fun read(s: String) = LocalSay.read(s, data, today)

    @Test fun hisOwnSentencesAreReadOnThePhone() {
        val a = read("صرفت اليوم خمسين دولار على مطعم")!!
        assertEquals(1, a.size)
        assertEquals(5000L, a[0].amount)
        assertEquals(Cur.USD, a[0].cur)
        assertEquals("food.restaurant", a[0].cat)
        assertEquals(today, a[0].date)

        val b = read("تلاتين ألف عالمازوت")!!
        assertEquals(30_000L, b[0].amount)
        assertEquals(Cur.LBP, b[0].cur)
        assertEquals("car.fuel", b[0].cat)
    }

    @Test fun oneBreathThreeMovementsBecomesThree() {
        val rows = read("صرفت خمسين دولار عالمطعم و تلاتين ألف عالمازوت و عشرة دولار عالقهوة")!!
        assertEquals(3, rows.size)
        assertEquals(5000L, rows[0].amount)
        assertEquals("food.restaurant", rows[0].cat)
        assertEquals(30_000L, rows[1].amount)
        assertEquals(Cur.LBP, rows[1].cur)
        assertEquals("car.fuel", rows[1].cat)
        assertEquals(1000L, rows[2].amount)
        assertEquals("food.cafe", rows[2].cat)
    }

    @Test fun aCompoundNumberIsOneAmountNotTwo() {
        val rows = read("دفعت مية وخمسين ألف ليرة عالإيجار")!!
        assertEquals(1, rows.size)
        assertEquals(150_000L, rows[0].amount)
        assertEquals(Cur.LBP, rows[0].cur)
        assertEquals("home.rent", rows[0].cat)
    }

    @Test fun incomeAndYesterdayAndArabicDigits() {
        val income = read("قبضت خمسمية دولار راتب")!!
        assertEquals(50_000L, income[0].amount)
        assertEquals(TxKind.INCOME, income[0].kind)
        assertEquals("salary", income[0].cat)

        val yesterday = read("صرفت امبارح خمسين دولار عالمطعم")!!
        assertEquals(today.minusDays(1), yesterday[0].date)

        val digits = read("صرفت ٢٠ دولار عالبنزين")!!
        assertEquals(2000L, digits[0].amount)
        assertEquals("car.fuel", digits[0].cat)
    }

    @Test fun whatThePhoneCannotPlaceGoesToTheModel() {
        // A transfer needs two of his own accounts matched by name: the model's job, not a guess here.
        assertNull(read("حولت مية دولار من كاش للبنك"))
        // A question is language, not a movement.
        assertNull(read("شو صرفت هالشهر؟"))
        // An amount with nothing to file it under is not a silent save.
        assertNull(read("صرفت خمسين دولار"))
        // Half a reading never lands: one clause without a category sends the whole sentence to the model.
        assertNull(read("صرفت خمسين دولار عالمطعم و خمسين دولار"))
    }

    @Test fun thePhoneReadsItFast() {
        val corpus = listOf(
            "صرفت اليوم خمسين دولار على مطعم", "تلاتين ألف عالمازوت", "دفعت ألف ليرة عالمواصلات",
            "قبضت خمسمية دولار راتب", "صرفت خمسين دولار عالمطعم و تلاتين ألف عالمازوت",
            "اشتريت اواعي بمية دولار", "دفعت مية وخمسين ألف ليرة عالإيجار", "صرفت ٢٠ دولار عالبنزين",
            "صرفت امبارح خمسين دولار عالمطعم", "دفعت عشرة دولار تاكسي",
        )
        // Warm the JIT once, then measure: this is the parsing work itself, with no network and no store write.
        repeat(50) { corpus.forEach { read(it) } }
        val start = System.nanoTime()
        var n = 0
        repeat(200) { corpus.forEach { if (read(it) != null) n++ } }
        val us = (System.nanoTime() - start) / 1000.0 / (200.0 * corpus.size)
        println("LocalSay: %.1f µs per sentence, %d of %d read on the phone".format(us, n, 200 * corpus.size))
        assertTrue("one sentence must read in well under a millisecond", us < 2000.0)
        assertEquals(200 * corpus.size, n)
    }
}
