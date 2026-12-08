package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurringTest {
    private val d0 = LedgerData(accounts = listOf(Account("a1", "كاش", 0, 0), Account("a2", "Whish", 0, 0)))
    private fun rule(id: String = "r1", day: Int = 5, next: String = "2026-12-05", weekly: Boolean = false, on: Boolean = true, kind: TxKind = TxKind.EXPENSE) =
        Recurring(id, kind, "a1", Cur.USD, 30_000, "home", "إيجار", weekly, day, next, on)

    @Test fun monthlyFirstDateIsThisMonthOrTheNext() {
        assertEquals(LocalDate.parse("2026-12-20"), Recurrence.firstOnOrAfter(false, 20, LocalDate.parse("2026-12-08")))
        assertEquals(LocalDate.parse("2027-01-05"), Recurrence.firstOnOrAfter(false, 5, LocalDate.parse("2026-12-08")))
        assertEquals(LocalDate.parse("2026-12-08"), Recurrence.firstOnOrAfter(false, 8, LocalDate.parse("2026-12-08")))
    }

    @Test fun aShortMonthUsesItsLastDayAndTheNextMonthGoesBackToTheDay() {
        assertEquals(LocalDate.parse("2027-02-28"), Recurrence.after(false, 31, LocalDate.parse("2027-01-31")))
        assertEquals(LocalDate.parse("2027-03-31"), Recurrence.after(false, 31, LocalDate.parse("2027-02-28")))
        assertEquals(LocalDate.parse("2028-02-29"), Recurrence.after(false, 30, LocalDate.parse("2028-01-30")))
    }

    @Test fun weeklyUsesIsoWeekdays() {
        // 2026-12-08 is a Tuesday (2).
        assertEquals(LocalDate.parse("2026-12-11"), Recurrence.firstOnOrAfter(true, 5, LocalDate.parse("2026-12-08")))
        assertEquals(LocalDate.parse("2026-12-08"), Recurrence.firstOnOrAfter(true, 2, LocalDate.parse("2026-12-08")))
        assertEquals(LocalDate.parse("2026-12-14"), Recurrence.firstOnOrAfter(true, 1, LocalDate.parse("2026-12-08")))
        assertEquals(LocalDate.parse("2026-12-18"), Recurrence.after(true, 5, LocalDate.parse("2026-12-11")))
    }

    @Test fun nothingDueChangesNothing() {
        val d = d0.copy(recurring = listOf(rule(next = "2026-12-20")))
        assertSame(d, Recurrence.run(d, LocalDate.parse("2026-12-08")))
        assertSame(d0, Recurrence.run(d0, LocalDate.parse("2026-12-08")))
    }

    @Test fun aDueRuleCreatesTheMovementAndMovesToNextMonth() {
        val d = Recurrence.run(d0.copy(recurring = listOf(rule(next = "2026-12-05"))), LocalDate.parse("2026-12-08"))
        assertEquals(1, d.txs.size)
        val t = d.txs[0]
        assertEquals(TxKind.EXPENSE, t.kind); assertEquals("a1", t.acc); assertEquals(30_000L, t.a); assertEquals("2026-12-05", t.d); assertEquals("home", t.cat); assertEquals("إيجار", t.n)
        assertEquals("2027-01-05", d.recurring[0].next)
        assertEquals(-30_000L, Finance.balance(d, "a1", Cur.USD))
    }

    @Test fun runningTwiceNeverDoubles() {
        val once = Recurrence.run(d0.copy(recurring = listOf(rule())), LocalDate.parse("2026-12-08"))
        val twice = Recurrence.run(once, LocalDate.parse("2026-12-08"))
        assertSame(once, twice)
        // A restored backup whose rule still points at the old date does not repeat the movement either.
        val restored = once.copy(recurring = listOf(rule(next = "2026-12-05")))
        val again = Recurrence.run(restored, LocalDate.parse("2026-12-08"))
        assertEquals(1, again.txs.size)
        assertEquals("2027-01-05", again.recurring[0].next)
    }

    @Test fun missedMonthsAreAllCreatedWithTheirOwnDates() {
        val d = Recurrence.run(d0.copy(recurring = listOf(rule(next = "2026-09-05"))), LocalDate.parse("2026-12-08"))
        assertEquals(listOf("2026-09-05", "2026-10-05", "2026-11-05", "2026-12-05"), d.txs.map { it.d })
        assertEquals("2027-01-05", d.recurring[0].next)
    }

    @Test fun weeklyIncomeCreatesEveryWeek() {
        val r = rule(weekly = true, day = 5, next = "2026-11-27", kind = TxKind.INCOME).copy(cat = "salary")
        val d = Recurrence.run(d0.copy(recurring = listOf(r)), LocalDate.parse("2026-12-08"))
        assertEquals(listOf("2026-11-27", "2026-12-04"), d.txs.map { it.d })
        assertTrue(d.txs.all { it.kind == TxKind.INCOME })
        assertEquals("2026-12-11", d.recurring[0].next)
    }

    @Test fun aPausedRuleOrOneWithoutItsAccountCreatesNothing() {
        val paused = d0.copy(recurring = listOf(rule(on = false)))
        assertSame(paused, Recurrence.run(paused, LocalDate.parse("2026-12-08")))
        val orphan = d0.copy(recurring = listOf(rule().copy(acc = "gone")))
        assertSame(orphan, Recurrence.run(orphan, LocalDate.parse("2026-12-08")))
    }

    @Test fun aHugeGapIsCappedAndSkipsToTheFuture() {
        val d = Recurrence.run(d0.copy(recurring = listOf(rule(weekly = true, day = 1, next = "2010-01-04"))), LocalDate.parse("2026-12-08"))
        assertEquals(Recurrence.MAX_CATCHUP, d.txs.size)
        assertTrue(LocalDate.parse(d.recurring[0].next).isAfter(LocalDate.parse("2026-12-08")))
    }

    @Test fun rulesSurviveSaveAndLoadAndBadRowsAreDropped() {
        val d = d0.copy(recurring = listOf(rule(), rule("r2", 3, "2026-12-11", true, false, TxKind.INCOME)))
        assertEquals(d.recurring, Ledger.decode(Ledger.encode(d))!!.recurring)
        val bad = """{"v":1,"people":[],"entries":[],"accounts":[{"id":"a1","name":"x","ou":0,"ol":0}],"recurring":[
            {"id":"x1","k":"e","acc":"a1","c":"usd","a":100,"day":40,"next":"2026-12-05","w":false},
            {"id":"x2","k":"t","acc":"a1","c":"usd","a":100,"day":4,"next":"2026-12-05","w":false},
            {"id":"x3","k":"e","acc":"zz","c":"usd","a":100,"day":4,"next":"2026-12-05","w":false},
            {"id":"x4","k":"e","acc":"a1","c":"usd","a":100,"day":4,"next":"2026-12-05","w":false}]}"""
        assertEquals(listOf("x4"), Ledger.decode(bad)!!.recurring.map { it.id })
    }

    @Test fun anOldBackupHasNoRulesAndDeletingTheAccountDropsItsRules() {
        assertTrue(Ledger.decode("""{"v":1,"people":[],"entries":[]}""")!!.recurring.isEmpty())
        val d = d0.copy(recurring = listOf(rule(), rule("r2").copy(acc = "a2")))
        assertEquals(listOf("r2"), Finance.deleteAccount(d, "a1").recurring.map { it.id })
    }

    @Test fun deletingARuleKeepsItsMovements() {
        val once = Recurrence.run(d0.copy(recurring = listOf(rule())), LocalDate.parse("2026-12-08"))
        val gone = once.copy(recurring = emptyList())
        assertEquals(1, gone.txs.size)
    }
}
