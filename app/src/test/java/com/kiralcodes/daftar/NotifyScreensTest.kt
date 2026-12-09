package com.kiralcodes.daftar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** The notifications page and the settings row that opens it, saved as PNGs named 13x-... */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class NotifyScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(1_000)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(output, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show(name: String, route: Route, s: NotifySettings = NotifySettings(), allowed: Boolean = true, unrestricted: Boolean = true, lastRun: Long = 0L, autostart: String? = null, exact: Boolean = true) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DaftarScreen(data = SampleData.live(), onChange = {}, today = { SampleData.TODAY }, initialRoute = route, currentVersion = "1.13.0", notifySettings = s, notifyAllowed = allowed, notifyUnrestricted = unrestricted, notifyLastRunMs = lastRun, notifyVendorHint = autostart, notifyExactOk = exact)
        }
        compose.mainClock.advanceTimeBy(500)
        shoot(name)
    }

    @Test fun page() = show("130-notify-page", Route.Notifications)

    @Test fun pageDailyOnAndAmountsOn() {
        val d = NotifySettings()
        show("131-notify-page-daily", Route.Notifications, d.copy(on = d.on + (NType.DAILY to true), dailyMinutes = 20 * 60 + 30, showAmounts = true))
    }

    @Test fun pageBlockedByAndroid() {
        show("132-notify-page-blocked", Route.Notifications, allowed = false)
        compose.onNodeWithTag("notif-blocked").assertIsDisplayed()
    }

    @Test fun pageBatteryRestricted() {
        show("156-notify-page-battery", Route.Notifications, unrestricted = false, exact = false, autostart = "هاتفك HiOS (تكنو): نظامه يوقف التطبيقات في الخلفية. افعل ما يلي: 1) إدارة الهاتف (Phone Master) > إدارة التشغيل التلقائي > فعّل دفتر. 2) البطارية > دفتر > اسمح بالعمل في الخلفية دون قيود. 3) من شاشة التطبيقات الأخيرة اضغط على دفتر مطوّلاً واختر القفل.")
        compose.onNodeWithTag("notif-status").assertIsDisplayed()
    }

    @Test fun settingsMenuHasTheRow() = show("133-notify-settings-menu", Route.Menu)
}
