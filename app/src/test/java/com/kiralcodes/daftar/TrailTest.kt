package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailTest {
    private fun inc(id: String, a: Long, d: String, c: Cur = Cur.USD) = Tx(id, TxKind.INCOME, "a", "", c, a, "", d)
    private fun exp(id: String, a: Long, d: String, c: Cur = Cur.USD, cat: String = "food.grocery") = Tx(id, TxKind.EXPENSE, "a", "", c, a, cat, d)
    private fun tr(id: String, a: Long, d: String, c: Cur = Cur.USD) = Tx(id, TxKind.TRANSFER, "a", "b", c, a, "", d)
    private fun ledger(vararg t: Tx, pins: Map<String, String> = emptyMap()) = LedgerData(accounts = listOf(Account("a", "A", 0, 0), Account("b", "B", 0, 0)), txs = t.toList(), pins = pins)
    private fun of(r: List<TrailIncome>, id: String) = r.first { it.income.id == id }

    @Test fun oldestIncomeIsUsedFirst() {
        val r = Trail.compute(ledger(inc("i1", 1000, "2026-01-01"), inc("i2", 1000, "2026-01-02"), exp("e1", 400, "2026-01-03")))
        assertEquals(400L, of(r, "i1").spentTotal)
        assertEquals(0L, of(r, "i2").spentTotal)
        assertEquals(600L, of(r, "i1").remaining)
    }

    @Test fun anExpenseSplitsAcrossIncomes() {
        val r = Trail.compute(ledger(inc("i1", 300, "2026-01-01"), inc("i2", 500, "2026-01-02"), exp("e1", 600, "2026-01-03")))
        assertEquals(300L, of(r, "i1").spentTotal)
        assertEquals(300L, of(r, "i2").spentTotal)
        assertEquals(0L, of(r, "i1").remaining)
        assertEquals(200L, of(r, "i2").remaining)
    }

    @Test fun anExpenseNeverDrawsOnALaterIncome() {
        val r = Trail.compute(ledger(inc("i1", 500, "2026-01-10"), exp("e1", 200, "2026-01-05")))
        assertEquals(0L, of(r, "i1").spentTotal)
        assertEquals(200L, Trail.unlinked(ledger(inc("i1", 500, "2026-01-10"), exp("e1", 200, "2026-01-05")), "e1"))
    }

    @Test fun transfersFollowTheSameRuleAndAreCountedApart() {
        val r = Trail.compute(ledger(inc("i1", 1000, "2026-01-01"), exp("e1", 100, "2026-01-02"), tr("t1", 200, "2026-01-03")))
        val t = of(r, "i1")
        assertEquals(100L, t.spentTotal)
        assertEquals(200L, t.movedTotal)
        assertEquals(700L, t.remaining)
        assertEquals(70, t.remainingPercent)
    }

    @Test fun currenciesAreNeverMixed() {
        val d = ledger(inc("u", 1000, "2026-01-01"), inc("l", 9_000_000, "2026-01-01", Cur.LBP), exp("e1", 3_000_000, "2026-01-02", Cur.LBP), exp("e2", 200, "2026-01-02"))
        val r = Trail.compute(d)
        assertEquals(200L, of(r, "u").spentTotal)
        assertEquals(3_000_000L, of(r, "l").spentTotal)
        assertEquals(0L, Trail.unlinked(d, "e1"))
    }

    @Test fun aPinnedMovementDrawsOnItsIncomeFirst() {
        val d = ledger(inc("i1", 1000, "2026-01-01"), inc("i2", 1000, "2026-01-02"), exp("e1", 400, "2026-01-03"), pins = mapOf("e1" to "i2"))
        val r = Trail.compute(d)
        assertEquals(0L, of(r, "i1").spentTotal)
        assertEquals(400L, of(r, "i2").spentTotal)
    }

    @Test fun aPinnedIncomeThatRunsOutFallsBackToTheOldest() {
        val d = ledger(inc("i1", 1000, "2026-01-01"), inc("i2", 100, "2026-01-02"), exp("e1", 400, "2026-01-03"), pins = mapOf("e1" to "i2"))
        val r = Trail.compute(d)
        assertEquals(100L, of(r, "i2").spentTotal)
        assertEquals(300L, of(r, "i1").spentTotal)
    }

    @Test fun deletingAnExpenseFreesItsMoney() {
        val d = ledger(inc("i1", 1000, "2026-01-01"), exp("e1", 400, "2026-01-02"), exp("e2", 100, "2026-01-03"))
        val after = d.copy(txs = d.txs.filterNot { it.id == "e1" })
        assertEquals(500L, of(Trail.compute(d), "i1").remaining)
        assertEquals(900L, of(Trail.compute(after), "i1").remaining)
    }

    @Test fun nothingIsLinkedTwiceAndRemainingNeverGoesBelowZero() {
        val d = ledger(inc("i1", 500, "2026-01-01"), exp("e1", 800, "2026-01-02"), tr("t1", 300, "2026-01-03"))
        val t = of(Trail.compute(d), "i1")
        assertEquals(0L, t.remaining)
        assertEquals(500L, t.spentTotal + t.movedTotal)
        assertEquals(300L, Trail.unlinked(d, "e1"))
        assertEquals(300L, Trail.unlinked(d, "t1"))
    }

    @Test fun choicesListIncomesWithMoneyLeftWithoutTheMovementBeingEdited() {
        val d = ledger(inc("i1", 500, "2026-01-01"), inc("i2", 500, "2026-01-02"), exp("e1", 500, "2026-01-03"), exp("e2", 200, "2026-01-04"))
        // Without e2, i1 is empty and i2 has 500 left.
        val c = Trail.choices(d, "e2", Cur.USD, "2026-01-04")
        assertEquals(listOf("i2"), c.map { it.income.id })
        assertEquals(500L, c[0].remaining)
        assertTrue(Trail.choices(d, "", Cur.LBP, "2026-01-04").isEmpty())
    }

    @Test fun pinsSurviveSaveAndLoadAndBadOnesAreDropped() {
        val d = ledger(inc("i1", 500, "2026-01-01"), exp("e1", 100, "2026-01-02"), pins = mapOf("e1" to "i1", "ghost" to "i1", "e1b" to "nope"))
        val back = Ledger.decode(Ledger.encode(d))!!
        assertEquals(mapOf("e1" to "i1"), back.pins)
    }

    @Test fun oldBackupsWithoutPinsStillLoad() {
        val d = ledger(inc("i1", 500, "2026-01-01"))
        val text = Ledger.encode(d)
        assertTrue(!text.contains("pins"))
        assertTrue(Ledger.decode(text)!!.pins.isEmpty())
    }

    @Test fun sampleDataHasNoOverlinkedIncome() {
        val d = SampleData.build()
        Trail.compute(d).forEach { t ->
            assertTrue(t.remaining >= 0L)
            assertTrue(t.spentTotal + t.movedTotal <= t.income.a)
        }
    }
}
