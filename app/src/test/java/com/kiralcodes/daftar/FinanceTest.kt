package com.kiralcodes.daftar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class FinanceTest {
    // A real 1.3 backup: debts only, with a due date and a closed-balance entry.
    private val v13 = """{"v":1,"people":[{"id":"p1","name":"طارق"},{"id":"p2","name":"خالد"}],"entries":[
        {"id":"e1","p":"p1","c":"usd","a":20000,"s":1,"d":"2026-11-24","n":"قرض","due":"2026-12-20"},
        {"id":"e2","p":"p1","c":"lbp","a":5200000,"s":1,"d":"2026-11-04","n":"","due":""},
        {"id":"e3","p":"p2","c":"usd","a":12000,"s":-1,"d":"2026-11-12","n":"رصيد مُغلق","due":""}]}"""

    @Test fun anOldBackupLoadsWithAllDebtsAndNoAccounts() {
        val d = Ledger.decode(v13)!!
        assertEquals(listOf("طارق", "خالد"), d.people.map { it.name })
        assertEquals(3, d.entries.size)
        assertEquals("2026-12-20", d.entries[0].due)
        assertEquals(20000L, Ledger.balance(d.entries, "p1", Cur.USD))
        assertEquals(-12000L, Ledger.balance(d.entries, "p2", Cur.USD))
        assertTrue(d.accounts.isEmpty() && d.txs.isEmpty() && d.cats.isEmpty())
    }

    @Test fun savingAfterTheUpgradeKeepsEveryDebt() {
        val old = Ledger.decode(v13)!!
        val withMoney = old.copy(
            accounts = listOf(Account("a1", "كاش", 10000, 0)),
            txs = listOf(Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 500, "food", "2026-12-01")),
        )
        val back = Ledger.decode(Ledger.encode(withMoney))!!
        assertEquals(old.people, back.people)
        assertEquals(old.entries, back.entries)
        assertEquals(withMoney, back)
    }

    @Test fun theBackupStillHasThePeopleAndEntriesKeysOlderAppsRead() {
        val text = Ledger.encode(Ledger.decode(v13)!!.copy(accounts = listOf(Account("a1", "كاش"))))
        val root = org.json.JSONObject(text)
        assertEquals(1, root.getInt("v"))
        assertEquals(2, root.getJSONArray("people").length())
        assertEquals(3, root.getJSONArray("entries").length())
    }

    @Test fun anEmptyOrBlankStateStillLoads() {
        assertEquals(LedgerData(), Ledger.decode(null))
        assertEquals(LedgerData(), Ledger.decode(""))
        assertNull(Ledger.decode("not json"))
    }

    @Test fun badFinanceRowsAreDroppedButDebtsStay() {
        val raw = """{"v":1,"people":[{"id":"p","name":"س"}],"entries":[{"id":"e","p":"p","c":"usd","a":100,"s":1,"d":"2026-01-01"}],
          "accounts":[{"id":"a","name":"كاش","ou":-5,"ol":0},{"id":"a","name":"dup"},{"id":"","name":"x"},{"id":"b","name":"  "},{"id":"c","name":"Whish"}],
          "txs":[
            {"id":"t1","k":"e","acc":"a","c":"usd","a":100,"d":"2026-12-01","cat":"food"},
            {"id":"t2","k":"e","acc":"zzz","c":"usd","a":100,"d":"2026-12-01"},
            {"id":"t3","k":"t","acc":"a","to":"a","c":"usd","a":100,"d":"2026-12-01"},
            {"id":"t4","k":"t","acc":"a","to":"c","c":"usd","a":100,"d":"2026-12-01","cat":"food"},
            {"id":"t5","k":"e","acc":"a","c":"usd","a":0,"d":"2026-12-01"},
            {"id":"t6","k":"e","acc":"a","c":"usd","a":5,"d":"2026-13-45"},
            {"id":"t7","k":"x","acc":"a","c":"usd","a":5,"d":"2026-12-01"},
            {"id":"t1","k":"i","acc":"a","c":"usd","a":9,"d":"2026-12-01"}],
          "cats":[{"id":"k1","name":"قهوة","parent":"food"},{"id":"k1","name":"dup"},{"id":"k2","name":""}]}"""
        val d = Ledger.decode(raw)!!
        assertEquals(1, d.entries.size)
        assertEquals(listOf("a", "c"), d.accounts.map { it.id })
        assertEquals(0L, d.accounts[0].openUsd)
        assertEquals(listOf("t1", "t4"), d.txs.map { it.id })
        assertEquals("", d.txs[1].cat)
        assertEquals(listOf("k1"), d.cats.map { it.id })
    }

    private val data = LedgerData(
        accounts = listOf(Account("cash", "كاش", 10000, 5_000_000), Account("bank", "البنك", 50000, 0)),
        txs = listOf(
            Tx("1", TxKind.INCOME, "bank", "", Cur.USD, 20000, "salary", "2026-12-01"),
            Tx("2", TxKind.EXPENSE, "cash", "", Cur.USD, 2500, "food.grocery", "2026-12-02"),
            Tx("3", TxKind.EXPENSE, "cash", "", Cur.LBP, 450_000, "transport", "2026-12-02"),
            Tx("4", TxKind.TRANSFER, "bank", "cash", Cur.USD, 7000, "", "2026-12-03"),
            Tx("5", TxKind.EXPENSE, "cash", "", Cur.USD, 100, "food", "2026-11-30"),
        ),
    )

    @Test fun balancesFollowIncomeExpenseAndTransfersPerCurrency() {
        assertEquals(10000 - 2500 + 7000 - 100L, Finance.balance(data, "cash", Cur.USD))
        assertEquals(5_000_000 - 450_000L, Finance.balance(data, "cash", Cur.LBP))
        assertEquals(50000 + 20000 - 7000L, Finance.balance(data, "bank", Cur.USD))
        assertEquals(0L, Finance.balance(data, "bank", Cur.LBP))
        assertEquals(0L, Finance.balance(data, "nope", Cur.USD))
    }

    @Test fun aTransferMovesMoneyWithoutChangingTheTotal() {
        val before = Finance.balance(data, "cash", Cur.USD) + Finance.balance(data, "bank", Cur.USD)
        val without = data.copy(txs = data.txs.filterNot { it.kind == TxKind.TRANSFER })
        assertEquals(before, Finance.balance(without, "cash", Cur.USD) + Finance.balance(without, "bank", Cur.USD))
    }

    @Test fun monthTotalsLeaveOutTransfersAndOtherMonths() {
        assertEquals(20000L to 2500L, Finance.monthTotals(data.txs, "2026-12", Cur.USD))
        assertEquals(0L to 450_000L, Finance.monthTotals(data.txs, "2026-12", Cur.LBP))
        assertEquals(0L to 100L, Finance.monthTotals(data.txs, "2026-11", Cur.USD))
    }

    @Test fun recentIsNewestDayFirstAndLaterEntryFirstOnTheSameDay() {
        assertEquals(listOf("4", "3", "2", "1"), Finance.recent(data.txs, 4).map { it.id })
    }

    @Test fun deletingAnAccountRemovesItsMovementsAndTouchesNoDebt() {
        val withDebts = data.copy(people = listOf(Person("p", "س")), entries = listOf(Entry("e", "p", Cur.USD, 100, 1, "2026-01-01")))
        val after = Finance.deleteAccount(withDebts, "cash")
        assertEquals(listOf("bank"), after.accounts.map { it.id })
        assertEquals(listOf("1"), after.txs.map { it.id })
        assertEquals(withDebts.people, after.people)
        assertEquals(withDebts.entries, after.entries)
        assertEquals(4, Finance.touching(withDebts, "cash"))
    }

    @Test fun mostUsedCategoriesFillFromTheDefaults() {
        assertEquals(listOf("food.grocery", "transport", "food.restaurant", "bills"), Finance.mostUsed(emptyList(), TxKind.EXPENSE, emptyList(), 4))
        val used = Finance.mostUsed(data.txs + data.txs.filter { it.cat == "transport" }, TxKind.EXPENSE, emptyList(), 3)
        assertEquals("transport", used[0])
        assertEquals(listOf("salary", "freelance", "gift"), Finance.mostUsed(emptyList(), TxKind.INCOME, emptyList(), 3))
    }

    @Test fun categoryNamesIconsAndCustomOnes() {
        val custom = listOf(Category("k1", "قهوة", "food"), Category("k2", "هوايات", ""), Category("k3", "طيران", "k2"), Category("k4", "مكافأة", "", true))
        assertEquals("بقالة", Cats.name("food.grocery", custom))
        assertEquals("طعام وشراب", Cats.name("food", custom))
        assertEquals("قهوة", Cats.name("k1", custom))
        assertEquals("food", Cats.icon("k1", custom))
        assertEquals("بدون فئة", Cats.name("", custom))
        assertEquals("مطاعم", Cats.chipName("food.restaurant", custom))
        val groups = Cats.groups(TxKind.EXPENSE, custom)
        assertTrue(groups.first { it.id == "food" }.subs.any { it.first == "k1" })
        assertEquals(listOf("k2" to "عام", "k3" to "طيران"), groups.first { it.id == "k2" }.subs)
        assertFalse(groups.any { it.id == "k4" })
        assertTrue(Cats.groups(TxKind.INCOME, custom).any { it.id == "k4" })
        assertEquals("shop", Cats.groups(TxKind.EXPENSE, emptyList())[1].id)
    }

    @Test fun dayTextReadsTodayYesterdayOrTheDate() {
        val today = LocalDate.of(2026, 12, 3)
        assertEquals("اليوم", Finance.dayText("2026-12-03", today))
        assertEquals("أمس", Finance.dayText("2026-12-02", today))
        assertEquals("01/12/2026", Finance.dayText("2026-12-01", today))
    }

    // ---------- the keypad ----------

    private fun type(vararg keys: String): String = keys.fold("") { e, k -> Calc.press(e, k) }

    @Test fun keypadTypesNumbersAndRefusesNonsense() {
        assertEquals("125", type("1", "2", "5"))
        assertEquals("5", type("0", "5"))
        assertEquals("0.5", type(".", "5"))
        assertEquals("1.25", type("1", ".", "2", ".", "5"))
        assertEquals("1.25", type("1", ".", "2", "5", "7"))
        assertEquals("", type("+"))
        assertEquals("5-", type("5", "+", "-"))
        assertEquals("12", type("1", "2", "3", "⌫"))
        assertEquals("", type("⌫"))
        assertEquals("3+0.5", type("3", "+", ".", "5"))
        assertEquals(12, type(*Array(15) { "7" }).length)
    }

    @Test fun keypadEvaluatesWithPrecedence() {
        assertEquals(BigDecimal("14"), Calc.evaluate("2+3×4"))
        assertEquals(BigDecimal("2.5"), Calc.evaluate("10÷4")?.stripTrailingZeros())
        assertEquals(BigDecimal("7"), Calc.evaluate("10-4+1")?.stripTrailingZeros())
        assertEquals(BigDecimal("5"), Calc.evaluate("5+")?.stripTrailingZeros())
        assertNull(Calc.evaluate("5÷0"))
        assertNull(Calc.evaluate(""))
        assertTrue(Calc.hasOperator("2+3"))
        assertFalse(Calc.hasOperator("23"))
        assertFalse(Calc.hasOperator("23+"))
    }

    @Test fun keypadResultBecomesMinorUnits() {
        assertEquals(2500L, Calc.minor("25", Cur.USD))
        assertEquals(1234L, Calc.minor("12.34", Cur.USD))
        assertEquals(333L, Calc.minor("10÷3", Cur.USD))
        assertEquals(1_500_000L, Calc.minor("1500000", Cur.LBP))
        assertEquals(3L, Calc.minor("10÷3", Cur.LBP))
        assertNull(Calc.minor("0", Cur.USD))
        assertNull(Calc.minor("5-9", Cur.USD))
        assertNull(Calc.minor("0.001", Cur.USD))
        assertEquals("25", Calc.fromMinor(2500, Cur.USD))
        assertEquals("12.34", Calc.fromMinor(1234, Cur.USD))
        assertEquals("1500000", Calc.fromMinor(1_500_000, Cur.LBP))
    }

    @Test fun keypadDisplayGroupsThousands() {
        assertEquals("0", Calc.display(""))
        assertEquals("1,500,000", Calc.display("1500000"))
        assertEquals("1,200.5 + 30", Calc.display("1200.5+30"))
    }

    @Test fun rateAndShowTotalSurviveBackupAndOldBackupsHaveNone() {
        val d = LedgerData(accounts = listOf(Account("a1", "كاش", 100, 0)), rate = 89_500L, showTotal = false)
        val back = Ledger.decode(Ledger.encode(d))!!
        assertEquals(89_500L, back.rate)
        assertEquals(false, back.showTotal)
        val old = Ledger.decode("""{"v":1,"people":[],"entries":[]}""")!!
        assertEquals(0L, old.rate)
        assertEquals(true, old.showTotal)
        assertEquals(0L, Ledger.decode("""{"v":1,"people":[],"entries":[],"rate":-5}""")!!.rate)
    }

    @Test fun combinedTotalConvertsLiraAtOneRateAndStaysOffWithoutOne() {
        val acc = listOf(Account("a1", "كاش", openUsd = 100_000, openLbp = 8_950_000), Account("a2", "Whish", openUsd = 20_000))
        val none = LedgerData(accounts = acc)
        assertEquals(null, Finance.combined(none, null))
        val d = none.copy(rate = 89_500L)
        // 1,000 dollars + 200 dollars + 8,950,000 lira = 100 dollars
        assertEquals(130_000L, Finance.combined(d, null))
        assertEquals(110_000L, Finance.combined(d, "a1"))
        assertEquals(null, Finance.combined(d.copy(showTotal = false), null))
        assertEquals(100L, Finance.usdCents(89_500L, 89_500L))
        assertEquals(0L, Finance.usdCents(5_000L, 0L))
    }

    @Test fun monthAndCategoryTotalsConvertWithTheSameRate() {
        val d = LedgerData(
            accounts = listOf(Account("a1", "كاش")),
            txs = listOf(
                Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 1_000, "food.grocery", "2026-12-01"),
                Tx("t2", TxKind.EXPENSE, "a1", "", Cur.LBP, 895_000, "food.cafe", "2026-12-02"),
                Tx("t3", TxKind.INCOME, "a1", "", Cur.USD, 5_000, "salary", "2026-12-02"),
                Tx("t4", TxKind.EXPENSE, "a1", "", Cur.USD, 700, "transport", "2026-11-30"),
            ),
            rate = 89_500L,
        )
        assertEquals(5_000L to 2_000L, Finance.monthCombined(d, "2026-12"))
        val cats = Finance.expenseByCategory(d, "2026-12")
        assertEquals(listOf("food" to 2_000L), cats)
        // without a rate, lira expenses are left out of the dollar donut
        assertEquals(listOf("food" to 1_000L), Finance.expenseByCategory(d.copy(rate = 0L), "2026-12"))
        assertEquals("food", Cats.top("food.cafe", emptyList()))
        assertEquals("food", Cats.top("custom1", listOf(Category("custom1", "x", "food"))))
    }

    // ---------- debts tied to accounts (1.7) ----------

    private val linked = LedgerData(
        listOf(Person("p1", "أحمد")),
        listOf(
            Entry("e1", "p1", Cur.USD, 5_000, 1, "2026-12-07", "", "", "a1", "14:30", DebtKind.LEND),
            Entry("e2", "p1", Cur.USD, 2_000, -1, "2026-12-07", "", "", "a1", "15:00", DebtKind.GOT),
            Entry("e3", "p1", Cur.LBP, 900_000, 1, "2026-12-07", "", "", "a1", "", DebtKind.LEND),
            Entry("e4", "p1", Cur.USD, 7_000, 1, "2026-12-01"),
        ),
        accounts = listOf(Account("a1", "كاش", openUsd = 10_000, openLbp = 1_000_000)),
    )

    @Test fun aLinkedDebtMovesTheAccountByMinusSignTimesAmount() {
        assertEquals(10_000L - 5_000 + 2_000, Finance.balanceOf(linked, "a1", Cur.USD))
        assertEquals(1_000_000L - 900_000, Finance.balanceOf(linked, "a1", Cur.LBP))
    }

    @Test fun linkedDebtsShowAsMovementsAndNeverAsIncomeOrExpenseTotals() {
        val m = Finance.debtTxs(linked)
        assertEquals(listOf("debt:e1", "debt:e2", "debt:e3"), m.map { it.id })
        assertEquals(TxKind.EXPENSE, m[0].kind)
        assertEquals(TxKind.INCOME, m[1].kind)
        assertEquals(0L to 0L, Finance.monthTotals(linked.txs, "2026-12", Cur.USD))
    }

    @Test fun linkedDebtsSurviveABackupRoundTripAndOldOnesStayUnlinked() {
        val back = Ledger.decode(Ledger.encode(linked))!!
        assertEquals(linked.entries, back.entries)
        val old = Ledger.decode(v13)!!
        assertTrue(old.entries.all { it.acc.isEmpty() && it.tm.isEmpty() && it.k.isEmpty() })
        assertFalse(Ledger.encode(old).contains("\"acc\""))
    }

    @Test fun aDebtPointingAtAMissingAccountLoadsUnlinked() {
        val json = Ledger.encode(linked).replace("\"acc\":\"a1\"", "\"acc\":\"zzz\"")
        assertTrue(Ledger.decode(json)!!.entries.all { it.acc.isEmpty() })
    }

    @Test fun deletingAnAccountKeepsItsDebtsAndUnlinksThem() {
        val d = Finance.deleteAccount(linked, "a1")
        assertEquals(4, d.entries.size)
        assertTrue(d.entries.all { it.acc.isEmpty() })
    }

    @Test fun closingABalanceLeavesLinkedEntriesAlone() {
        val out = Ledger.closeBalance(linked.entries, "p1", Cur.USD, "2026-12-08", "c1")
        assertEquals(10_000L - 5_000 + 2_000, Finance.balanceOf(linked.copy(entries = out), "a1", Cur.USD))
        assertTrue(out.any { it.id == "e1" } && out.any { it.id == "e2" })
        assertFalse(out.any { it.id == "e4" })
    }

    @Test fun nextDueIsTheEarliestOpenOne() {
        val people = listOf(Person("p1", "أ"), Person("p2", "ب"))
        val es = listOf(
            Entry("a", "p1", Cur.USD, 100, 1, "2026-12-01", "", "2026-12-30"),
            Entry("b", "p2", Cur.USD, 100, 1, "2026-12-01", "", "2026-12-20"),
            Entry("c", "p2", Cur.USD, 100, -1, "2026-12-02"),
        )
        assertEquals(DueItem("p1", "2026-12-30"), Ledger.nextDue(people, es))
    }

    // ---------- 1.18.1: the check behind the "balance goes below zero" warning ----------

    private val warnAcc = LedgerData(accounts = listOf(Account("a1", "كاش", 50000, 0)))

    @Test fun incomeNeverTriggersTheOverdrawCheck() {
        val inc = Tx("n1", TxKind.INCOME, "a1", "", Cur.LBP, 999999, "", "2026-12-08")
        assertNull(Finance.balanceAfterSave(warnAcc, inc))
    }

    @Test fun anExpenseWithinTheBalanceIsFine() {
        val ex = Tx("n1", TxKind.EXPENSE, "a1", "", Cur.USD, 50000, "food", "2026-12-08")
        assertEquals(0L, Finance.balanceAfterSave(warnAcc, ex))
    }

    @Test fun aLiraExpenseOnADollarsOnlyAccountLeavesTheDollarsAlone() {
        val ex = Tx("n1", TxKind.EXPENSE, "a1", "", Cur.LBP, 100000, "food", "2026-12-08")
        assertEquals(-100000L, Finance.balanceAfterSave(warnAcc, ex))
        val next = warnAcc.copy(txs = warnAcc.txs + ex)
        assertEquals(50000L, Finance.balance(next, "a1", Cur.USD))
    }

    @Test fun aTransferChecksTheSourceAccountOnly() {
        val d = warnAcc.copy(accounts = warnAcc.accounts + Account("a2", "Whish"))
        val big = Tx("n1", TxKind.TRANSFER, "a1", "a2", Cur.USD, 60000, "", "2026-12-08")
        assertEquals(-10000L, Finance.balanceAfterSave(d, big))
        val small = Tx("n2", TxKind.TRANSFER, "a1", "a2", Cur.USD, 40000, "", "2026-12-08")
        assertEquals(10000L, Finance.balanceAfterSave(d, small))
    }

    @Test fun editingAMovementFreesItsOwnAmountBeforeTheCheck() {
        val old = Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 49000, "food", "2026-12-01")
        val d = warnAcc.copy(txs = listOf(old)) // the balance is 1000 with the old movement in place
        // Editing it to 50000 lands exactly on zero: a naive "balance minus amount" check would wrongly warn.
        assertEquals(0L, Finance.balanceAfterSave(d, old.copy(a = 50000)))
        assertEquals(-500L, Finance.balanceAfterSave(d, old.copy(a = 50500)))
    }
}
