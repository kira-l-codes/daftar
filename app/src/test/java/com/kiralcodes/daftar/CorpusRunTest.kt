package com.kiralcodes.daftar

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
 * 1.30.7: the corpus Kira's sentences have to pass, run end to end through the real chat screen, the real save gate and
 * the real store, with no network at all.
 *
 * Every sentence is said three times in three separate passes, each pass starting from an empty ledger, so a reading that
 * only works when the ledger happens to look a certain way is caught instead of shipped. [AssistantAi.networkAttempts]
 * has to stay at zero for the whole run: that is what "offline" means here, checked rather than claimed.
 *
 * The report is written to build/outputs/screens/corpus.txt, and the chat after the important saves is drawn to PNGs next
 * to it, so the run can be looked at and not only counted.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class CorpusRunTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 12)
    private var ids = 0

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    /** One sentence and the movements it must produce: amount in minor units, currency, category. */
    private data class Case(
        val said: String,
        val rows: List<Triple<Long, Cur, String>>,
        val day: LocalDate = LocalDate.of(2026, 12, 12),
        val income: Boolean = false,
        val shoot: Boolean = false,
    )

    private val corpus = listOf(
        Case("صرفت اليوم خمسين دولار على مطعم", listOf(Triple(5000L, Cur.USD, "food.restaurant")), shoot = true),
        Case("تلاتين ألف عالمازوت", listOf(Triple(30_000L, Cur.LBP, "car.fuel")), shoot = true),
        Case("دفعت ألف ليرة عالمواصلات", listOf(Triple(1000L, Cur.LBP, "transport"))),
        Case("قبضت خمسمية دولار راتب", listOf(Triple(50_000L, Cur.USD, "salary")), income = true, shoot = true),
        Case(
            "صرفت خمسين دولار عالمطعم و تلاتين ألف عالمازوت و عشرة دولار عالقهوة",
            listOf(Triple(5000L, Cur.USD, "food.restaurant"), Triple(30_000L, Cur.LBP, "car.fuel"), Triple(1000L, Cur.USD, "food.cafe")),
            shoot = true,
        ),
        Case("صرفت ٢٠ دولار عالبنزين", listOf(Triple(2000L, Cur.USD, "car.fuel")), shoot = true),
        Case("صرفت امبارح خمسين دولار عالمطعم", listOf(Triple(5000L, Cur.USD, "food.restaurant")), day = LocalDate.of(2026, 12, 11), shoot = true),
        Case("دفعت مية وخمسين ألف ليرة عالإيجار", listOf(Triple(150_000L, Cur.LBP, "home.rent"))),
        Case("اشتريت اواعي بمية دولار", listOf(Triple(10_000L, Cur.USD, "shop.clothes"))),
        Case("دفعت عشرة دولار تاكسي", listOf(Triple(1000L, Cur.USD, "transport.taxi"))),
        Case("صرفت خمسين دولار عالبنزين", listOf(Triple(5000L, Cur.USD, "car.fuel"))),
        Case("دفعت خمسة دولار عالقهوة", listOf(Triple(500L, Cur.USD, "food.cafe"))),
        Case("صرفت مية دولار عالسوبرماركت", listOf(Triple(10_000L, Cur.USD, "food.grocery"))),
        Case("دفعت تلاتين ألف ليرة عالكهربا", listOf(Triple(30_000L, Cur.LBP, "home.electricity"))),
        Case("صرفت عشرين دولار عالدوا", listOf(Triple(2000L, Cur.USD, "health.pharmacy"))),
        Case("قبضت ألف دولار شغل", listOf(Triple(100_000L, Cur.USD, "freelance")), income = true),
        Case("صرفت خمسة عشر دولار عالانترنت", listOf(Triple(1500L, Cur.USD, "net.internet"))),
        Case("دفعت ألف ليرة عالمواصلات و عشرة دولار عالقهوة", listOf(Triple(1000L, Cur.LBP, "transport"), Triple(1000L, Cur.USD, "food.cafe"))),
        Case("صرفت ٥٠ دولار عالمطعم", listOf(Triple(5000L, Cur.USD, "food.restaurant"))),
        Case("صرفت خمسين دولار عالمطعم و خمسة دولار عالقهوة", listOf(Triple(5000L, Cur.USD, "food.restaurant"), Triple(500L, Cur.USD, "food.cafe"))),
        Case("دفعت مية ليرة عالمواصلات", listOf(Triple(100L, Cur.LBP, "transport"))),
        Case("صرفت عشرين ألف عالمازوت", listOf(Triple(20_000L, Cur.LBP, "car.fuel"))),
        Case("قبضت ميتين دولار راتب", listOf(Triple(20_000L, Cur.USD, "salary")), income = true),
        Case("صرفت تلاتين دولار عالهديه", listOf(Triple(3000L, Cur.USD, "shop.gifts"))),
    )

    /** Sentences that must never be saved by the phone itself, whatever it thinks it read. */
    private val refused = listOf(
        "حولت مية دولار من كاش للبنك",
        "صرفت خمسين دولار",
    )

    private fun start() = LedgerData(
        accounts = listOf(
            Account("a1", "كاش", openUsd = 500_000L, openLbp = 50_000_000L),
            Account("a2", "بنك", openUsd = 100_000L, openLbp = 1_000_000L),
        ),
        cats = emptyList(),
    )

    @Before fun cleanStore() {
        Store.save(context, LedgerData())
    }

    private fun launch() {
        compose.setContent {
            var data by remember { mutableStateOf(start()) }
            AssistantChatScreen(
                data = data,
                key = "",
                newId = { "t" + (ids++) },
                onClose = {},
                onChange = { next -> data = next; Store.save(context, next) },
                onSettings = {},
            )
        }
        compose.waitForIdle()
    }

    private fun say(sentence: String) {
        compose.onNodeWithTag("assistant-chat-input").performTextInput(sentence)
        compose.waitForIdle()
        compose.onNodeWithTag("assistant-chat-send").performClick()
        compose.waitForIdle()
    }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(2_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun runPass(pass: Int, shootThisPass: Boolean) {
        val report = StringBuilder()
        report.append("Daftar assistant corpus, pass ").append(pass).append("\n\n")
        Store.save(context, LedgerData())
        launch()
        var passed = 0
        var failures = 0
        val before = { Store.load(context).txs.size }
        corpus.forEachIndexed { i, c ->
            val was = before()
            say(c.said)
            val txs = Store.load(context).txs.drop(was)
            val expected = c.rows.joinToString(" + ") { (a, cur, cat) ->
                UiText.amount(a, cur) + " " + (if (c.income) "دخل" else "مصروف") + " " + cat
            }
            val actual = if (txs.isEmpty()) "nothing saved" else txs.joinToString(" + ") { t ->
                UiText.amount(t.a, t.c) + " " + (if (t.kind == TxKind.INCOME) "دخل" else "مصروف") + " " + t.cat
            }
            val amountsOk = txs.size == c.rows.size && c.rows.indices.all { k ->
                txs[k].a == c.rows[k].first && txs[k].c == c.rows[k].second && txs[k].cat == c.rows[k].third
            }
            val kindOk = txs.all { (it.kind == TxKind.INCOME) == c.income }
            val dayOk = txs.all { it.d == c.day.toString() }
            val waiting = compose.onAllNodesWithTag("assistant-busy").fetchSemanticsNodes().isNotEmpty()
            val savedTurn = compose.onAllNodesWithTag("assistant-saved").fetchSemanticsNodes().isNotEmpty()
            val ok = amountsOk && kindOk && dayOk && !waiting && savedTurn
            if (ok) passed++ else failures++
            report.append(
                (if (ok) "PASS" else "FAIL") + " | pass " + pass + " | " + c.said + "\n" +
                    "        expected: " + expected + " on " + c.day + (if (c.income) " (دخل)" else "") + "\n" +
                    "        actual:   " + actual + (if (dayOk) "" else "  [wrong day]") +
                    (if (kindOk) "" else "  [wrong kind]") +
                    (if (waiting) "  [showed a waiting line]" else "") +
                    (if (savedTurn) "" else "  [no saved turn]") + "\n",
            )
            if (shootThisPass && c.shoot) shoot("corpus-" + (i + 1).toString().padStart(2, '0'))
        }
        refused.forEach { s ->
            val was = before()
            say(s)
            val txs = Store.load(context).txs.drop(was)
            val ok = txs.isEmpty()
            if (ok) passed++ else failures++
            report.append(
                (if (ok) "PASS" else "FAIL") + " | pass " + pass + " | " + s + " (must not save on the phone)\n" +
                    "        expected: nothing saved\n" +
                    "        actual:   " + (if (txs.isEmpty()) "nothing saved" else txs.size.toString() + " movements") + "\n",
            )
        }
        report.append("\n").append(passed).append(" passed, ").append(failures).append(" failed, out of ")
            .append(corpus.size + refused.size).append(" sentences\n")
        report.append("network attempts so far in this JVM: ").append(AssistantAi.networkAttempts).append("\n")
        File(output, "corpus-pass-" + pass + ".txt").writeText(report.toString())
        println("CORPUS pass " + pass + ": " + passed + " passed, " + failures + " failed, network attempts " + AssistantAi.networkAttempts)
        assertEquals("the local path must not touch the network", 0, AssistantAi.networkAttempts)
        assertEquals("corpus failures in pass " + pass + ":\n" + report, 0, failures)
    }

    @Test fun theCorpusSavesCorrectlyFirstTimeOver() = runPass(1, shootThisPass = true)

    @Test fun theCorpusSavesCorrectlySecondTimeOver() = runPass(2, shootThisPass = false)

    @Test fun theCorpusSavesCorrectlyThirdTimeOver() = runPass(3, shootThisPass = false)
}
