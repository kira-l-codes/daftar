package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** 1.19.3: the 24 / 12 hour setting. Pure rules first, then two renders in 12 hours (named 19x-...). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TimeFormatTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(1_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun defaultIsTwentyFourHours() {
        assertFalse(TimeFmt.h12)
        assertEquals("18:42", TimeFmt.show("18:42"))
        assertEquals("00:05", TimeFmt.show("00:05"))
        assertEquals("08:30", TimeFmt.minutes(8 * 60 + 30))
    }

    @Test fun twelveHourUsesArabicMorningAndEvening() {
        assertEquals("6:42 م", TimeFmt.show("18:42", true))
        assertEquals("12:05 ص", TimeFmt.show("00:05", true))
        assertEquals("12:00 م", TimeFmt.show("12:00", true))
        assertEquals("1:00 م", TimeFmt.show("13:00", true))
        assertEquals("11:59 م", TimeFmt.show("23:59", true))
        assertEquals("9:07 ص", TimeFmt.show("09:07", true))
        assertEquals("8:30 م", TimeFmt.minutes(20 * 60 + 30, true))
    }

    @Test fun emptyOrBrokenTimesAreLeftAlone() {
        assertEquals("", TimeFmt.show("", true))
        assertEquals("25:99", TimeFmt.show("25:99", true))
    }

    @Test fun theChoiceIsSavedOnThePhone() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        TimeFmt.save(ctx, true)
        TimeFmt.h12 = false
        TimeFmt.load(ctx)
        assertEquals(true, TimeFmt.h12)
        TimeFmt.save(ctx, false)
        TimeFmt.load(ctx)
        assertFalse(TimeFmt.h12)
    }

    private fun show(name: String, route: Route) {
        TimeFmt.h12 = true
        try {
            compose.mainClock.autoAdvance = false
            val d = SampleData.live()
            val timed = d.copy(txs = d.txs.mapIndexed { i, t -> if (t.tm.isEmpty()) t.copy(tm = "%02d:%02d".format((7 + i * 3) % 24, (5 + i * 11) % 60)) else t })
            compose.setContent {
                DaftarScreen(data = timed, onChange = {}, today = { SampleData.TODAY }, initialRoute = route, currentVersion = "1.19.3")
            }
            compose.mainClock.advanceTimeBy(500)
            shoot(name)
        } finally {
            TimeFmt.h12 = false
        }
    }

    @Test fun movementsIn12Hours() = show("190-time12-movements", Route.TxList)
    @Test fun settingsIn12Hours() = show("191-time12-settings", Route.Menu)
    @Test fun addMovementIn12Hours() = show("192-time12-add", Route.TxEdit(null, TxKind.EXPENSE))
}
