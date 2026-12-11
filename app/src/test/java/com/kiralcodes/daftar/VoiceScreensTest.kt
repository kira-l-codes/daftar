package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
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
 * 1.26.0: the voice entry drawn on the JVM, so the built screens can be put next to the approved Stitch screens: the
 * pill on the movements screen, the listening sheet, and the confirm card.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class VoiceScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val day = LocalDate.of(2026, 12, 11)

    private val data = LedgerData(
        accounts = listOf(Account("a1", "كاش", openUsd = 47_500, openLbp = 3_650_000), Account("a2", "واش", openUsd = 132_000)),
        txs = listOf(
            Tx("h1", TxKind.EXPENSE, "a1", "", Cur.LBP, 45_000, "car.fuel", "2026-12-08", "بنزين", "08:10"),
            Tx("h2", TxKind.EXPENSE, "a1", "", Cur.USD, 2_500, "food.grocery", "2026-12-07", "سوبرماركت"),
            Tx("h3", TxKind.EXPENSE, "a2", "", Cur.LBP, 300_000, "transport", "2026-12-06", ""),
            Tx("h4", TxKind.INCOME, "a2", "", Cur.USD, 60_000, "salary", "2026-12-05", "راتب"),
        ),
    )

    private fun showMovements(mode: ThemeMode = ThemeMode.LIGHT) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(
                data = data, onChange = {}, today = { day }, initialRoute = Route.TxList,
                currentVersion = "1.0.0", themeMode = mode,
            )
        }
    }

    /** The sheet and the card on their own, over the movements screen's paper, as the design draws them. */
    private fun showOver(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(D.Surface)) { content() }
                }
            }
        }
    }

    @Test fun thePillSitsOnTheMovementsScreen() {
        showMovements()
        compose.onNodeWithTag("voice-pill").assertExists()
        shoot("180-voice-pill")
    }

    @Test fun thePillInDarkMode() {
        showMovements(mode = ThemeMode.DARK)
        shoot("181-voice-pill-dark")
    }

    @Test fun theListeningSheet() {
        showOver {
            VoiceListeningSheet(
                said = "صرفت عشرين دولار عالبنزين", level = 0.62f, problem = null,
                onCancel = {}, onStop = {},
            )
        }
        shoot("182-voice-listening")
    }

    @Test fun theListeningSheetWhenNothingWasHeard() {
        showOver {
            VoiceListeningSheet(said = "", level = 0.1f, problem = SpeechProblem.NETWORK, onCancel = {}, onStop = {})
        }
        shoot("183-voice-listening-problem")
    }

    @Test fun theConfirmCard() {
        val draft = Voice.parse("صرفت عشرين دولار عالبنزين", cats = data.cats, txs = data.txs, today = day)
        showOver {
            VoiceConfirmCard(data = data, draft = draft, newId = { "v1" }, onCancel = {}, onSave = {}, onChangeData = {})
        }
        shoot("184-voice-confirm")
    }

    @Test fun aSentenceWithNoCategoryStillShowsTheCard() {
        val draft = Voice.parse("صرفت 30 دولار", cats = data.cats, txs = data.txs, today = day)
        showOver {
            VoiceConfirmCard(data = data, draft = draft, newId = { "v2" }, onCancel = {}, onSave = {}, onChangeData = {})
        }
        shoot("185-voice-confirm-no-category")
    }
}
