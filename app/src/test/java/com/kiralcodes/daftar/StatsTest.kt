package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private val base = LedgerData(
        people = listOf(Person("p1", "أحمد")),
        accounts = listOf(Account("a1", "كاش", 100000, 5000000), Account("a2", "Whish", 0, 0)),
        txs = listOf(
            Tx("t1", TxKind.INCOME, "a1", "", Cur.USD, 200000, "salary", "2026-12-01"),
            Tx("t2", TxKind.EXPENSE, "a1", "", Cur.USD, 32000, "food.grocery", "2026-12-03"),
            Tx("t3", TxKind.EXPENSE, "a1", "", Cur.USD, 5000, "food.cafe", "2026-12-04"),
            Tx("t4", TxKind.EXPENSE, "a2", "", Cur.LBP, 8950000, "shop", "2026-12-05"),
            Tx("t5", TxKind.TRANSFER, "a1", "a2", Cur.USD, 10000, "", "2026-12-06"),
            Tx("t6", TxKind.GOAL, "a1", "g1", Cur.USD, 20000, "", "2026-12-07"),
            Tx("t7", TxKind.INCOME, "a2", "", Cur.LBP, 1000000, "salary", "2026-11-15"),
        ),
        entries = listOf(
            // Lent 50 USD from a1 on Dec 8: money out of the account.
            Entry("e1", "p1", Cur.USD, 5000, 1, "2026-12-08", acc = "a1"),
        ),
    )

    @Test fun balanceOnAddsOpeningAndMovementsUpToTheDay() {
        // Opening 1000.00; nothing before Dec 1.
        assertEquals(100000L, Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-11-30")))
        // + income 2000.00 on Dec 1.
        assertEquals(300000L, Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-01")))
        // Expenses, the transfer (net 0 across accounts) and the goal move all count by Dec 7.
        assertEquals(300000L - 32000L - 5000L - 20000L, Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-07")))
        // The debt lent from a1 on Dec 8 takes 50.00 out.
        assertEquals(300000L - 32000L - 5000L - 20000L - 5000L, Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-08")))
        // LBP: opening 5,000,000 minus the shop expense; the November income is in a2 which opened at 0.
        assertEquals(5000000L + 1000000L - 8950000L, Stats.balanceOn(base, Cur.LBP, LocalDate.parse("2026-12-31")))
    }

    @Test fun accountBalanceOnKeepsTransfersPerAccount() {
        // a1 USD: 100000 + 200000 - 32000 - 5000 - 10000 (transfer out) - 20000 (goal).
        assertEquals(233000L, Stats.accountBalanceOn(base, "a1", Cur.USD, LocalDate.parse("2026-12-07")))
        // a2 USD: 0 + 10000 (transfer in).
        assertEquals(10000L, Stats.accountBalanceOn(base, "a2", Cur.USD, LocalDate.parse("2026-12-07")))
        // The debt only touches a1.
        assertEquals(228000L, Stats.accountBalanceOn(base, "a1", Cur.USD, LocalDate.parse("2026-12-08")))
        assertEquals(10000L, Stats.accountBalanceOn(base, "a2", Cur.USD, LocalDate.parse("2026-12-08")))
    }

    @Test fun seriesSpreadsPointsAndEndsToday() {
        val s = Stats.series({ d -> Stats.balanceOn(base, Cur.USD, d) }, LocalDate.parse("2026-11-30"), LocalDate.parse("2026-12-08"), 5)
        assertEquals(5, s.size)
        assertEquals(100000L, s.first())
        assertEquals(Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-08")), s.last())
    }

    @Test fun dailySeriesHasOneValuePerDay() {
        val s = Stats.dailySeries({ d -> Stats.balanceOn(base, Cur.USD, d) }, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-08"))
        assertEquals(8, s.size)
        assertEquals(300000L, s[0]) // Dec 1: opening + income
        assertEquals(Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-08")), s[7])
        assertEquals(listOf(Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-12-08"))), Stats.dailySeries({ d -> Stats.balanceOn(base, Cur.USD, d) }, LocalDate.parse("2026-12-08"), LocalDate.parse("2026-12-08")))
    }

    @Test fun dayDeltaEqualsThatDaysMovements() {
        // Each day's balance is the day before plus that day's signed movements: income in, expenses and
        // goal moves out, transfers neutral across accounts, and tied debts moving their amount out or in.
        var prev = Stats.balanceOn(base, Cur.USD, LocalDate.parse("2026-11-30"))
        for (i in 1..8) {
            val d = LocalDate.parse("2026-11-30").plusDays(i.toLong())
            val cur = Stats.balanceOn(base, Cur.USD, d)
            val txDelta = base.txs.filter { it.c == Cur.USD && it.d == d.toString() }.sumOf {
                when (it.kind) { TxKind.INCOME -> it.a; TxKind.EXPENSE, TxKind.GOAL -> -it.a; TxKind.TRANSFER -> 0L }
            }
            val debtDelta = base.entries.filter { it.acc.isNotEmpty() && it.c == Cur.USD && it.d == d.toString() }.sumOf { it.s * it.a }
            assertEquals(prev + txDelta - debtDelta, cur)
            prev = cur
        }
    }

    @Test fun weekStartsOnMonday() {
        assertEquals(LocalDate.parse("2026-12-07"), Stats.weekStart(LocalDate.parse("2026-12-08"))) // Tuesday
        assertEquals(LocalDate.parse("2026-12-07"), Stats.weekStart(LocalDate.parse("2026-12-13"))) // Sunday
        assertEquals(LocalDate.parse("2026-12-07"), Stats.weekStart(LocalDate.parse("2026-12-07"))) // Monday itself
    }

    @Test fun flowCountsOnlyIncomeAndExpenseOfTheCurrencyInRange() {
        val f = Stats.flow(base, Cur.USD, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        assertEquals(3, f.count) // income + 2 expenses; transfer and goal never count
        assertEquals(200000L, f.income)
        assertEquals(37000L, f.expense)
        assertEquals(163000L, f.net)
        assertEquals(31, f.days)
        // 37000 / 31 = 1193.5... -> 1194 half up.
        assertEquals(1194L, f.perDay)
        // (200000 + 37000) / 3 = 79000 exactly.
        assertEquals(79000L, f.perRecord)
        // LBP in December: one expense, the November income stays out.
        val fl = Stats.flow(base, Cur.LBP, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        assertEquals(1, fl.count)
        assertEquals(0L, fl.income)
        assertEquals(8950000L, fl.expense)
    }

    @Test fun expenseByCategoryGroupsSubCategoriesAndSplitsCurrencies() {
        val rows = Stats.expenseByCategory(base, Cur.USD, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        assertEquals(1, rows.size)
        assertEquals("food" to 37000L, rows[0]) // grocery + cafe roll up to the top category
        val lbp = Stats.expenseByCategory(base, Cur.LBP, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        assertEquals(listOf("shop" to 8950000L), lbp)
    }

    @Test fun incomeByCategorySplitsCurrencies() {
        val usd = Stats.incomeByCategory(base, Cur.USD, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        assertEquals(listOf("salary" to 200000L), usd)
        val lbp = Stats.incomeByCategory(base, Cur.LBP, LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30"))
        assertEquals(listOf("salary" to 1000000L), lbp)
    }

    @Test fun topExpensesOrdersByAmountAndStaysInRange() {
        val tops = Stats.topExpenses(base, Cur.USD, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"), 5)
        assertEquals(listOf("t2", "t3"), tops.map { it.id })
        assertEquals(emptyList<Tx>(), Stats.topExpenses(base, Cur.USD, LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30"), 5))
    }

    @Test fun weeklyExpensesGroupsMondayToSunday() {
        // Dec 7 and Dec 8 are the same week (Mon Dec 7 - Sun Dec 13); Dec 3-5 the week before.
        val weeks = Stats.weeklyExpenses(base, Cur.USD, LocalDate.parse("2026-12-08"), 2)
        assertEquals(LocalDate.parse("2026-11-30"), weeks[0].first)
        assertEquals(37000L, weeks[0].second)
        assertEquals(LocalDate.parse("2026-12-07"), weeks[1].first)
        assertEquals(0L, weeks[1].second)
    }

    @Test fun weekLabelNamesThisAndLastWeek() {
        val today = LocalDate.parse("2026-12-08")
        assertEquals("هذا الأسبوع", Stats.weekLabel(LocalDate.parse("2026-12-07"), today))
        assertEquals("الأسبوع الماضي", Stats.weekLabel(LocalDate.parse("2026-11-30"), today))
        assertEquals("أسبوع 23/11/2026", Stats.weekLabel(LocalDate.parse("2026-11-23"), today))
    }

    @Test fun flowOfSumsAnAlreadyFilteredList() {
        val (inc, exp) = Stats.flowOf(base.txs, Cur.USD)
        assertEquals(200000L, inc)
        assertEquals(37000L, exp)
        assertEquals(1000000L to 8950000L, Stats.flowOf(base.txs, Cur.LBP))
    }
}
