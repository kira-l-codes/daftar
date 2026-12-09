package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** 1.19.4: name search on the people screen, the "لي عنده / له عندي" rows, and the new movement wording. Renders are named 20x-... */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class PeopleSearchTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(1_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val people = listOf(Person("p1", "خالد"), Person("p2", "مجد"), Person("p3", "محمود"), Person("p4", "الأمين"))
    private val data = LedgerData(
        people,
        listOf(
            Entry("e1", "p1", Cur.USD, 1000, 1, "2026-12-01", k = DebtKind.LEND),
            Entry("e2", "p2", Cur.USD, 6000, -1, "2026-12-02", k = DebtKind.BORROW),
            Entry("e3", "p3", Cur.USD, 3000, 1, "2026-12-03", k = DebtKind.LEND),
            Entry("e4", "p4", Cur.USD, 2000, 1, "2026-12-04", k = DebtKind.LEND),
        ),
    )

    @Test fun balanceSignsGiveTheRightLabels() {
        assertEquals(1000L, Ledger.balance(data.entries, "p1", Cur.USD))
        assertEquals(-6000L, Ledger.balance(data.entries, "p2", Cur.USD))
    }

    @Test fun nameSearchIgnoresMarksAndLetterForms() {
        assertTrue(Ledger.nameMatches("أحمد", "احمد"))
        assertTrue(Ledger.nameMatches("إيمان", "ايمان"))
        assertTrue(Ledger.nameMatches("فاطمة", "فاطمه"))
        assertTrue(Ledger.nameMatches("مُحَمَّد", "محمد"))
        assertTrue(Ledger.nameMatches("Michel Haddad", "haddad"))
        assertTrue(Ledger.nameMatches("خالد", ""))
        assertTrue(Ledger.nameMatches("عبد الرحمن", "رحمن"))
        assertFalse(Ledger.nameMatches("خالد", "مجد"))
    }

    @Test fun movementTitlesUseTheAgreedWording() {
        assertEquals("سلّفت خالد", DebtKind.title(DebtKind.LEND, "خالد"))
        assertEquals("استلفت من مجد", DebtKind.title(DebtKind.BORROW, "مجد"))
        assertEquals("سدّد لي خالد", DebtKind.title(DebtKind.GOT, "خالد"))
        assertEquals("سدّدت لمجد", DebtKind.title(DebtKind.PAID, "مجد"))
        assertEquals("سدّدت للأمين", DebtKind.title(DebtKind.PAID, "الأمين"))
        assertEquals(null, DebtKind.title("", "خالد"))
    }

    @Test fun savedEntriesAreNotRewritten() {
        // Titles are built when shown: the saved entry (and its JSON) holds only the kind letter and the note.
        val back = Ledger.decode(Ledger.encode(data))!!
        assertEquals(data.entries, back.entries)
        assertTrue(Ledger.encode(data).contains("\"k\":\"b\""))
    }

    private fun screen() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = data, onChange = {}, today = { SampleData.TODAY }, initialRoute = Route.Debts, currentVersion = "1.19.4")
        }
        compose.mainClock.advanceTimeBy(500)
    }

    @Test fun listLight() {
        Theme.dark = false
        screen()
        // Khaled, Mahmoud and Al-Amin owe me (green rows), Majd is owed by me (red row).
        val texts = compose.onAllNodes(hasText("عند", substring = true)).fetchSemanticsNodes().flatMap { n ->
            n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.map { it.text } ?: emptyList()
        }
        assertEquals(texts.toString(), 3, texts.count { it == "لي عنده" })
        assertEquals(texts.toString(), 1, texts.count { it == "له عندي" })
        shoot("200-people-light")
    }

    @Test fun searchFiltersByNameLight() {
        Theme.dark = false
        screen()
        compose.onNodeWithTag("people-search").performTextInput("مح")
        compose.mainClock.advanceTimeBy(300)
        compose.onNode(hasText("محمود")).assertIsDisplayed()
        assertTrue(compose.onAllNodes(hasText("خالد")).fetchSemanticsNodes().isEmpty())
        shoot("201-people-search-light")
        compose.onNodeWithTag("people-search-clear").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.onNode(hasText("خالد")).assertIsDisplayed()
    }

    @Test fun searchWithNoResultDark() {
        Theme.dark = true
        try {
            screen()
            compose.onNodeWithTag("people-search").performTextInput("زيد")
            compose.mainClock.advanceTimeBy(300)
            compose.onNode(hasText("لا يوجد شخص بهذا الاسم")).assertIsDisplayed()
            shoot("202-people-search-none-dark")
        } finally { Theme.dark = false }
    }

    @Test fun searchDark() {
        Theme.dark = true
        try {
            screen()
            compose.onNodeWithTag("people-search").performTextInput("ا")
            compose.mainClock.advanceTimeBy(300)
            shoot("203-people-search-dark")
        } finally { Theme.dark = false }
    }
}
