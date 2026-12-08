package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/** The screens drawn over six months of made-up data ([SampleData]), saved as PNGs named 10x-... and timed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class SixMonthScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private val data = SampleData.live()
    private val day: LocalDate = SampleData.TODAY

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show(name: String, route: Route, d: LedgerData = data, cur: Cur? = null, after: () -> Unit = {}) {
        val t0 = System.nanoTime()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = d, onChange = {}, today = { day }, initialRoute = route, initialCur = cur, currentVersion = "1.0.0")
        }
        compose.mainClock.advanceTimeBy(500)
        after()
        Perf.log("PERF screen $name composed in ${(System.nanoTime() - t0) / 1_000_000} ms")
        shoot(name)
    }

    private fun tap(tag: String) { compose.onNodeWithTag(tag).performClick(); compose.waitForIdle(); compose.mainClock.advanceTimeBy(1_000) }

    @Test fun home() = show("100-six-home", Route.Home)
    @Test fun movements() = show("101-six-movements", Route.TxList)
    @Test fun statsOverviewMonth() = show("102-six-stats-month", Route.Stats)
    @Test fun statsOverviewYear() = show("103-six-stats-year", Route.Stats) { tap("stats-period-2") }
    @Test fun statsOverviewLbp() = show("104-six-stats-lbp", Route.Stats) { tap("stats-period-1"); tap("stats-trend-cur-lbp") }
    @Test fun statsSpending() = show("105-six-stats-spending", Route.Stats) { tap("stats-tab-1") }
    @Test fun statsReports() = show("106-six-stats-reports", Route.Stats) { tap("stats-tab-2") }
    @Test fun budgets() = show("107-six-budgets", Route.Budgets)
    @Test fun goals() = show("108-six-goals", Route.Goals)
    @Test fun reports() = show("109-six-reports", Route.FinReports)
    @Test fun debts() = show("110-six-people", Route.Debts)
    @Test fun recurring() = show("111-six-recurring", Route.Recurring)
    @Test fun account() = show("112-six-account", Route.AccountView("a3"))
    @Test fun accountLbp() = show("113-six-account-lbp", Route.AccountView("a5"))
    @Test fun person() = show("114-six-person", Route.PersonPage("p2"))
    @Test fun homeLira() = show("115-six-people-lira", Route.Debts, cur = Cur.LBP)
    @Test fun heavyMovements() = show("116-heavy-movements", Route.TxList, SampleData.live(density = 4))
    @Test fun heavyStatsYear() = show("117-heavy-stats-year", Route.Stats, SampleData.live(density = 4)) { tap("stats-period-2") }
    private val huge = data.copy(accounts = data.accounts.map { if (it.id == "a5") it.copy(openLbp = 9_876_543_210L) else it })
    @Test fun hugeLiraHome() = show("118-huge-lira-home", Route.Home, huge)
    @Test fun hugeLiraAccount() = show("119-huge-lira-account", Route.AccountView("a5"), huge)
    @Test fun hugeLiraPeople() = show("120-huge-lira-people", Route.Debts, huge.copy(entries = huge.entries + Entry("big1", "p2", Cur.LBP, 4_500_000_000L, 1, "2026-12-01")), cur = Cur.LBP)
}
