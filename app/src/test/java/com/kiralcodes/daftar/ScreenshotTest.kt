package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.time.LocalDateTime

/**
 * The screens, drawn on the JVM and saved as PNGs, so the layout can be looked at without a phone.
 * Made-up people and a fixed date: nothing here depends on the day the tests run.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val people = listOf(
        Person("p1", "عبد الرحمن المنصور"), Person("p2", "خالد بن سلطان"), Person("p3", "مكتبة الفلاح"),
        Person("p4", "م. فهد العمري"), Person("p5", "طارق السبيعي"), Person("p6", "متجر البادية"),
    )
    private val entries = listOf(
        Entry("e1", "p1", Cur.USD, 12000, 1, "2026-11-18", "قرض نقدي"),
        Entry("e2", "p1", Cur.USD, 8000, -1, "2026-11-20", "دفعة من الدين"),
        Entry("e3", "p1", Cur.LBP, 1_500_000, 1, "2026-11-25", "فاتورة كهرباء"),
        Entry("e4", "p2", Cur.USD, 21000, -1, "2026-11-14", "قرض أولي"),
        Entry("e5", "p3", Cur.USD, 75000, 1, "2026-11-02", "توريد كتب"),
        Entry("e6", "p3", Cur.LBP, 4_500_000, 1, "2026-11-10", "قرطاسية"),
        Entry("e7", "p4", Cur.LBP, 47_000_000, -1, "2026-10-24", "أتعاب استشارة"),
        Entry("e8", "p5", Cur.USD, 105050, 1, "2026-10-10", "أقساط مشروع"),
        Entry("e9", "p6", Cur.USD, 30000, 1, "2026-03-20", "تسوية كاملة"),
        Entry("e10", "p6", Cur.USD, 30000, -1, "2026-03-28", "تسوية كاملة"),
    )
    private val data = LedgerData(people, entries)
    private val today = { LocalDate.of(2026, 12, 1) }

    private fun show(
        d: LedgerData = data, route: Route = Route.Debts, cur: Cur? = null,
        restore: LedgerData? = null, updates: UpdateUiState = UpdateUiState(), opens: Int = 0,
        day: LocalDate = LocalDate.of(2026, 12, 1), sheet: Boolean = false, drawer: Boolean = false,
        filter: TxFilter = TxFilter(), filterSheet: Boolean = false, fontScale: Float = 0f,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides if (fontScale > 0f) Density(LocalDensity.current.density, fontScale) else LocalDensity.current) {
            DaftarScreen(
                data = d, onChange = {}, today = { day }, initialRoute = route, initialSheet = sheet, initialDrawer = drawer, initialCur = cur, initialFilter = filter, initialFilterSheet = filterSheet,
                restorePreview = restore, updates = updates, currentVersion = "1.0.0", opens = opens,
            )
            }
        }
    }

    @Test fun home() { show(); shoot("01-home") }
    @Test fun homeLira() { show(cur = Cur.LBP); shoot("02-home-lira") }
    @Test fun homeEmpty() { show(LedgerData()); shoot("04-home-empty") }
    @Test fun person() { show(route = Route.PersonPage("p1")); shoot("05-person") }
    @Test fun personOneCurrency() { show(route = Route.PersonPage("p2")); shoot("06-person-single") }
    @Test fun addEntry() { show(route = Route.Editor(null, null, 0)); shoot("07-add-entry") }
    @Test fun addEntryForPerson() { show(route = Route.Editor("p1", null, -1), cur = Cur.LBP); shoot("08-add-entry-person") }
    @Test fun editEntry() { show(route = Route.Editor("p1", "e1", 0)); shoot("09-edit-entry") }
    // 1.20: the optional due date with a time beside it.
    @Test fun addEntryWithDueTime() {
        val withDue = LedgerData(people, entries + Entry("d1", "p1", Cur.USD, 5000, 1, "2026-11-28", "قرض بموعد", due = "2026-12-15", dueTm = "18:30"))
        show(withDue, route = Route.Editor("p1", "d1", 0))
        shoot("07b-add-entry-due-time")
    }
    // The made-up people from the approved Stitch screen, for a side-by-side check of the home dashboard.
    private val designData = LedgerData(
        listOf(Person("t", "طارق"), Person("a", "عبد الرحمن"), Person("k", "خالد"), Person("f", "فهد")),
        listOf(
            Entry("d1", "t", Cur.USD, 10000, 1, "2026-10-20"), Entry("d2", "a", Cur.USD, 12000, 1, "2026-11-05"),
            Entry("d3", "f", Cur.USD, 35000, 1, "2026-11-21"), Entry("d4", "k", Cur.USD, 21000, -1, "2026-11-24"),
            Entry("d5", "t", Cur.USD, 28000, 1, "2026-11-29"),
            Entry("d6", "t", Cur.LBP, 5_200_000, 1, "2026-11-29"), Entry("d7", "a", Cur.LBP, 9_300_000, 1, "2026-11-27"),
            Entry("d8", "k", Cur.LBP, 1_500_000, -1, "2026-11-24"), Entry("d9", "f", Cur.LBP, 4_700_000, -1, "2026-11-21"),
        ),
    )
    @Test fun homeDesign() { show(designData); shoot("20-home-design") }
    // One person with both currencies, notes and a due date, like the approved Stitch person screen.
    private val personDesignData = LedgerData(
        listOf(Person("t", "طارق")),
        listOf(
            Entry("t1", "t", Cur.USD, 20000, 1, "2026-11-24", "قرض"), Entry("t2", "t", Cur.USD, 12000, -1, "2026-11-12", "سلفة"),
            Entry("t3", "t", Cur.USD, 30000, 1, "2026-10-19", "قرض", "2026-11-20"),
            Entry("t4", "t", Cur.LBP, 5_200_000, 1, "2026-11-04", "دفعة"), Entry("t5", "t", Cur.LBP, 1_500_000, 1, "2026-10-20"),
            Entry("t6", "t", Cur.LBP, 1_500_000, -1, "2026-10-03", "سلفة"),
        ),
    )
    @Test fun personDesign() { show(personDesignData, route = Route.PersonPage("t")); shoot("22-person-design") }
    @Test fun homeDesignLira() { show(designData, cur = Cur.LBP); shoot("21-home-design-lira") }

    private val phoneData = LedgerData(
        listOf(Person("a", "محمد خالد"), Person("b", "حسن عبدالله")),
        listOf(Entry("1", "a", Cur.USD, 5000, 1, "2026-12-01", "قرض"), Entry("2", "a", Cur.LBP, 1_000_000, 1, "2026-12-01", "فاتورة"), Entry("3", "b", Cur.USD, 10000, -1, "2026-12-01")),
    )
    @Test fun personLongLira() { show(phoneData, route = Route.PersonPage("a")); shoot("15-person-long-lira") }
    @Test fun homeNegativeNet() { show(phoneData); shoot("16-home-negative-net") }

    @Test fun menu() { show(route = Route.Menu); shoot("10-menu") }
    @Test fun reports() { show(route = Route.Reports); shoot("11-reports") }
    @Test fun restoreDialog() { show(restore = data); shoot("12-restore-dialog") }

    private val offer = ReleaseInfo(
        "1.1.0", "- Update from inside the app\n- Small fixes",
        "https://github.com/kira-l-codes/daftar/releases/download/v1.1.0/app-release.apk", 1_526_784, null,
    )
    private val checked = LocalDateTime.of(2026, 12, 1, 9, 41).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun updateBanner() { show(updates = UpdateUiState(UpdatePhase.AVAILABLE, offer, lastCheckedMs = checked)); shoot("13-update-banner") }
    @Test fun updatesScreen() { show(route = Route.Updates, updates = UpdateUiState(UpdatePhase.AVAILABLE, offer, lastCheckedMs = checked)); shoot("14-updates") }

    @Test fun personSettled() { show(route = Route.PersonPage("p6")); shoot("17-person-settled") }
    @Test fun settleEntry() { show(route = Route.Editor("p1", null, 0, settle = true)); shoot("18-settle-entry") }
    // 1.17.2: the quick settle pressed with no person chosen now says so and offers the people with an open balance.
    @Test fun settlePick() {
        show(route = Route.Editor(null, null, 0))
        compose.onNodeWithText("تسديد سريع ⚡").performClick()
        compose.waitForIdle()
        shoot("19c-settle-pick")
    }
    @Test fun lockScreen() {
        compose.mainClock.autoAdvance = false
        compose.setContent { LockScreen(onUnlock = { false }, onFingerprint = {}) }
        shoot("19-lock")
    }
    @Test fun lockScreenWaiting() {
        compose.mainClock.autoAdvance = false
        compose.setContent { LockScreen(onUnlock = { false }, onFingerprint = {}, remainingMs = { 252_000L }) }
        shoot("19b-lock-wait")
    }

    // ---------- accounts and expenses (1.4), made-up data in the spirit of the approved Stitch screens ----------

    private val financeData = LedgerData(
        designData.people, designData.entries,
        accounts = listOf(
            Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000),
            Account("a2", "Whish", openUsd = 132_000),
            Account("a3", "حساب البنك", openUsd = 164_500),
        ),
        txs = listOf(
            Tx("t1", TxKind.EXPENSE, "a3", "", Cur.USD, 59_500, "home", "2026-12-01", "إيجار"),
            Tx("t2", TxKind.INCOME, "a3", "", Cur.USD, 125_000, "freelance", "2026-12-01"),
            Tx("t3", TxKind.INCOME, "a3", "", Cur.USD, 60_000, "salary", "2026-12-01"),
            Tx("t4", TxKind.EXPENSE, "a2", "", Cur.USD, 4_000, "net", "2026-11-30"),
            Tx("t5", TxKind.EXPENSE, "a1", "", Cur.LBP, 450_000, "transport", "2026-12-02"),
            Tx("t6", TxKind.EXPENSE, "a1", "", Cur.USD, 2_500, "food.grocery", "2026-12-03"),
        ),
        rate = 89_500L,
    )
    private val finDay = LocalDate.of(2026, 12, 3)

    @Test fun financeHome() { show(financeData, route = Route.Home, day = finDay); shoot("30-finance-home") }
    @Test fun financeHomeSheet() { show(financeData, route = Route.Home, day = finDay, sheet = true); shoot("31-finance-home-sheet") }
    @Test fun financeHomeEmpty() { show(LedgerData(), route = Route.Home, day = finDay); shoot("32-finance-home-empty") }
    @Test fun addExpense() { show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay); shoot("33-add-expense") }

    // 1.19.1: the expense screen's income-link row squeezes the amount panel; the currency switch must stay fully inside it (it clipped out of view in 1.19.0).
    @Test fun expenseKeepsCurrencySwitchInsidePanel() {
        show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay)
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        val panel = compose.onNodeWithTag("amount-panel").getBoundsInRoot()
        val toggle = compose.onNodeWithTag("cur-toggle").getBoundsInRoot()
        assertTrue("currency switch $toggle leaks out of amount panel $panel",
            toggle.top >= panel.top && toggle.bottom <= panel.bottom && toggle.left >= panel.left && toggle.right <= panel.right)
    }

    @Test fun expenseWithOpenSumKeepsCurrencySwitchInsidePanel() {
        show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay)
        listOf("1", "2", "0", "+", "3", "0").forEach { compose.onNodeWithText(it).performClick() }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        val panel = compose.onNodeWithTag("amount-panel").getBoundsInRoot()
        val toggle = compose.onNodeWithTag("cur-toggle").getBoundsInRoot()
        assertTrue("currency switch $toggle leaks out of amount panel $panel with a sum open",
            toggle.top >= panel.top && toggle.bottom <= panel.bottom && toggle.left >= panel.left && toggle.right <= panel.right)
    }

    // 1.19.2: Kira's phone has a bigger system font than the CI renders; the switch must stay inside the amount panel at big font sizes too.
    private fun assertSwitchInside(tag: String) {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        val panel = compose.onNodeWithTag("amount-panel").getBoundsInRoot()
        val toggle = compose.onNodeWithTag("cur-toggle").getBoundsInRoot()
        assertTrue("$tag: currency switch $toggle leaks out of amount panel $panel",
            toggle.top >= panel.top && toggle.bottom <= panel.bottom && toggle.left >= panel.left && toggle.right <= panel.right)
    }
    @Test fun expenseFont13() { show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay, fontScale = 1.3f); assertSwitchInside("font 1.3"); shoot("37-add-expense-font-1.3") }
    @Test fun expenseFont20() { show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay, fontScale = 2.0f); assertSwitchInside("font 2.0"); shoot("38-add-expense-font-2.0") }
    @Test fun expenseFont13OpenSum() {
        show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE), day = finDay, fontScale = 1.3f)
        listOf("1", "2", "0", "+", "3", "0").forEach { compose.onNodeWithText(it).performClick() }
        assertSwitchInside("font 1.3 with a sum"); shoot("39-add-expense-font-1.3-sum")
    }
    @Test fun transferFont20() { show(financeData, route = Route.TxEdit(null, TxKind.TRANSFER), day = finDay, fontScale = 2.0f); assertSwitchInside("transfer font 2.0"); shoot("40-add-transfer-font-2.0") }
    @Test fun addIncome() { show(financeData, route = Route.TxEdit(null, TxKind.INCOME), day = finDay); shoot("34-add-income") }
    @Test fun addTransfer() { show(financeData, route = Route.TxEdit(null, TxKind.TRANSFER), day = finDay); shoot("35-add-transfer") }
    @Test fun editExpense() { show(financeData, route = Route.TxEdit("t6", TxKind.EXPENSE), day = finDay); shoot("36-edit-expense") }
    @Test fun categories() { show(financeData, route = Route.TxEdit(null, TxKind.EXPENSE, categories = true), day = finDay); shoot("37-categories") }
    @Test fun accountNew() { show(financeData, route = Route.AccountEdit(null), day = finDay); shoot("38-account-new") }
    @Test fun accountEdit() { show(financeData, route = Route.AccountEdit("a1"), day = finDay); shoot("39-account-edit") }
    @Test fun allMovements() { show(financeData, route = Route.TxList, day = finDay); shoot("40-all-movements") }
    @Test fun financeDrawer() { show(financeData, route = Route.Home, day = finDay, drawer = true); shoot("42-drawer") }
    @Test fun accountDetails() { show(financeData, route = Route.AccountView("a1"), day = finDay); shoot("43-account-details") }
    @Test fun rateScreen() { show(financeData, route = Route.Rate, day = finDay); shoot("44-rate") }
    @Test fun financeHomeNoRate() { show(financeData.copy(rate = 0L), route = Route.Home, day = finDay); shoot("45-finance-home-no-rate") }
    @Test fun debtsFromHome() { show(financeData, route = Route.Debts, day = finDay); shoot("41-debts") }

    private val catData = financeData.copy(
        txs = financeData.txs + listOf(
            Tx("t7", TxKind.EXPENSE, "a1", "", Cur.USD, 6_000, "food.restaurant", "2026-12-02"),
            Tx("t8", TxKind.EXPENSE, "a1", "", Cur.USD, 3_000, "food", "2026-12-02"),
        ),
        cats = listOf(Category("food.grocery", "بقالة", "food", false, "", 6, "n", false), Category("shop", "تسوّق", "", false, "", -1, "w", true)),
    )
    @Test fun categoriesList() { show(catData, route = Route.Categories(false, "food"), day = finDay); shoot("150-categories") }
    @Test fun categoryEdit() { show(catData, route = Route.CategoryEdit("food.grocery", false), day = finDay); shoot("151-category-edit") }
    @Test fun categoryNewSub() { show(catData, route = Route.CategoryEdit(null, false, "food"), day = finDay); shoot("152-category-new") }
    @Test fun categoriesIncome() { show(catData, route = Route.Categories(true, "salary"), day = finDay); shoot("153-categories-income") }
    @Test fun statsDrill() {
        show(catData, route = Route.Stats, day = finDay)
        compose.onNodeWithTag("stats-tab-1").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("stats-leg-food").performClick()
        compose.waitForIdle()
        shoot("154-stats-drill")
    }

    @Test fun statsOverview() { show(financeData, route = Route.Stats, day = finDay); shoot("80-stats-overview") }
    @Test fun statsSpending() {
        show(financeData, route = Route.Stats, day = finDay)
        compose.onNodeWithTag("stats-tab-1").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        shoot("81-stats-spending")
    }
    @Test fun statsReports() {
        show(financeData, route = Route.Stats, day = finDay)
        compose.onNodeWithTag("stats-tab-2").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        shoot("82-stats-reports")
    }
    @Test fun statsOverviewLbp() {
        show(financeData, route = Route.Stats, day = finDay)
        compose.onNodeWithTag("stats-trend-cur-lbp").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        shoot("83-stats-overview-lbp")
    }
    @Test fun statsOverviewScrub() {
        show(financeData, route = Route.Stats, day = finDay)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("trend-chart").performTouchInput { down(center); moveTo(centerLeft); up() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        shoot("84-stats-overview-scrub")
    }

    private val planData = financeData.copy(
        txs = financeData.txs + listOf(
            Tx("p1", TxKind.EXPENSE, "a1", "", Cur.USD, 32_000, "food.grocery", "2026-12-02"),
            Tx("p2", TxKind.EXPENSE, "a1", "", Cur.USD, 17_000, "food.restaurant", "2026-12-03", "", "14:05"),
            Tx("p3", TxKind.EXPENSE, "a2", "", Cur.USD, 22_500, "shop", "2026-12-03"),
            Tx("p4", TxKind.EXPENSE, "a2", "", Cur.USD, 9_000, "shop", "2026-11-20"),
            Tx("p5", TxKind.INCOME, "a3", "", Cur.USD, 90_000, "salary", "2026-11-02"),
            Tx("k1", TxKind.GOAL, "a2", "g1", Cur.USD, 20_000, "", "2026-12-18", "", "18:42"),
        ),
        budgets = listOf(Budget("b1", "food.grocery", Cur.USD, 40_000), Budget("b2", "food.restaurant", Cur.USD, 20_000), Budget("b3", "shop", Cur.USD, 20_000)),
        goals = listOf(
            Goal("g1", "سيارة", "car", Cur.USD, 1_000_000, "2027-10-01", listOf(Contribution("k1", "a2", Cur.USD, 20_000, "2026-12-18", 20_000, 0, true), Contribution("k2", "a1", Cur.USD, 400_000, "2026-12-10"))),
            Goal("g2", "سفر", "plane", Cur.USD, 300_000, "2027-08-01", listOf(Contribution("k3", "a3", Cur.USD, 195_000, "2026-12-01"))),
            Goal("g3", "طوارئ", "heart", Cur.USD, 500_000, "2027-03-01", listOf(Contribution("k4", "a3", Cur.USD, 400_000, "2026-11-01"))),
        ),
    )
    private val recData = planData.copy(recurring = listOf(
        Recurring("r1", TxKind.EXPENSE, "a1", Cur.USD, 30_000, "home", "إيجار البيت", false, 5, "2027-01-05"),
        Recurring("r2", TxKind.INCOME, "a3", Cur.USD, 90_000, "salary", "راتب", false, 1, "2027-01-01"),
        Recurring("r3", TxKind.EXPENSE, "a1", Cur.LBP, 1_500_000, "net", "اشتراك الإنترنت", true, 5, "2026-12-11"),
        Recurring("r4", TxKind.EXPENSE, "a2", Cur.USD, 1_200, "fun", "نتفلكس", false, 17, "2026-12-17", false),
    ))
    @Test fun recurringList() { show(recData, route = Route.Recurring, day = finDay); shoot("90-recurring") }
    @Test fun recurringEmpty() { show(planData, route = Route.Recurring, day = finDay); shoot("91-recurring-empty") }
    @Test fun recurringNewSheet() {
        show(recData, route = Route.Recurring, day = finDay)
        compose.onNodeWithTag("add-recurring").performClick()
        compose.waitForIdle()
        shoot("92-recurring-new")
    }
    @Test fun recurringDrawer() { show(recData, route = Route.Home, day = finDay, drawer = true); shoot("93-drawer-recurring") }
    @Test fun budgets() { show(planData, route = Route.Budgets, day = finDay); shoot("52-budgets") }
    @Test fun goals() { show(planData, route = Route.Goals, day = finDay); shoot("53-goals") }
    @Test fun goalDetail() { show(planData, route = Route.GoalView("g1"), day = finDay); shoot("54-goal-detail") }
    @Test fun goalNew() { show(planData, route = Route.GoalEdit(null), day = finDay); shoot("55-goal-new") }
    @Test fun goalMovement() { show(planData, route = Route.TxList, day = finDay); shoot("58-movements-goal") }
    @Test fun accountNewIcons() { show(planData, route = Route.AccountEdit(null), day = finDay); shoot("59-account-new") }
    @Test fun financeReports() { show(planData, route = Route.FinReports, day = finDay); shoot("56-reports") }
    @Test fun drawerWithPlans() { show(planData, route = Route.Home, day = finDay, drawer = true); shoot("57-drawer") }

    // ---------- debts integrated with accounts (1.7) ----------
    private val debtLinked = financeData.copy(
        entries = listOf(
            Entry("g1", "t", Cur.USD, 20_000, 1, "2026-12-03", "قرض", "2026-12-20", "a1", "14:30", DebtKind.LEND),
            Entry("g2", "t", Cur.USD, 5_000, -1, "2026-12-02", "", "", "a1", "09:15", DebtKind.GOT),
            Entry("g3", "t", Cur.USD, 12_000, -1, "2026-11-12", "سلفة", "", "", "", ""),
            Entry("g4", "t", Cur.LBP, 1_500_000, 1, "2026-11-04", "دفعة", "2026-12-12", "a1", "18:05", DebtKind.LEND),
            Entry("g5", "k", Cur.USD, 21_000, -1, "2026-11-24", "", "2026-12-10", "a2", "11:00", DebtKind.BORROW),
            Entry("g6", "a", Cur.USD, 12_000, 1, "2026-11-05"),
        ),
    )
    @Test fun debtsHomeIntegrated() { show(debtLinked, route = Route.Home, day = finDay); shoot("60-home-debts-integrated") }
    @Test fun debtsPeopleIntegrated() { show(debtLinked, route = Route.Debts, day = finDay); shoot("61-people-debts") }
    @Test fun debtAddIntegrated() { show(debtLinked, route = Route.Editor("t", null, 0, kind = DebtKind.LEND), day = finDay); shoot("62-add-debt") }
    @Test fun debtPersonIntegrated() { show(debtLinked, route = Route.PersonPage("t"), day = finDay); shoot("63-person-debts") }
    @Test fun debtMovements() { show(debtLinked, route = Route.TxList, day = finDay); shoot("64-movements-with-debts") }
    @Test fun debtsCardTall() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h2500dp-xxhdpi")
        show(debtLinked, route = Route.Home, day = finDay)
        shoot("65-home-debts-card")
    }
    @Test fun peopleLira() { show(debtLinked, route = Route.Debts, cur = Cur.LBP, day = finDay); shoot("66-people-lira") }
    // ---------- search and filter (1.8.0) ----------
    @Test fun searchResults() {
        show(debtLinked, route = Route.TxList, day = finDay, filter = TxFilter(q = "كاش", type = "e", from = "2026-12-01", to = "2026-12-03"))
        shoot("71-search-results")
    }
    @Test fun searchFilterSheet() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h900dp-xxhdpi")
        show(debtLinked, route = Route.TxList, day = finDay, filter = TxFilter(type = "e", cur = Cur.USD, accs = setOf("a2")), filterSheet = true)
        shoot("72-search-filter-sheet")
    }
    @Test fun searchNoResults() {
        show(debtLinked, route = Route.TxList, day = finDay, filter = TxFilter(q = "سفر"))
        shoot("73-search-no-results")
    }
    @Test fun searchDebtsOnly() {
        show(debtLinked, route = Route.TxList, day = finDay, filter = TxFilter(type = "d"))
        shoot("74-search-debts")
    }
    // ---------- sounds (1.9.0) ----------
    @Test fun settingsSounds() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h1300dp-xxhdpi")
        show(route = Route.Menu)
        shoot("75-settings-sounds")
    }
    // ---------- account colours (1.15.0) ----------
    private val coloredData = financeData.copy(accounts = listOf(
        Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000, col = 6),
        Account("a2", "Whish", openUsd = 132_000, col = 9),
        Account("a3", "حساب البنك", openUsd = 164_500),
        Account("a4", "ادخار", openUsd = 20_000, col = 7),
    ))
    @Test fun accountColorsHome() { show(coloredData, route = Route.Home, day = finDay); shoot("140-account-colors-home") }
    @Test fun accountColorsEditPicked() { show(coloredData, route = Route.AccountEdit("a1"), day = finDay); shoot("141-account-colors-edit") }
    @Test fun accountColorsEditOld() { show(coloredData, route = Route.AccountEdit("a3"), day = finDay); shoot("142-account-colors-edit-old") }
    @Test fun accountColorsNew() { show(coloredData, route = Route.AccountEdit(null), day = finDay); shoot("143-account-colors-new") }

    // ---------- crash report (1.16.0) ----------
    private val crashSample = CrashLogic.report(
        IllegalStateException().apply {
            stackTrace = arrayOf(
                StackTraceElement("com.kiralcodes.daftar.FinanceKt", "saveMovement", "Finance.kt", 812),
                StackTraceElement("com.kiralcodes.daftar.MainActivity", "apply", "MainActivity.kt", 365),
            )
        },
        CrashLogic.Meta("1.16.0", 27, "samsung SM-A525F", "14", 34, 1796741445000L, ZoneId.of("Asia/Beirut")),
        "main",
    )
    @Test fun crashReportPage() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = data, onChange = {}, today = today, initialRoute = Route.Crash, currentVersion = "1.16.0", crashReport = crashSample)
        }
        compose.mainClock.advanceTimeBy(500)
        shoot("144-crash-report")
    }
    @Test fun crashReportEmpty() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = data, onChange = {}, today = today, initialRoute = Route.Crash, currentVersion = "1.16.0")
        }
        compose.mainClock.advanceTimeBy(500)
        shoot("145-crash-none")
    }
    @Test fun crashDialog() {
        compose.mainClock.autoAdvance = false
        compose.setContent { CrashDialogScreen(report = crashSample) }
        compose.mainClock.advanceTimeBy(500)
        shoot("146-crash-dialog")
    }

    // 1.18 money trail: three incomes in dollars, shaped like the approved Stitch screens.
    private val trailData = LedgerData(
        accounts = listOf(Account("a1", "كاش", 0, 0, "cash"), Account("a2", "Whish", 0, 0)),
        txs = listOf(
            Tx("i1", TxKind.INCOME, "a1", "", Cur.USD, 100000, "salary", "2026-12-01", "راتب كانون الأول"),
            Tx("i2", TxKind.INCOME, "a1", "", Cur.USD, 40000, "freelance", "2026-12-15", "عمل حر - تصميم"),
            Tx("i3", TxKind.INCOME, "a1", "", Cur.USD, 25000, "", "2026-12-20", "دخل إضافي"),
            Tx("x1", TxKind.EXPENSE, "a1", "", Cur.USD, 12000, "food.grocery", "2026-12-02"),
            Tx("x2", TxKind.EXPENSE, "a1", "", Cur.USD, 8000, "car", "2026-12-03"),
            Tx("x3", TxKind.EXPENSE, "a1", "", Cur.USD, 6000, "food.restaurant", "2026-12-04"),
            Tx("x4", TxKind.EXPENSE, "a1", "", Cur.USD, 36000, "bills", "2026-12-05"),
            Tx("t1", TxKind.TRANSFER, "a1", "a2", Cur.USD, 20000, "", "2026-12-06"),
            Tx("x5", TxKind.EXPENSE, "a1", "", Cur.USD, 33000, "shop", "2026-12-16"),
            Tx("t2", TxKind.TRANSFER, "a1", "a2", Cur.USD, 20000, "", "2026-12-17"),
            Tx("x6", TxKind.EXPENSE, "a1", "", Cur.USD, 10000, "food.grocery", "2026-12-21"),
        ),
    )
    @Test fun trailList() { show(trailData, route = Route.Trail, day = LocalDate.of(2026, 12, 21)); shoot("147-trail-list") }
    @Test fun trailDetail() { show(trailData, route = Route.TrailDetail("i1"), day = LocalDate.of(2026, 12, 21)); shoot("148-trail-detail") }
    @Test fun trailSheet() {
        show(trailData, route = Route.TxEdit(null, TxKind.EXPENSE), day = LocalDate.of(2026, 12, 21))
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("tx-link").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("link-sheet").assertExists()
        shoot("149-trail-sheet")
    }
    @Test fun trailEmpty() { show(LedgerData(), route = Route.Trail); shoot("150-trail-empty") }

    // 1.18.1: the warning before a save that would take the account's balance in that currency below zero:
    // a lira expense on a cash account that holds $500 and no lira. The dollars are never touched.
    private val warnData = LedgerData(accounts = listOf(Account("a1", "كاش", 50000, 0, "cash")))
    @Test fun overdrawWarn() {
        show(warnData, route = Route.TxEdit(null, TxKind.EXPENSE), day = LocalDate.of(2026, 12, 21))
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("ل.ل").performClick()
        compose.onNodeWithText("1").performClick()
        repeat(5) { compose.onNodeWithText("0").performClick() }
        compose.onNodeWithTag("save-record").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("overdraw-warn").assertExists()
        shoot("155-overdraw-warn")
    }
}
