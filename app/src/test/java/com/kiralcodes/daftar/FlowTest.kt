package com.kiralcodes.daftar

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Taps through the real screens: add an entry, see the balance, close it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class FlowTest {
    @get:Rule
    val compose = createComposeRule()

    private var saved: LedgerData? = null
    private var ids = 0

    private fun launch(start: LedgerData = LedgerData()) {
        compose.setContent {
            val d = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(start) }
            DaftarScreen(
                data = d.value,
                onChange = { d.value = it; saved = it },
                today = { LocalDate.of(2026, 12, 1) },
                newId = { "id" + (++ids) },
                currentVersion = "1.0.0",
            )
        }
    }

    // The editor's text fields, in layout order: amount, then name, then note.
    private fun typeInto(index: Int, text: String) {
        compose.onAllNodes(hasSetTextAction())[index].performTextInput(text)
    }

    private fun typeAmount(text: String) = typeInto(0, text)
    private fun typeName(text: String) = typeInto(1, text)

    @Test fun addingAnEntryCreatesPersonAndBalance() {
        launch()
        compose.onNodeWithText("+  قيد جديد").performClick()
        typeName("سارة")
        typeAmount("120.5")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val d = saved!!
        assertEquals(listOf("سارة"), d.people.map { it.name })
        assertEquals(1, d.entries.size)
        val e = d.entries[0]
        assertEquals(12050L, e.a)
        assertEquals(1, e.s)
        assertEquals(Cur.USD, e.c)
        assertEquals("2026-12-01", e.d)
    }

    @Test fun missingAmountShowsAMessageAndSavesNothing() {
        launch()
        compose.onNodeWithText("+  قيد جديد").performClick()
        typeName("سارة")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.onNode(hasText("اكتب مبلغ", substring = true)).assertExists()
        assertTrue(saved == null)
    }

    @Test fun directionIsPresetForANewEntry() {
        launch()
        compose.onNodeWithText("+  قيد جديد").performClick()
        typeName("سارة")
        typeAmount("50")
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, saved!!.entries[0].s)
    }

    @Test fun existingNameReusesThePerson() {
        val start = LedgerData(listOf(Person("p1", "Sara")), emptyList())
        launch(start)
        compose.onNodeWithText("+  قيد جديد").performClick()
        typeName("sara ")
        compose.onNode(hasText("له عندي", substring = true)).performClick()
        typeAmount("5000")
        compose.onNodeWithText("ل.ل").performClick()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        val d = saved!!
        assertEquals(1, d.people.size)
        assertEquals("p1", d.entries[0].p)
        assertEquals(Cur.LBP, d.entries[0].c)
        assertEquals(-1, d.entries[0].s)
        assertEquals(5000L, d.entries[0].a)
    }

    @Test fun amountShowsThousandsWhileTypingAndSavesThePlainNumber() {
        launch()
        compose.onNodeWithText("+  قيد جديد").performClick()
        typeName("سارة")
        compose.onNodeWithText("ل.ل").performClick()
        typeAmount("900000")
        compose.onNodeWithText("900,000").assertExists()
        compose.onNodeWithText("حفظ القيد").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(900000L, saved!!.entries[0].a)
        assertEquals(Cur.LBP, saved!!.entries[0].c)
    }
}
