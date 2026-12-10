package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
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
 * 1.24.0: the tags screens drawn on the JVM, to put beside the approved Stitch concept ("الوسوم على الهامش"):
 * the tags screen, a movement form with its tags, and the movements list with the tag tabs, in both looks.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class LabelsScreensTest {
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
            Tx("h1", TxKind.EXPENSE, "a1", "", Cur.LBP, 45_000, "car.fuel", "2026-12-08", "بنزين", "08:10", listOf("g2")),
            Tx("h2", TxKind.EXPENSE, "a1", "", Cur.USD, 2_500, "food.grocery", "2026-12-07", "سوبرماركت", "", listOf("g1", "g3")),
            Tx("h3", TxKind.EXPENSE, "a2", "", Cur.LBP, 300_000, "transport", "2026-12-06", "", "", listOf("g2")),
            Tx("h4", TxKind.INCOME, "a2", "", Cur.USD, 60_000, "salary", "2026-12-05", "راتب"),
            Tx("h5", TxKind.EXPENSE, "a1", "", Cur.LBP, 45_000, "", "2026-12-09", "شي تاني"),
        ),
        labels = listOf(
            Tag("g1", "عيد", 1),
            Tag("g2", "سفر", 3),
            Tag("g3", "بيت", 2),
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

    @Test fun labelsScreen() {
        show(Route.Labels)
        shoot("175-labels")
    }

    @Test fun labelsScreenDark() {
        show(Route.Labels, mode = ThemeMode.DARK)
        shoot("176-labels-dark")
    }

    @Test fun movementWithTags() {
        show(Route.TxEdit("h2", TxKind.EXPENSE))
        shoot("177-movement-labels")
    }

    @Test fun movementWithTagsDark() {
        show(Route.TxEdit("h2", TxKind.EXPENSE), mode = ThemeMode.DARK)
        shoot("178-movement-labels-dark")
    }

    @Test fun movementsWithTabs() {
        show(Route.TxList)
        shoot("179-movements-tabs")
    }

    @Test fun movementsWithTabsDark() {
        show(Route.TxList, mode = ThemeMode.DARK)
        shoot("180-movements-tabs-dark")
    }
}
