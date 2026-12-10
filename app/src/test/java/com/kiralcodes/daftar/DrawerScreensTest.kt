package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * 1.25.1: the drawer on the phone Kira actually holds. 720x1600 pixels at 320dpi is 360x800 dp, which is
 * shorter than the 891dp the other screen tests draw at, and it is where the entries past «الوسوم» used to
 * fall off the bottom with no way to reach them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class DrawerScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val day = LocalDate.of(2026, 12, 10)

    private val data = LedgerData(
        accounts = listOf(Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000), Account("a2", "Whish", openUsd = 132_000)),
        txs = listOf(
            Tx("d1", TxKind.EXPENSE, "a1", "", Cur.USD, 4_500, "food.grocery", "2026-12-08", "سوبرماركت", "08:10", emptyList()),
            Tx("d2", TxKind.EXPENSE, "a2", "", Cur.LBP, 45_000, "car.fuel", "2026-12-07", "بنزين"),
            Tx("d3", TxKind.INCOME, "a2", "", Cur.USD, 60_000, "salary", "2026-12-05", "راتب"),
        ),
    )

    private fun show(mode: ThemeMode = ThemeMode.LIGHT) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(
                data = data, onChange = {}, today = { day }, initialRoute = Route.Home, initialDrawer = true,
                currentVersion = "1.0.0", themeMode = mode,
            )
        }
    }

    /** «الإيصالات» sits with the movements, so it is on screen without touching the drawer at all. */
    @Test fun receiptsEntryIsOnScreen() {
        show()
        compose.onNodeWithText("الإيصالات").assertIsDisplayed()
        shoot("193-drawer-top")
    }

    @Test fun receiptsEntryIsOnScreenDark() {
        show(mode = ThemeMode.DARK)
        compose.onNodeWithText("الإيصالات").assertIsDisplayed()
        shoot("194-drawer-top-dark")
    }

    /** Every entry past the fold is still reachable: the last one, «الإعدادات», scrolls into view. */
    @Test fun everyEntryReaches() {
        show()
        compose.mainClock.autoAdvance = true
        listOf("الوسوم", "سعر الصرف", "الإعدادات").forEach { entry ->
            compose.onNodeWithText(entry).performScrollTo().assertIsDisplayed()
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        shoot("195-drawer-bottom")
    }
}
