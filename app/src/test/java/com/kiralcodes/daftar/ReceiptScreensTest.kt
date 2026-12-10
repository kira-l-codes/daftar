package com.kiralcodes.daftar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * 1.25.0: the receipts screens drawn on the JVM, to put beside the approved Stitch concept («خزانة الإيصالات»):
 * the shelf, the movements list with its marks, one receipt full screen, the form's receipt block and the sheet.
 * The photos are drawn here as small receipt-like prints and written where the app keeps its own.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ReceiptScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val day = LocalDate.of(2026, 12, 9)

    /** A print that reads as a receipt from a distance: paper, a dark header line, a column of items and a total. */
    private fun print(name: String, items: Int, tint: Int = Color.rgb(38, 34, 28)) {
        val w = 300
        val h = 400
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(250, 246, 238))
        val p = Paint().apply { color = tint; isAntiAlias = false }
        c.drawRect(60f, 34f, 240f, 44f, p)
        c.drawRect(90f, 56f, 210f, 62f, p)
        var y = 90f
        repeat(items) {
            c.drawRect(30f, y, 190f, y + 6f, p)
            c.drawRect(230f, y, 270f, y + 6f, p)
            y += 26f
        }
        c.drawRect(30f, y + 10f, 270f, y + 12f, p)
        c.drawRect(150f, y + 24f, 270f, y + 34f, p)
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "receipts").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    @Before fun photos() {
        print("p1a.jpg", 5)
        print("p2b.jpg", 3)
        print("p3c.jpg", 7)
        print("p4d.jpg", 2)
    }

    private val data = LedgerData(
        accounts = listOf(Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000), Account("a2", "Whish", openUsd = 132_000)),
        txs = listOf(
            Tx("r1", TxKind.EXPENSE, "a1", "", Cur.USD, 4_500, "food.grocery", "2026-12-08", "سوبرماركت", "08:10", emptyList(), listOf("p1a.jpg")),
            Tx("r2", TxKind.EXPENSE, "a2", "", Cur.LBP, 45_000, "car.fuel", "2026-12-07", "بنزين", "", emptyList(), listOf("p2b.jpg")),
            Tx("r3", TxKind.EXPENSE, "a1", "", Cur.USD, 12_000, "bills", "2026-12-05", "كهرباء", "", emptyList(), listOf("p3c.jpg", "p4d.jpg")),
            Tx("r4", TxKind.EXPENSE, "a1", "", Cur.USD, 2_500, "food.restaurant", "2026-11-20", "عشاء", "", emptyList(), listOf("p4d.jpg")),
            Tx("r5", TxKind.EXPENSE, "a1", "", Cur.LBP, 300_000, "transport", "2026-12-09", "تاكسي"),
            Tx("r6", TxKind.EXPENSE, "a1", "", Cur.USD, 8_000, "shop", "2026-12-09", ""),
            Tx("r7", TxKind.INCOME, "a2", "", Cur.USD, 60_000, "salary", "2026-12-05", "راتب"),
            Tx("r8", TxKind.EXPENSE, "a1", "", Cur.LBP, 90_000, "car.fuel", "2026-12-04", "بنزين"),
            Tx("r9", TxKind.EXPENSE, "a1", "", Cur.USD, 1_500, "food.grocery", "2026-12-03", "خضرة"),
        ),
    )

    private fun show(route: Route, mode: ThemeMode = ThemeMode.LIGHT, drawer: Boolean = false) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(
                data = data, onChange = {}, today = { day }, initialRoute = route, initialDrawer = drawer,
                currentVersion = "1.0.0", themeMode = mode,
            )
        }
    }

    @Test fun receiptsShelf() {
        show(Route.Receipts)
        shoot("182-receipts")
    }

    @Test fun receiptsShelfDark() {
        show(Route.Receipts, mode = ThemeMode.DARK)
        shoot("183-receipts-dark")
    }

    @Test fun receiptsMissing() {
        show(Route.Receipts)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("بلا إيصال · 5").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        shoot("184-receipts-missing")
    }

    @Test fun movementsWithReceipts() {
        show(Route.TxList)
        shoot("185-movements-receipts")
    }

    @Test fun movementsWithReceiptsDark() {
        show(Route.TxList, mode = ThemeMode.DARK)
        shoot("186-movements-receipts-dark")
    }

    @Test fun receiptFullScreen() {
        show(Route.ReceiptView("r3"))
        shoot("187-receipt-viewer")
    }

    @Test fun receiptFullScreenDark() {
        show(Route.ReceiptView("r3"), mode = ThemeMode.DARK)
        shoot("188-receipt-viewer-dark")
    }

    /** The receipt block sits below the fold of the form, so the picture is taken with the form scrolled to it. */
    private fun scrollToReceipt() {
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("receipt-field").performScrollTo()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    @Test fun formReceiptBlock() {
        show(Route.TxEdit("r3", TxKind.EXPENSE))
        scrollToReceipt()
        shoot("189-movement-receipt")
    }

    @Test fun formReceiptBlockDark() {
        show(Route.TxEdit("r3", TxKind.EXPENSE), mode = ThemeMode.DARK)
        scrollToReceipt()
        shoot("190-movement-receipt-dark")
    }

    @Test fun receiptSheet() {
        show(Route.TxEdit("r1", TxKind.EXPENSE))
        scrollToReceipt()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("receipt-add-tile").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("receipt-sheet", useUnmergedTree = true).assertExists()
        shoot("191-receipt-sheet")
    }

    @Test fun drawerWithReceipts() {
        show(Route.Home, drawer = true)
        shoot("192-drawer-receipts")
    }
}
