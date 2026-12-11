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
 * 1.28.0: the assistant drawn on the JVM, so the built screens can be put next to the approved Stitch screens: the pill
 * on a list, the sheet ready to record, the sheet without a key, the recording state, and the result card.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AssistantScreensTest {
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
            Tx("h3", TxKind.INCOME, "a2", "", Cur.USD, 100_000, "salary", "2026-12-06", "راتب"),
        ),
    )

    private fun showOver(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme { Box(Modifier.fillMaxSize().background(D.Surface)) { content() } }
            }
        }
    }

    @Test fun thePillSitsOnTheMovementsScreen() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = data, onChange = {}, today = { day }, initialRoute = Route.TxList, currentVersion = "1.0.0")
        }
        compose.onNodeWithTag("assistant-pill").assertExists()
        shoot("200-assistant-pill")
    }

    @Test fun theSheetReadyToRecord() {
        showOver {
            AssistantSheet(
                data = data, key = "AIza-test", recording = false, elapsed = 0, level = 0f, problem = "", denied = false,
                onRecord = {}, onStop = {}, onCancelRecording = {}, onClose = {}, onSettings = {}, onChip = {},
            )
        }
        shoot("201-assistant-sheet")
    }

    @Test fun theSheetWithoutAKey() {
        showOver {
            AssistantSheet(
                data = data, key = "", recording = false, elapsed = 0, level = 0f, problem = "", denied = false,
                onRecord = {}, onStop = {}, onCancelRecording = {}, onClose = {}, onSettings = {}, onChip = {},
            )
        }
        shoot("202-assistant-no-key")
    }

    @Test fun theRecordingState() {
        showOver {
            AssistantSheet(
                data = data, key = "AIza-test", recording = true, elapsed = 4_300, level = 0.6f, problem = "", denied = false,
                onRecord = {}, onStop = {}, onCancelRecording = {}, onClose = {}, onSettings = {}, onChip = {},
            )
        }
        shoot("203-assistant-recording")
    }

    @Test fun theResultCard() {
        val draft = AssistantAi.read(
            """{"transcript":"صرفت عشرين دولار عالبنزين","amount":20,"currency":"USD","category":"بنزين","kind":"expense","date":"2026-12-11","confidence":0.9,"note":""}""",
            data.cats, day, Cur.USD,
        )!!
        showOver {
            VoiceConfirmCard(data = data, draft = draft, newId = { "v1" }, fromAi = true, onCancel = {}, onSave = {}, onChangeData = {})
        }
        shoot("204-assistant-result")
    }
}
