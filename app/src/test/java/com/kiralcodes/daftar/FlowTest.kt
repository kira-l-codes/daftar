package com.kiralcodes.daftar

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Taps through the real screens: add an entry, see the balance, close it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class FlowTest {
    @get:Rule
    val compose = createComposeRule()

    private var saved: LedgerData? = null
    private var ids = 0

    private fun launch(start: LedgerData = LedgerData(), initial: Route = Route.Debts) {
        compose.setContent {
            val d = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(start) }
            DaftarScreen(
                data = d.value,
                onChange = { d.value = it; saved = it },
                today = { LocalDate.of(2026, 12, 1) },
                newId = { "id" + (++ids) },
                currentVersion = "1.0.0",
                initialRoute = initial,
            )
        }
    }

    // The editor's text fields, in layout order: amount, then name, then note.
    private fun typeInto(index: Int, text: String) {
        compose.onAllNodes(hasSetTextAction())[index].performTextInput(text)
    }

    private fun typeAmount(text: String) = typeInto(0, text)
    private fun typeName(text: String) = typeInto(1, text)

    @Test fun addingAnEntryCreatesPersonAndBalance() {
        launch()
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("سارة")
        typeAmount("120.5")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val d = saved!!
        assertEquals(listOf("سارة"), d.people.map { it.name })
        assertEquals(1, d.entries.size)
        val e = d.entries[0]
        assertEquals(12050L, e.a)
        assertEquals(1, e.s)
        assertEquals(Cur.USD, e.c)
        assertEquals("2026-12-01", e.d)
    }

    @Test fun missingAmountShowsAMessageAndSavesNothing() {
        launch()
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("سارة")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.onNode(hasText("اكتب مبلغ", substring = true)).assertExists()
        assertTrue(saved == null)
    }

    @Test fun directionIsPresetForANewEntry() {
        launch()
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("سارة")
        typeAmount("50")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, saved!!.entries[0].s)
    }

    @Test fun existingNameReusesThePerson() {
        val start = LedgerData(listOf(Person("p1", "Sara")), emptyList())
        launch(start)
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("sara ")
        compose.onNode(hasText("استلفت", substring = true)).performClick()
        typeAmount("5000")
        compose.onNodeWithText("ل.ل").performClick()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val d = saved!!
        assertEquals(1, d.people.size)
        assertEquals("p1", d.entries[0].p)
        assertEquals(Cur.LBP, d.entries[0].c)
        assertEquals(-1, d.entries[0].s)
        assertEquals(5000L, d.entries[0].a)
    }

    @Test fun amountShowsThousandsWhileTypingAndSavesThePlainNumber() {
        launch()
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("سارة")
        compose.onNodeWithText("ل.ل").performClick()
        typeAmount("900000")
        compose.onNodeWithText("900,000").assertExists()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(900000L, saved!!.entries[0].a)
        assertEquals(Cur.LBP, saved!!.entries[0].c)
    }

    // ---------- quick settle feedback (1.17.2) ----------

    private val settleData = LedgerData(
        people = listOf(Person("p1", "أحمد"), Person("p2", "سامي")),
        entries = listOf(Entry("e1", "p1", Cur.USD, 5000, 1, "2026-11-18", "قرض")),
    )

    @Test fun quickSettleWithoutAPersonSaysSoAndOffersOnlyWhoHasABalance() {
        launch(settleData, Route.Editor(null, null, 0))
        compose.onNodeWithText("تسديد سريع ⚡").performClick()
        compose.onNode(hasText("اختر الشخص", substring = true)).assertExists()
        // سامي has no open balance, so he is not offered.
        compose.onNodeWithText("سامي").assertDoesNotExist()
        assertTrue(saved == null)
    }

    @Test fun quickSettlePickPrefillsTheRepayment() {
        launch(settleData, Route.Editor(null, null, 0))
        compose.onNodeWithText("تسديد سريع ⚡").performClick()
        compose.onAllNodesWithText("أحمد")[0].performClick()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val e = saved!!.entries.last()
        assertEquals("p1", e.p)
        assertEquals(5000L, e.a)
        assertEquals(-1, e.s)
        assertEquals(Cur.USD, e.c)
    }

    @Test fun quickSettleOnASettledPersonSaysThereIsNoOpenBalance() {
        launch(settleData, Route.Editor(null, null, 0))
        typeName("سامي")
        compose.onNodeWithText("تسديد سريع ⚡").performClick()
        compose.onNodeWithText("لا يوجد رصيد مفتوح باسم سامي").assertExists()
        assertTrue(saved == null)
    }

    @Test fun quickSettleOnATypedNamePrefillsWithoutAChip() {
        launch(settleData, Route.Editor(null, null, 0))
        typeName("أحمد")
        compose.onNodeWithText("تسديد سريع ⚡").performClick()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val e = saved!!.entries.last()
        assertEquals("p1", e.p)
        assertEquals(5000L, e.a)
        assertEquals(-1, e.s)
    }

    // ---------- accounts and expenses (1.4) ----------

    private val twoAccounts = LedgerData(accounts = listOf(Account("a1", "كاش", 10000, 0), Account("a2", "Whish", 5000, 0)))

    @Test fun saveButtonWorksOutAnOpenSumAndSaves() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        listOf("1", "0", "+", "5").forEach { compose.onNodeWithText(it).performClick() }
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals(1500L, saved!!.txs.single().a)
    }

    @Test fun addingAnExpenseFromTheNewHomeMovesTheAccountBalance() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(TxKind.EXPENSE, tx.kind)
        assertEquals(2500L, tx.a)
        assertEquals("a1", tx.acc)
        assertEquals("2026-12-01", tx.d)
        assertEquals(10000 - 2500L, Finance.balance(saved!!, "a1", Cur.USD))
        assertEquals(5000L, Finance.balance(saved!!, "a2", Cur.USD))
    }

    @Test fun aTransferMovesMoneyBetweenTwoAccounts() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onNodeWithText("تحويل بين الحسابات").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(TxKind.TRANSFER, tx.kind)
        assertEquals("a1", tx.acc)
        assertEquals("a2", tx.to)
        assertEquals(500L, tx.a)
        assertEquals(10000 - 500L, Finance.balance(saved!!, "a1", Cur.USD))
        assertEquals(5000 + 500L, Finance.balance(saved!!, "a2", Cur.USD))
    }

    @Test fun nothingIsSavedWithoutAnAmount() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals(null, saved)
        compose.onNodeWithText("اكتب مبلغاً صحيحاً.").assertExists()
    }

    @Test fun theDebtsCardOpensTheDebtsList() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("home-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("debts-card"))
        compose.onNodeWithTag("debts-card").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("add-debt-fab").assertExists()
    }

    @Test fun addingADebtKeepsTheAccountsAndMovements() {
        val start = twoAccounts.copy(txs = listOf(Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 100, "food", "2026-12-01")))
        launch(start, Route.Debts)
        compose.onNodeWithTag("add-debt-fab").performClick()
        typeName("سارة")
        typeAmount("120")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val d = saved!!
        assertEquals(listOf("سارة"), d.people.map { it.name })
        assertEquals(start.accounts, d.accounts)
        assertEquals(start.txs, d.txs)
    }

    @Test fun aBudgetAndAGoalCanBeCreatedAndFunded() {
        launch(twoAccounts, Route.Budgets)
        compose.onNodeWithTag("add-budget").performClick()
        compose.onNodeWithTag("bcat-food.grocery").performClick()
        compose.onNodeWithTag("budget-amount").performTextInput("400")
        compose.onNodeWithTag("save-budget").performClick()
        compose.waitForIdle()
        assertEquals(listOf(Budget("id1", "food.grocery", Cur.USD, 40000)), saved!!.budgets)
    }

    @Test fun aGoalGetsAContributionFromAnAccount() {
        val start = twoAccounts.copy(goals = listOf(Goal("g1", "سيارة", "car", Cur.USD, 1000000, "2027-10-01")))
        launch(start, Route.GoalView("g1"))
        compose.onNodeWithTag("add-contribution").performClick()
        compose.onNodeWithTag("contribution-amount").performTextInput("200")
        compose.onNodeWithTag("save-contribution").performClick()
        compose.waitForIdle()
        val g = saved!!.goals[0]
        assertEquals(1, g.contribs.size)
        assertEquals(20000L, g.contribs[0].a)
        assertTrue(g.contribs[0].lk)
        assertEquals(start.accounts, saved!!.accounts)
        val t = saved!!.txs.single { it.kind == TxKind.GOAL }
        assertEquals(g.contribs[0].id, t.id)
        assertEquals("g1", t.to)
        val acc = t.acc
        assertEquals(Finance.balance(start, acc, Cur.USD) - 20000L, Finance.balance(saved!!, acc, Cur.USD))
    }

    @Test fun aNewGoalIsNotACarUnlessPicked() {
        launch(twoAccounts, Route.GoalEdit(null))
        compose.onNodeWithTag("goal-name").performTextInput("سفر")
        compose.onNodeWithTag("goal-amount").performTextInput("1000")
        compose.onNodeWithTag("save-goal").performClick()
        compose.waitForIdle()
        assertEquals("star", saved!!.goals[0].icon)
    }

    @Test fun aGoalDateIsPickedFromTheCalendar() {
        launch(twoAccounts, Route.GoalEdit(null))
        compose.onNodeWithTag("goal-name").performTextInput("سفر")
        compose.onNodeWithTag("goal-amount").performTextInput("1000")
        compose.onNodeWithTag("goal-date").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("تم").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("save-goal").performClick()
        compose.waitForIdle()
        assertTrue(Ledger.validDate(saved!!.goals[0].date) && saved!!.goals[0].date.endsWith("-01"))
    }

    @Test fun aGoalIconCanBePicked() {
        launch(twoAccounts, Route.GoalEdit(null))
        compose.onNodeWithTag("goal-name").performTextInput("ألعاب")
        compose.onNodeWithTag("goal-amount").performTextInput("300")
        compose.onNodeWithTag("icon-game").performClick()
        compose.onNodeWithTag("save-goal").performClick()
        compose.waitForIdle()
        assertEquals("game", saved!!.goals[0].icon)
    }

    private val trailLedger = LedgerData(
        accounts = listOf(Account("a1", "كاش", 0, 0, "cash"), Account("a2", "Whish", 0, 0)),
        txs = listOf(
            Tx("i1", TxKind.INCOME, "a1", "", Cur.USD, 100000, "salary", "2026-11-01", "راتب"),
            Tx("i2", TxKind.INCOME, "a1", "", Cur.USD, 50000, "freelance", "2026-11-10", "عمل حر"),
            Tx("x1", TxKind.EXPENSE, "a1", "", Cur.USD, 12000, "food.grocery", "2026-11-12"),
        ),
    )

    @Test fun trailListOpensDetailAndBack() {
        launch(trailLedger, Route.Trail)
        compose.onNodeWithTag("trail-i1").assertExists()
        compose.onNodeWithTag("trail-i1").performClick()
        compose.onNodeWithTag("trail-left").assertExists()
        compose.onNodeWithText("\$880", substring = true).assertExists()
    }

    @Test fun newExpenseCanBePinnedToAChosenIncome() {
        launch(trailLedger, Route.TxEdit(null, TxKind.EXPENSE))
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("tx-link").performClick()
        compose.onNodeWithTag("link-i2").performClick()
        compose.onNodeWithTag("link-confirm").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        val d = saved!!
        val newTx = d.txs.first { it.id !in setOf("i1", "i2", "x1") }
        assertEquals("i2", d.pins[newTx.id])
        assertEquals(2500L, Trail.compute(d).first { it.income.id == "i2" }.spentTotal)
    }

    @Test fun autoIsTheDefaultAndSavesNoPin() {
        launch(trailLedger, Route.TxEdit(null, TxKind.EXPENSE))
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertTrue(saved!!.pins.isEmpty())
    }

    // ---------- 1.18.1: warning before a save that takes a currency below zero ----------

    @Test fun aLiraExpenseOnADollarsOnlyAccountAsksFirstAndNeverTouchesTheDollars() {
        launch(twoAccounts, Route.TxEdit(null, TxKind.EXPENSE))
        compose.onNodeWithText("ل.ل").performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals(null, saved)
        compose.onNodeWithTag("overdraw-warn").assertExists()
        compose.onNodeWithText("متابعة").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(Cur.LBP, tx.c)
        assertEquals(25L, tx.a)
        assertEquals(-25L, Finance.balance(saved!!, "a1", Cur.LBP))
        assertEquals(10000L, Finance.balance(saved!!, "a1", Cur.USD))
    }

    @Test fun changingTheCurrencyFromTheWarningSavesNothing() {
        launch(twoAccounts, Route.TxEdit(null, TxKind.EXPENSE))
        compose.onNodeWithText("ل.ل").performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("غيّر العملة").performClick()
        compose.waitForIdle()
        assertEquals(null, saved)
        compose.onNodeWithTag("overdraw-warn").assertDoesNotExist()
        // The movement is now in dollars; the same digits are within the balance and save with no warning.
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(Cur.USD, tx.c)
        assertEquals(10000 - 2500L, Finance.balance(saved!!, "a1", Cur.USD))
    }

    @Test fun aTransferThatDrainsTheSourceAsksFirst() {
        launch(twoAccounts, Route.TxEdit(null, TxKind.TRANSFER))
        compose.onNodeWithText("1").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithText("0").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals(null, saved)
        compose.onNodeWithTag("overdraw-warn").assertExists()
        compose.onNodeWithText("متابعة").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(TxKind.TRANSFER, tx.kind)
        assertEquals(-5000L, Finance.balance(saved!!, "a1", Cur.USD))
        assertEquals(5000 + 15000L, Finance.balance(saved!!, "a2", Cur.USD))
    }

    @Test fun anExpenseWithinTheBalanceSavesWithNoWarning() {
        launch(twoAccounts, Route.TxEdit(null, TxKind.EXPENSE))
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("overdraw-warn").assertDoesNotExist()
        assertEquals(1, saved!!.txs.size)
    }

    // ---------- the quick entry (1.22.0) ----------

    @Test fun aQuickEntrySavesWithNoCategory() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        compose.onNodeWithText("3").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        val tx = saved!!.txs.single()
        assertEquals(TxKind.EXPENSE, tx.kind)
        assertEquals("", tx.cat)
        assertEquals("2026-12-01", tx.d)
        assertTrue(Finance.isUnclassified(tx))
    }

    @Test fun aChipGivesTheQuickEntryItsCategory() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        compose.onNodeWithText("4").performClick()
        compose.onNodeWithText("بقالة").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals("food.grocery", saved!!.txs.single().cat)
    }

    @Test fun theNoteSuggestsACategoryAndOneTapTakesIt() {
        val start = twoAccounts.copy(txs = listOf(Tx("t0", TxKind.EXPENSE, "a1", "", Cur.USD, 100, "car.fuel", "2026-11-30", "بنزين")))
        launch(start, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onAllNodesWithText("مصروف").onLast().performClick()
        compose.onNodeWithTag("quick-note").performTextInput("بنزين")
        compose.waitForIdle()
        compose.onNodeWithTag("quick-suggest").performClick()
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        assertEquals("car.fuel", saved!!.txs.last().cat)
    }

    @Test fun oneTapClassifiesAMovementFromTheList() {
        val start = twoAccounts.copy(txs = listOf(Tx("t1", TxKind.EXPENSE, "a1", "", Cur.USD, 2500, "", "2026-12-01")))
        launch(start, Route.TxList)
        compose.onNodeWithTag("classify-t1").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("بقالة").performClick()
        compose.waitForIdle()
        assertEquals("food.grocery", saved!!.txs.single().cat)
    }

    @Test fun aTransferStillOpensTheFullForm() {
        launch(twoAccounts, Route.Home)
        compose.onNodeWithTag("add-record").performClick()
        compose.onNodeWithText("تحويل بين الحسابات").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("save-record").assertExists()
        compose.onNodeWithText("تحويل").assertExists()
    }
}
