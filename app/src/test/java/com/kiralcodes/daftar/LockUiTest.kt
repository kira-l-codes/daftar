package com.kiralcodes.daftar

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The lock screen while the wrong-PIN wait is running. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class LockUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test fun waitShowsTheCountdownAndTakesNoPin() {
        var tries = 0
        compose.setContent { LockScreen(onUnlock = { tries++; false }, onFingerprint = null, remainingMs = { 252_000L }) }
        compose.onNodeWithText("محاولات خاطئة كثيرة").assertIsDisplayed()
        compose.onNodeWithTag("lock-countdown").assertIsDisplayed()
        compose.onNodeWithText("4:12").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTextCount("فتح"))
        assertEquals(0, tries)
    }

    @Test fun wrongPinShowsTheWaitOnceTheLimitIsHit() {
        var fails = 0
        val pinCheck: (String) -> Boolean = { fails++; false }
        compose.setContent { LockScreen(onUnlock = pinCheck, onFingerprint = null, remainingMs = { if (fails >= 5) 30_000L else 0L }) }
        compose.onNodeWithText("فتح").assertIsDisplayed()
        repeat(5) { compose.onNodeWithText("فتح").performClick() }
        compose.onNodeWithText("محاولات خاطئة كثيرة").assertIsDisplayed()
        compose.onNodeWithText("0:30").assertIsDisplayed()
        assertEquals(5, fails)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(t: String): Int =
        onAllNodesWithText(t).fetchSemanticsNodes().size
}
