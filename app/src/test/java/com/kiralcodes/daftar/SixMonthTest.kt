package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Six months of made-up data (see [SampleData]) pushed through the pure rules, checked against plain re-computations. */
class SixMonthTest {
    private val today = SampleData.TODAY
    private val data = SampleData.live()
    private val far = today.plusYears(5)

    private fun oracleBalance(d: LedgerData, acc: String, c: Cur, upTo: LocalDate = far): Long {
        var s = d.accounts.first { it.id == acc }.open(c)
        for (t in d.txs) if (t.c == c && !LocalDate.parse(t.d).isAfter(upTo)) {
            if (t.acc == acc && (t.kind == TxKind.EXPENSE || t.kind == TxKind.GOAL || t.kind == TxKind.TRANSFER)) s -= t.a
            if (t.acc == acc && t.kind == TxKind.INCOME) s += t.a
            if (t.to == acc && t.kind == TxKind.TRANSFER) s += t.a
        }
        for (e in d.entries) if (e.acc == acc && e.c == c && !LocalDate.parse(e.d).isAfter(upTo)) s -= e.s * e.a
        return s
    }

    private fun ms(label: String, f: () -> Unit): Long {
        val t0 = System.nanoTime(); f(); val t = (System.nanoTime() - t0) / 1_000_000
        Perf.log("PERF logic $label: $t ms"); return t
    }

    @Test fun sampleIsRealisticAndValid() {
        println("txs=${data.txs.size} entries=${data.entries.size} people=${data.people.size} accounts=${data.accounts.size} auto=${data.txs.count { Recurrence.isAuto(it) }}")
        assertTrue(data.txs.size > 400)
        assertTrue(data.txs.all { Ledger.validDate(it.d) })
        assertEquals(data.txs.size, data.txs.map { it.id }.toSet().size)
        assertTrue(data.txs.count { it.c == Cur.LBP } > 100 && data.txs.count { it.c == Cur.USD } > 100)
        // Recurring: rent on the 31st lands on month ends.
        val rent = data.txs.filter { it.id.startsWith("rc:r1:") }.map { it.d }
        println("rent dates $rent")
        assertTrue(rent.contains("2026-06-30") || rent.contains("2026-07-31"))
        assertTrue("paused rule created nothing", data.txs.none { it.id.startsWith("rc:r6:") })
    }

    @Test fun balancesMatchPlainRecomputation() {
        for (a in data.accounts) for (c in Cur.entries) {
            assertEquals("${a.name} $c", oracleBalance(data, a.id, c), Finance.balance(data, a.id, c))
            assertEquals(Finance.balance(data, a.id, c), Stats.accountBalanceOn(data, a.id, c, far))
        }
        for (c in Cur.entries) {
            assertEquals(data.accounts.sumOf { Finance.balance(data, it.id, c) }, Stats.balanceOn(data, c, far))
            assertEquals(Finance.balanceOf(data, null, c), Stats.balanceOn(data, c, far))
        }
    }

    @Test fun dailySeriesMatchesRunningSum() {
        for (c in Cur.entries) {
            val from = today.minusDays(200)
            val s = Stats.dailySeries({ Stats.balanceOn(data, c, it) }, from, today)
            for (i in s.indices) {
                val day = from.plusDays(i.toLong())
                var o = data.accounts.sumOf { it.open(c) }
                for (acc in data.accounts) o += oracleBalance(data, acc.id, c, day) - acc.open(c)
                assertEquals("$c $day", o, s[i])
            }
            assertEquals(Finance.balanceOf(data, null, c), s.last())
        }
    }

    @Test fun fastDailyBalancesEqualTheSlowOnes() {
        for (c in Cur.entries) for (days in listOf(0, 1, 29, 90, 364, 800)) {
            val from = today.minusDays(days.toLong())
            assertEquals("all $c $days", Stats.dailySeries({ Stats.balanceOn(data, c, it) }, from, today), Stats.dailyBalances(data, c, from, today))
            for (a in data.accounts) assertEquals("${a.id} $c $days", Stats.dailySeries({ Stats.accountBalanceOn(data, a.id, c, it) }, from, today), Stats.dailyBalances(data, c, from, today, a.id))
        }
        assertEquals(listOf(0L), Stats.dailyBalances(data, Cur.USD, today, today, "nope"))
    }

    @Test fun flowsAndCategoriesAddUp() {
        for (c in Cur.entries) {
            var m = LocalDate.of(2026, 6, 1)
            while (!m.isAfter(today)) {
                val from = m; val to = m.withDayOfMonth(m.lengthOfMonth())
                val f = Stats.flow(data, c, from, to)
                val key = "%04d-%02d".format(m.year, m.monthValue)
                val (inc, exp) = Finance.monthTotals(data.txs, key, c)
                assertEquals("$c $key income", inc, f.income); assertEquals("$c $key expense", exp, f.expense)
                assertEquals(f.expense, Stats.expenseByCategory(data, c, from, to).sumOf { it.second })
                assertEquals(f.income, Stats.incomeByCategory(data, c, from, to).sumOf { it.second })
                m = m.plusMonths(1)
            }
            val weeks = Stats.weeklyExpenses(data, c, today, 26)
            val first = weeks.first().first
            assertEquals(Stats.flow(data, c, first, today.plusDays(7)).expense, weeks.sumOf { it.second })
            assertEquals(26, weeks.size)
        }
        // Combined month card: per-currency sums, lira converted per movement at the rate.
        val key = "2026-11"
        val comb = Finance.monthCombined(data, key)!!
        var inc = 0L; var exp = 0L
        for (t in data.txs) if (t.d.startsWith(key) && (t.kind == TxKind.INCOME || t.kind == TxKind.EXPENSE)) {
            val v = if (t.c == Cur.USD) t.a else Finance.usdCents(t.a, data.rate)
            if (t.kind == TxKind.INCOME) inc += v else exp += v
        }
        assertEquals(inc to exp, comb)
        assertEquals(Finance.expenseByCategory(data, key).sumOf { it.second }, exp)
        // Plans.monthlyFlow agrees.
        val mf = Plans.monthlyFlow(data, today, 6)
        assertEquals(inc to exp, mf.first { it.first == key }.let { it.second to it.third })
    }

    @Test fun budgetsMatch() {
        for (month in listOf("2026-10", "2026-11", "2026-12")) for (b in data.budgets) {
            var o = 0L
            for (t in data.txs) if (t.kind == TxKind.EXPENSE && t.c == b.c && t.d.startsWith(month)) {
                val top = Cats.top(t.cat, data.cats)
                if (t.cat == b.cat || (Cats.top(b.cat, data.cats) == b.cat && top == b.cat)) o += t.a
            }
            assertEquals("${b.cat} $month", o, Plans.spent(data, b, month))
        }
        val rows = Plans.rows(data, "2026-11")
        rows.forEach { assertTrue(it.percent in 0..100) }
        assertTrue(Plans.monthTotal(data, "2026-11") != null)
    }

    @Test fun backupRoundTripKeepsEverything() {
        val text = Ledger.encode(data)
        val back = Ledger.decode(text)!!
        assertEquals(data.people, back.people); assertEquals(data.accounts, back.accounts)
        assertEquals(data.entries, back.entries); assertEquals(data.txs, back.txs); assertEquals(data.cats, back.cats)
        assertEquals(data.budgets, back.budgets); assertEquals(data.goals, back.goals); assertEquals(data.recurring, back.recurring)
        assertEquals(data.rate, back.rate)
        println("backup size ${text.length} chars")
        // Restoring never doubles recurring movements.
        assertEquals(back, Recurrence.run(back, today))
        // Csv has one row per debt entry.
        assertEquals(data.entries.size + 1, Ledger.csv(data).trim().lines().size)
    }

    @Test fun restoreOfAnOlderBackupDoesNotDouble() {
        val base = SampleData.build()
        val sep = LocalDate.of(2026, 9, 15)
        val old = Recurrence.run(base, sep)
        val restored = Ledger.decode(Ledger.encode(old))!!
        val caught = Recurrence.run(restored, today)
        val oneShot = Recurrence.run(base, today)
        val a = caught.txs.filter { Recurrence.isAuto(it) }.map { it.id }.sorted()
        val b = oneShot.txs.filter { Recurrence.isAuto(it) }.map { it.id }.sorted()
        assertEquals(b, a)
        assertEquals(oneShot.recurring, caught.recurring)
    }

    @Test fun catchUpDayByDayEqualsOneShot() {
        val base = SampleData.build()
        var cur = base
        var d = SampleData.START
        while (!d.isAfter(today)) { cur = Recurrence.run(cur, d); d = d.plusDays(1) }
        val one = Recurrence.run(base, today)
        assertEquals(one.txs.filter { Recurrence.isAuto(it) }.map { it.id }.toSet(), cur.txs.filter { Recurrence.isAuto(it) }.map { it.id }.toSet())
        assertEquals(one.recurring, cur.recurring)
    }

    @Test fun recurringEdgeDates() {
        val rules = listOf(
            Recurring("m31", TxKind.EXPENSE, "a1", Cur.USD, 100, "home", "", false, 31, "2026-01-31"),
            Recurring("m29", TxKind.EXPENSE, "a1", Cur.USD, 100, "home", "", false, 29, "2027-01-29"),
            Recurring("w", TxKind.EXPENSE, "a1", Cur.USD, 100, "home", "", true, 1, "2023-01-02"),
        )
        val r = Recurrence.run(LedgerData(accounts = listOf(Account("a1", "x")), recurring = rules), today)
        val m31 = r.txs.filter { it.id.startsWith("rc:m31:") }.map { it.d }
        println("m31 $m31")
        assertEquals(listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31", "2026-06-30", "2026-07-31", "2026-08-31", "2026-09-30", "2026-10-31", "2026-11-30"), m31)
        assertTrue(r.txs.count { it.id.startsWith("rc:w:") } <= Recurrence.MAX_CATCHUP)
        assertTrue(LocalDate.parse(r.recurring.first { it.id == "w" }.next).isAfter(today))
        assertEquals(LocalDate.parse(r.recurring.first { it.id == "w" }.next).dayOfWeek.value, 1)
        // Feb 29 of a leap year then Mar 29 keeps day 29.
        val leap = Recurrence.run(LedgerData(accounts = listOf(Account("a1", "x")), recurring = listOf(Recurring("m29", TxKind.EXPENSE, "a1", Cur.USD, 100, "", "", false, 29, "2028-01-29"))), LocalDate.of(2028, 4, 1))
        assertEquals(listOf("2028-01-29", "2028-02-29", "2028-03-29"), leap.txs.map { it.d })
        // After the 120-cap skip, the next date is a real future date of the rule.
        val long = Recurrence.run(LedgerData(accounts = listOf(Account("a1", "x")), recurring = listOf(Recurring("d", TxKind.EXPENSE, "a1", Cur.USD, 1, "", "", true, 3, "2020-01-01"))), today)
        println("long next=${long.recurring[0].next} n=${long.txs.size}")
        assertEquals(3, LocalDate.parse(long.recurring[0].next).dayOfWeek.value)
    }

    @Test fun goalsAreConsistent() {
        for (g in data.goals) {
            assertEquals(g.contribs.sumOf { it.v }, Plans.saved(g))
            for (c in g.contribs) {
                if (c.lk) assertTrue(data.txs.any { it.id == c.id && it.kind == TxKind.GOAL && it.a == c.a && it.acc == c.acc })
                if (c.c != g.c) assertEquals(Plans.convert(c.a, c.c, g.c, c.r), c.v)
            }
            assertTrue(Plans.goalPercent(g) in 0..100)
        }
        val before = Finance.balance(data, "a6", Cur.USD)
        val g1 = data.goals.first { it.id == "g1" }
        val removed = Plans.deleteGoal(data, "g1")
        assertEquals(before + g1.contribs.filter { it.lk && it.acc == "a6" }.sumOf { it.a }, Finance.balance(removed, "a6", Cur.USD))
        val one = g1.contribs.first()
        assertEquals(Finance.balance(data, one.acc, one.c) + one.a, Finance.balance(Plans.removeContribution(data, "g1", one.id), one.acc, one.c))
    }

    @Test fun debtsAreConsistent() {
        for (c in Cur.entries) {
            val t = Ledger.totals(data.entries, c)
            assertEquals(data.people.sumOf { Ledger.balance(data.entries, it.id, c) }, t.net)
            val shares = Ledger.debtShares(data.people, data.entries, c)
            assertEquals(t.owed + t.owe, shares.sumOf { it.amount })
            for (p in data.people) {
                val rows = Ledger.statementRows(data.entries, p.id, c)
                assertEquals(Ledger.balance(data.entries, p.id, c), rows.lastOrNull()?.run ?: 0L)
                for (range in ChartRange.entries) assertEquals(Ledger.balance(data.entries, p.id, c), Ledger.balanceSeries(data.entries, setOf(p.id), c, today, range).last())
                // Closing a balance keeps the person's balance and every account balance.
                val closed = Ledger.closeBalance(data.entries, p.id, c, today.toString(), "carry")
                assertEquals("close ${p.name} $c", Ledger.balance(data.entries, p.id, c), Ledger.balance(closed, p.id, c))
                val d2 = data.copy(entries = closed)
                for (a in data.accounts) assertEquals(Finance.balance(data, a.id, c), Finance.balance(d2, a.id, c))
            }
            assertEquals(t.net, Ledger.balanceSeries(data.entries, null, c, today, ChartRange.YEAR).last())
        }
        // Settled people are not "owing" anyone; nextDue ignores them.
        val due = Ledger.nextDue(data.people, data.entries)
        if (due != null) assertTrue(Ledger.balance(data.entries, due.pid, Cur.USD) != 0L || Ledger.balance(data.entries, due.pid, Cur.LBP) != 0L)
        for (p in data.people) assertTrue(Ledger.reminderText(p, data.entries).isNotEmpty())
    }

    @Test fun searchAndFiltersPartition() {
        val all = Finance.search(data, TxFilter())
        assertEquals(data.txs.size + Finance.debtTxs(data).size, all.size)
        val parts = listOf("i", "e", "t", "d").sumOf { Finance.search(data, TxFilter(type = it)).size }
        assertEquals(all.count { it.kind != TxKind.GOAL } , parts)
        for (c in Cur.entries) assertEquals(all.count { it.c == c }, Finance.search(data, TxFilter(cur = c)).size)
        val month = Finance.search(data, TxFilter(from = "2026-11-01", to = "2026-11-30"))
        assertTrue(month.all { it.d.startsWith("2026-11") })
        assertEquals(all.count { it.d.startsWith("2026-11") }, month.size)
        assertTrue(Finance.search(data, TxFilter(q = "غدا")).isNotEmpty())
        assertTrue(Finance.search(data, TxFilter(q = "احمد")).isNotEmpty())
        // Newest first, with ties by time.
        val sorted = all.map { it.d }
        assertEquals(sorted.sortedDescending(), sorted)
        // Each category filter takes sub-categories of the group.
        val food = Finance.search(data, TxFilter(cats = setOf("food")))
        assertTrue(food.all { Cats.top(it.cat, data.cats) == "food" })
    }

    @Test fun deletesKeepBooksClean() {
        val d2 = Finance.deleteAccount(data, "a5")
        assertTrue(d2.txs.none { it.acc == "a5" || it.to == "a5" }); assertTrue(d2.recurring.none { it.acc == "a5" })
        assertTrue(d2.goals.all { g -> g.contribs.none { it.acc == "a5" } })
        assertTrue(d2.entries.none { it.acc == "a5" })
        // Every linked contribution still has its movement.
        for (g in d2.goals) for (c in g.contribs) if (c.lk) assertTrue("${g.id} ${c.id}", d2.txs.any { it.id == c.id })
        // Deleting a movement.
        val t = data.txs.first { it.kind == TxKind.EXPENSE }
        assertEquals(Finance.balance(data, t.acc, t.c) + t.a, Finance.balance(Finance.deleteTx(data, t.id), t.acc, t.c))
    }

    @Test fun heavyUseStaysQuick() {
        val heavy = SampleData.live(density = 4)
        Perf.log("PERF heavy txs=${heavy.txs.size}")
        val t1 = ms("heavy: year trend both currencies (fast)") { for (c in Cur.entries) Stats.dailyBalances(heavy, c, today.minusDays(364), today) }
        val t2 = ms("heavy: all-movements search") { repeat(5) { Finance.search(heavy, TxFilter(q = "كاش مطعم")) } }
        val t3 = ms("heavy: encode+decode") { Ledger.decode(Ledger.encode(heavy)) }
        assertTrue(t1 < 500 && t2 < 3000 && t3 < 3000)
    }

    @Test fun performanceOfSixMonths() {
        val big = SampleData.live()
        var series = 0
        val t1 = ms("balance trend, 365 days x 2 currencies") { for (c in Cur.entries) series += Stats.dailySeries({ Stats.balanceOn(big, c, it) }, today.minusDays(364), today).size }
        val t2 = ms("account trend 30 days x 6 accounts x 2") { for (a in big.accounts) for (c in Cur.entries) Stats.dailySeries({ Stats.accountBalanceOn(big, a.id, c, it) }, today.minusDays(29), today) }
        val t3 = ms("all-movements search (query)") { repeat(10) { Finance.search(big, TxFilter(q = "كاش مطعم")) } }
        val t4 = ms("stats flow+categories+top+weeks") { for (c in Cur.entries) { Stats.flow(big, c, today.minusDays(90), today); Stats.expenseByCategory(big, c, today.minusDays(90), today); Stats.topExpenses(big, c, today.minusDays(90), today, 5); Stats.weeklyExpenses(big, c, today, 13) } }
        val t5 = ms("encode+decode") { Ledger.decode(Ledger.encode(big)) }
        val t6 = ms("recurrence run") { Recurrence.run(SampleData.build(), today) }
        val t7 = ms("balances of all accounts x100") { repeat(100) { for (a in big.accounts) for (c in Cur.entries) Finance.balance(big, a.id, c) } }
        val t8 = ms("debts: order+series x100") { repeat(100) { Ledger.order(big.people, big.entries, "", null, SortBy.BALANCE); Ledger.balanceSeries(big.entries, null, Cur.USD, today, ChartRange.YEAR) } }
        println("PERF series=$series")
        assertTrue("trend too slow: $t1", t1 < 3000)
        assertTrue(t2 < 3000 && t3 < 3000 && t4 < 3000 && t5 < 3000 && t6 < 3000 && t7 < 3000 && t8 < 3000)
    }
}
