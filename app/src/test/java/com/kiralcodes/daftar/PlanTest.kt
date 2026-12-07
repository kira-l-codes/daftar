package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanTest {
    private val base = LedgerData(
        accounts = listOf(Account("a1", "كاش", 100000, 0), Account("a2", "Whish", 0, 0)),
        txs = listOf(
            Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 32000, "food.grocery", "2026-12-03"),
            Tx("t2", TxKind.EXPENSE, "a1", "", Cur.USD, 5000, "food.cafe", "2026-12-09"),
            Tx("t3", TxKind.EXPENSE, "a1", "", Cur.USD, 9999, "food", "2026-11-30"),
            Tx("t4", TxKind.EXPENSE, "a1", "", Cur.LBP, 8950000, "shop", "2026-12-05"),
            Tx("t5", TxKind.INCOME, "a1", "", Cur.USD, 200000, "salary", "2026-12-01"),
        ),
        budgets = listOf(Budget("b1", "food", Cur.USD, 40000), Budget("b2", "shop", Cur.LBP, 8000000)),
        rate = 89500,
    )

    @Test fun spentCountsTheCategoryAndItsSubCategoriesInThatMonthAndCurrencyOnly() {
        assertEquals(37000L, Plans.spent(base, base.budgets[0], "2026-12"))
        assertEquals(8950000L, Plans.spent(base, base.budgets[1], "2026-12"))
    }

    @Test fun aSubCategoryBudgetCountsOnlyItself() {
        val b = Budget("bx", "food.grocery", Cur.USD, 40000)
        assertEquals(32000L, Plans.spent(base, b, "2026-12"))
    }

    @Test fun stateWarnsFromEightyPercentAndFlagsOverTheCap() {
        assertEquals(BudgetState.OK, Plans.state(31999, 40000))
        assertEquals(BudgetState.NEAR, Plans.state(32000, 40000))
        assertEquals(BudgetState.NEAR, Plans.state(40000, 40000))
        assertEquals(BudgetState.OVER, Plans.state(40001, 40000))
        val rows = Plans.rows(base, "2026-12")
        assertEquals(BudgetState.NEAR, rows[0].state)
        assertEquals(3000L, rows[0].remaining)
        assertEquals(BudgetState.OVER, rows[1].state)
        assertEquals(950000L, rows[1].over)
        assertEquals(100, rows[1].percent)
    }

    @Test fun theMonthCardConvertsLiraOnlyWithARate() {
        assertEquals(37000L + 10000L to 40000L + 8939L, Plans.monthTotal(base, "2026-12"))
        assertEquals(37000L to 40000L, Plans.monthTotal(base.copy(rate = 0), "2026-12"))
        assertNull(Plans.monthTotal(LedgerData(), "2026-12"))
    }

    @Test fun percentRoundsHalfUpAndNeverGoesNegative() {
        assertEquals(42, Plans.percent(4200, 10000))
        assertEquals(0, Plans.percent(0, 10000))
        assertEquals(0, Plans.percent(5, 0))
        assertEquals(100, Plans.percent(20000, 10000))
        assertEquals(200, Plans.percentRaw(20000, 10000))
        assertEquals(1, Plans.percent(1, 200))
    }

    private val goal = Goal(
        "g1", "سيارة", "car", Cur.USD, 1000000, "2027-10-15",
        listOf(Contribution("c1", "a2", Cur.USD, 20000, "2026-12-18"), Contribution("c2", "a1", Cur.USD, 400000, "2026-12-10")),
    )

    @Test fun goalProgressAndMonthlyAmount() {
        assertEquals(420000L, Plans.saved(goal))
        assertEquals(580000L, Plans.remaining(goal))
        assertEquals(42, Plans.goalPercent(goal))
        val today = LocalDate.of(2026, 12, 20)
        assertEquals(10, Plans.monthsLeft(goal, today))
        assertEquals(58000L, Plans.perMonth(goal, today))
        assertEquals(0L, Plans.perMonth(goal.copy(target = 400000), today))
        assertEquals(1, Plans.monthsLeft(goal.copy(date = "2026-12-30"), today))
    }

    @Test fun aLiraContributionToADollarGoalCountsAtTheRateItWasSavedWith() {
        assertEquals(5000L, Plans.convert(4475000, Cur.LBP, Cur.USD, 89500))
        assertEquals(4475000L, Plans.convert(5000, Cur.USD, Cur.LBP, 89500))
        assertEquals(700L, Plans.convert(700, Cur.USD, Cur.USD, 0))
        assertNull(Plans.convert(4475000, Cur.LBP, Cur.USD, 0))
        val c = Contribution("c", "a1", Cur.LBP, 4475000, "2026-12-10", 5000, 89500)
        assertEquals(5000L, Plans.approxIn(c, Cur.USD))
        assertNull(Plans.approxIn(goal.contribs[0], Cur.USD))
        val g = goal.copy(contribs = goal.contribs + c)
        assertEquals(425000L, Plans.saved(g))
        val d = base.copy(goals = listOf(g))
        assertEquals(d, Ledger.decode(Ledger.encode(d)))
    }

    @Test fun monthlyFlowListsOldestFirstAndLeavesOutTransfers() {
        val f = Plans.monthlyFlow(base, LocalDate.of(2026, 12, 20), 3)
        assertEquals(listOf("2026-10", "2026-11", "2026-12"), f.map { it.first })
        assertEquals(Triple("2026-11", 0L, 9999L), f[1])
        assertEquals(Triple("2026-12", 200000L, 32000L + 5000L + 10000L), f[2])
        assertEquals(null, Plans.change(5, 0))
        assertEquals(12, Plans.change(112, 100))
    }

    @Test fun budgetsAndGoalsSurviveABackupRoundTrip() {
        val d = base.copy(goals = listOf(goal))
        assertEquals(d, Ledger.decode(Ledger.encode(d)))
    }

    @Test fun anOlderBackupLoadsWithNoBudgetsOrGoals() {
        val d = Ledger.decode("""{"v":1,"people":[],"entries":[],"accounts":[{"id":"a1","name":"كاش","ou":0,"ol":0}],"txs":[],"cats":[],"rate":89500}""")!!
        assertTrue(d.budgets.isEmpty() && d.goals.isEmpty())
        assertEquals(89500L, d.rate)
    }

    @Test fun badBudgetAndGoalRowsAreDropped() {
        val text = """{"v":1,"accounts":[{"id":"a1","name":"كاش"}],
            "budgets":[{"id":"b1","cat":"food","c":"usd","l":100},{"id":"b1","cat":"food","c":"usd","l":100},{"id":"b2","cat":"","c":"usd","l":5},{"id":"b3","cat":"shop","c":"usd","l":0},{"id":"b4","cat":"shop","c":"eur","l":9}],
            "goals":[{"id":"g1","name":"x","c":"usd","t":500,"d":"2027-01-01","cs":[{"id":"k1","acc":"a1","c":"usd","a":5,"d":"2026-12-01"},{"id":"k2","acc":"zz","c":"usd","a":5,"d":"2026-12-01"},{"id":"k3","acc":"a1","c":"lbp","a":5,"d":"2026-12-01"},{"id":"k5","acc":"a1","c":"lbp","a":5,"d":"2026-12-01","v":1,"r":0},{"id":"k4","acc":"a1","c":"usd","a":0,"d":"2026-12-01"}]},
              {"id":"g2","name":"","c":"usd","t":5,"d":"2027-01-01"},{"id":"g3","name":"y","c":"usd","t":5,"d":"nope"},{"id":"g4","name":"z","c":"usd","t":0,"d":"2027-01-01"}]}"""
        val d = Ledger.decode(text)!!
        assertEquals(listOf("b1"), d.budgets.map { it.id })
        assertEquals(listOf("g1"), d.goals.map { it.id })
        assertEquals(listOf("k1"), d.goals[0].contribs.map { it.id })
    }

    @Test fun deletingAnAccountDropsItsGoalContributions() {
        val d = base.copy(goals = listOf(goal))
        val after = Finance.deleteAccount(d, "a2")
        assertEquals(listOf("c2"), after.goals[0].contribs.map { it.id })
    }

    @Test fun goalDatesAreDayMonthYear() {
        assertEquals(LocalDate.of(2027, 1, 1), Plans.parseDmy("01012027"))
        assertNull(Plans.parseDmy("31022027")); assertNull(Plans.parseDmy("0101")); assertNull(Plans.parseDmy("01011999"))
        assertEquals("01/01/2027", Plans.dmy("2027-01-01"))
        assertEquals("15/03/2027", Plans.dmy("2027-03-15"))
    }

    private fun linked(): LedgerData {
        val c = Contribution("k9", "a1", Cur.USD, 25000, "2026-12-20", 25000, 0, false)
        return Plans.contribute(base.copy(goals = listOf(goal.copy(contribs = emptyList()))), "g1", c)
    }

    @Test fun aContributionTakesTheMoneyOutOfTheAccount() {
        val before = Finance.balance(base, "a1", Cur.USD)
        val d = linked()
        assertEquals(before - 25000L, Finance.balance(d, "a1", Cur.USD))
        assertTrue(d.goals[0].contribs.single().lk)
        val t = d.txs.single { it.kind == TxKind.GOAL }
        assertEquals("k9", t.id); assertEquals("g1", t.to)
    }

    @Test fun aGoalMovementIsNotAnExpenseOrIncome() {
        val d = linked()
        assertEquals(Finance.monthTotals(base.txs, "2026-12", Cur.USD), Finance.monthTotals(d.txs, "2026-12", Cur.USD))
        assertEquals(Plans.spent(base, base.budgets[0], "2026-12"), Plans.spent(d, d.budgets[0], "2026-12"))
        assertEquals(Plans.monthlyFlow(base, LocalDate.of(2026, 12, 20), 3), Plans.monthlyFlow(d, LocalDate.of(2026, 12, 20), 3))
        assertEquals(Finance.monthCombined(base, "2026-12"), Finance.monthCombined(d, "2026-12"))
    }

    @Test fun removingALinkedContributionGivesTheMoneyBack() {
        val before = Finance.balance(base, "a1", Cur.USD)
        val d = Plans.removeContribution(linked(), "g1", "k9")
        assertEquals(before, Finance.balance(d, "a1", Cur.USD))
        assertTrue(d.txs.none { it.kind == TxKind.GOAL } && d.goals[0].contribs.isEmpty())
    }

    @Test fun deletingTheGoalMovementDropsTheContribution() {
        val d = Finance.deleteTx(linked(), "k9")
        assertTrue(d.txs.none { it.kind == TxKind.GOAL } && d.goals[0].contribs.isEmpty())
    }

    @Test fun deletingALinkedGoalGivesTheMoneyBackButARecordOnlyOneChangesNothing() {
        val before = Finance.balance(base, "a1", Cur.USD)
        assertEquals(before, Finance.balance(Plans.deleteGoal(linked(), "g1"), "a1", Cur.USD))
        val rec = base.copy(goals = listOf(goal))
        assertEquals(Finance.balance(rec, "a1", Cur.USD), Finance.balance(Plans.deleteGoal(rec, goal.id), "a1", Cur.USD))
        assertEquals(rec.txs, Plans.deleteGoal(rec, goal.id).txs)
    }

    @Test fun aMixedCurrencyContributionTakesItsOwnCurrencyFromTheAccount() {
        val c = Contribution("k8", "a1", Cur.LBP, 8950000, "2026-12-20", 10000, 89500, false)
        val d = Plans.contribute(base.copy(goals = listOf(goal.copy(contribs = emptyList()))), "g1", c)
        assertEquals(Finance.balance(base, "a1", Cur.LBP) - 8950000L, Finance.balance(d, "a1", Cur.LBP))
        assertEquals(Finance.balance(base, "a1", Cur.USD), Finance.balance(d, "a1", Cur.USD))
    }

    @Test fun linkedContributionsAndGoalMovementsSurviveABackup() {
        val d = linked()
        assertEquals(d, Ledger.decode(Ledger.encode(d)))
    }

    @Test fun a160BackupKeepsItsRecordsAndNoBalanceMoves() {
        val text = """{"v":1,"accounts":[{"id":"a1","name":"كاش","ou":100000,"ol":0}],"txs":[],
            "goals":[{"id":"g1","name":"x","icon":"car","c":"usd","t":500000,"d":"2027-01-01","cs":[{"id":"k1","acc":"a1","c":"usd","a":20000,"d":"2026-12-01","v":20000,"r":0}]}]}"""
        val d = Ledger.decode(text)!!
        assertEquals(100000L, Finance.balance(d, "a1", Cur.USD))
        assertTrue(!d.goals[0].contribs[0].lk)
        assertEquals(100000L, Finance.balance(Plans.removeContribution(d, "g1", "k1"), "a1", Cur.USD))
    }

    @Test fun aLinkFlagWithNoMatchingMovementIsIgnored() {
        val text = """{"v":1,"accounts":[{"id":"a1","name":"كاش","ou":100000,"ol":0}],"txs":[],
            "goals":[{"id":"g1","name":"x","c":"usd","t":500000,"d":"2027-01-01","cs":[{"id":"k1","acc":"a1","c":"usd","a":20000,"d":"2026-12-01","lk":true}]}]}"""
        assertTrue(!Ledger.decode(text)!!.goals[0].contribs[0].lk)
    }

    @Test fun accountAndCategoryIconsSurviveABackupAndOldOnesHaveNone() {
        val d = LedgerData(accounts = listOf(Account("a1", "كاش", 0, 0, "wallet")), cats = listOf(Category("c1", "قهوة", "", false, "coffee")))
        val back = Ledger.decode(Ledger.encode(d))!!
        assertEquals("wallet", back.accounts[0].ic)
        assertEquals("coffee", Cats.icon("c1", back.cats))
        assertEquals("", Ledger.decode("""{"v":1,"accounts":[{"id":"a1","name":"x"}]}""")!!.accounts[0].ic)
    }

    @Test fun timesAreTwentyFourHourAndOptional() {
        assertTrue(Finance.validTime("00:00") && Finance.validTime("23:59") && Finance.validTime("09:05"))
        assertTrue(!Finance.validTime("24:00") && !Finance.validTime("12:60") && !Finance.validTime("9:05") && !Finance.validTime(""))
        assertEquals("18:42", Finance.timeFromDigits("1842"))
        assertNull(Finance.timeFromDigits("184")); assertNull(Finance.timeFromDigits("2561"))
    }

    @Test fun sameDayMovementsGoByTimeAndOldOnesWithoutATimeComeLast() {
        val txs = listOf(
            Tx("a", TxKind.EXPENSE, "a1", "", Cur.USD, 1, "food", "2026-12-05"),
            Tx("b", TxKind.EXPENSE, "a1", "", Cur.USD, 1, "food", "2026-12-05", "", "09:00"),
            Tx("c", TxKind.EXPENSE, "a1", "", Cur.USD, 1, "food", "2026-12-05", "", "18:30"),
            Tx("d", TxKind.EXPENSE, "a1", "", Cur.USD, 1, "food", "2026-12-06"),
        )
        assertEquals(listOf("d", "c", "b", "a"), Finance.newestFirst(txs).map { it.id })
    }

    @Test fun theTimeSurvivesABackupAndOldMovementsHaveNone() {
        val d = LedgerData(accounts = listOf(Account("a1", "كاش")), txs = listOf(Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 5, "food", "2026-12-05", "", "18:42")))
        assertEquals(d, Ledger.decode(Ledger.encode(d)))
        val old = Ledger.decode("""{"v":1,"accounts":[{"id":"a1","name":"x"}],"txs":[{"id":"t1","k":"e","acc":"a1","c":"usd","a":5,"cat":"food","d":"2026-12-05"},{"id":"t2","k":"e","acc":"a1","c":"usd","a":5,"cat":"food","d":"2026-12-05","tm":"99:99"}]}""")!!
        assertEquals(listOf("", ""), old.txs.map { it.tm })
    }

    @Test fun datesAreNumericEverywhere() {
        assertEquals("05/12/2026", arabicDate("2026-12-05"))
        assertEquals("01/12/2026", Finance.dayText("2026-12-01", LocalDate.of(2026, 12, 20)))
        assertEquals("اليوم", Finance.dayText("2026-12-20", LocalDate.of(2026, 12, 20)))
        assertEquals("12/2026", Finance.monthName(LocalDate.of(2026, 12, 20)))
    }
}
