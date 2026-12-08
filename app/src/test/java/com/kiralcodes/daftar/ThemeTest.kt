package com.kiralcodes.daftar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dark mode (1.14.0): the light colours stay exactly as they were, the dark ones are readable, and the setting works. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun lum(c: Color): Double {
        fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    private fun ratio(a: Color, b: Color): Double { val x = lum(a); val y = lum(b); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05) }

    @Test fun lightColoursAreTheOnesTheAppAlwaysHad() {
        Theme.dark = false
        assertEquals(Color(0xFFFCF7F1), Palette.Bg); assertEquals(Color(0xFFFAF3EC), Palette.Card); assertEquals(Color(0xFF1A1713), Palette.Ink)
        assertEquals(Color(0xFF6F665A), Palette.Muted); assertEquals(Color(0xFFD9CCBA), Palette.Line); assertEquals(Color(0xFFEFE5D7), Palette.Chip)
        assertEquals(Color(0xFF4D6540), Palette.Green); assertEquals(Color(0xFFE4EBDC), Palette.GreenSoft); assertEquals(Color(0xFFA23C2B), Palette.Red); assertEquals(Color(0xFFF3DFD8), Palette.RedSoft)
        assertEquals(Color(0xFFF0E6DA), D.Container); assertEquals(Color(0xFFD2C5B3), D.Outline); assertEquals(Color(0xFF4F473D), D.OnVariant); assertEquals(Color(0xFFE5DCCD), D.Track)
        assertEquals(Color.White, Theme.OnAccent); assertEquals(Color.White, Theme.Raised); assertEquals(Palette.Ink, Theme.Edge)
        assertEquals(Color(0xFF4D6540), D.GreenFill); assertEquals(Color(0xFFA23C2B), D.RedFill)
    }

    @Test fun darkTextIsReadableOnEverySurface() {
        Theme.dark = true
        try {
            val surfaces = listOf(Palette.Bg, Palette.Card, Palette.Chip, Theme.Raised, D.Container, Palette.GreenSoft, Palette.RedSoft)
            for (s in surfaces) {
                assertTrue("ink on $s", ratio(Palette.Ink, s) >= 7.0)
                assertTrue("muted on $s", ratio(Palette.Muted, s) >= 4.5)
                assertTrue("green on $s", ratio(Palette.Green, s) >= 4.5)
                assertTrue("red on $s", ratio(Palette.Red, s) >= 4.5)
                assertTrue("variant on $s", ratio(D.OnVariant, s) >= 4.5)
            }
            // Text on the ink-coloured fills (buttons, the add button, the selected tab).
            assertTrue(ratio(Theme.OnAccent, Palette.Ink) >= 7.0)
            // White text on the solid green and red fills.
            assertTrue(ratio(Color.White, D.GreenFill) >= 4.5)
            assertTrue(ratio(Color.White, D.RedFill) >= 4.5)
            // The outlines have to show against the page without shouting.
            assertTrue(ratio(Theme.Edge, Palette.Bg) >= 3.0)
            assertTrue(ratio(Theme.AmberText, Palette.Card) >= 4.5)
        } finally { Theme.dark = false }
    }

    @Test fun modeNamesRoundTripAndUnknownMeansAuto() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.of(it.id)) }
        assertEquals(ThemeMode.AUTO, ThemeMode.of(null)); assertEquals(ThemeMode.AUTO, ThemeMode.of("blue"))
    }

    @Test fun settingsPicksTheMode() {
        var picked: ThemeMode? = null
        compose.setContent { DaftarScreen(data = LedgerData(), onChange = {}, initialRoute = Route.Menu, themeMode = ThemeMode.LIGHT, onThemeMode = { picked = it }) }
        compose.onNodeWithText("داكن").performClick()
        assertEquals(ThemeMode.DARK, picked)
        compose.onNodeWithText("تلقائي").performClick()
        assertEquals(ThemeMode.AUTO, picked)
    }

    @Test fun darkModeDrawsTheDarkPaletteAndLightPutsItBack() {
        var mode = androidx.compose.runtime.mutableStateOf(ThemeMode.DARK)
        compose.setContent { DaftarScreen(data = LedgerData(), onChange = {}, initialRoute = Route.Menu, themeMode = mode.value) }
        compose.waitForIdle()
        assertTrue(Theme.dark)
        mode.value = ThemeMode.LIGHT
        compose.waitForIdle()
        assertTrue(!Theme.dark)
    }
}
