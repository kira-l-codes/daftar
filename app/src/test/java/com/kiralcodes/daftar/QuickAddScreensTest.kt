package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
 * 1.22.0: the quick entry drawn on the JVM, so the built screen can be put next to the approved Stitch screen
 * ("إضافة سريعة" light and dark, the category card, and "صنّف الحركة").
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class QuickAddScreensTest {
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

    private val data = LedgerData(
        accounts = listOf(Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000), Account("a2", "Whish", openUsd = 132_000)),
        txs = listOf(
            Tx("h1", TxKind.EXPENSE, "a1", "", Cur.LBP, 45_000, "car.fuel", "2026-12-08", "بنزين", "08:10"),
            Tx("h2", TxKind.EXPENSE, "a1", "", Cur.USD, 2_500, "food.grocery", "2026-12-07", "سوبرماركت"),
            Tx("h3", TxKind.EXPENSE, "a2", "", Cur.LBP, 300_000, "transport", "2026-12-06", ""),
            Tx("h4", TxKind.INCOME, "a2", "", Cur.USD, 60_000, "salary", "2026-12-05", "راتب"),
            Tx("h5", TxKind.EXPENSE, "a1", "", Cur.LBP, 45_000, "", "2026-12-09", "شي تاني"),
        ),
    )

    private fun show(route: Route, mode: ThemeMode = ThemeMode.LIGHT) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(
                data = data, onChange = {}, today = { day }, initialRoute = route,
                currentVersion = "1.0.0", themeMode = mode,
            )
        }
    }

    private fun type(vararg keys: String) { keys.forEach { compose.onNodeWithText(it).performClick() } }

    @Test fun quickAddExpense() {
        show(Route.QuickAdd(TxKind.EXPENSE))
        compose.onNodeWithText("ل.ل").performClick()
        type("4", "5", "0", "0", "0")
        compose.onNodeWithTag("quick-note").performTextInput("بنزين")
        shoot("170-quick-add-expense")
    }

    @Test fun quickAddIncome() {
        show(Route.QuickAdd(TxKind.INCOME))
        compose.onNodeWithText("ل.ل").performClick()
        type("2", "5", "0", "0", "0", "0")
        shoot("171-quick-add-income")
    }

    @Test fun quickAddExpenseDark() {
        show(Route.QuickAdd(TxKind.EXPENSE), mode = ThemeMode.DARK)
        compose.onNodeWithText("ل.ل").performClick()
        type("4", "5", "0", "0", "0")
        shoot("172-quick-add-expense-dark")
    }

    @Test fun quickAddNewCategoryCard() {
        // The card takes the keypad's place, so this state is taller than the entry alone: draw it on a phone tall enough
        // for the whole card, the way the approved screen shows it.
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h1000dp-xxhdpi")
        show(Route.QuickAdd(TxKind.EXPENSE))
        // The amount is typed on the keypad, then the "+" chip swaps the keypad for the category card. The clock runs
        // itself here so the card is composed before the name is typed into it.
        compose.mainClock.autoAdvance = true
        type("4", "5", "0", "0", "0")
        compose.onNodeWithTag("quick-new-cat").performClick()
        compose.onNodeWithTag("newcat-name").performTextInput("بنزين")
        compose.mainClock.autoAdvance = false
        shoot("173-quick-add-new-category")
    }

    @Test fun classifySheet() {
        show(Route.TxList)
        compose.onNodeWithTag("classify-h5").performClick()
        shoot("174-classify-sheet")
    }
}
