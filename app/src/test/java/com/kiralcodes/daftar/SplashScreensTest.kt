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

/**
 * 1.23.0: the opening screen drawn on the JVM at six moments of its 1.25 s, so the built animation can be checked
 * against the approved Stitch still («شاشة البداية - الغلاف بينفتح (منتصف الحركة)») frame by frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class SplashScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val output: File
        get() = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }

    private fun frames(prefix: String, mode: ThemeMode) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SplashScreen(dark = mode == ThemeMode.DARK, onDone = {})
        }
        val moments = listOf(0, 150, 300, 500, 700, 950, 1250)
        var at = 0L
        for (m in moments) {
            compose.mainClock.advanceTimeBy(m - at)
            at = m.toLong()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            FileOutputStream(File(output, "$prefix-$m.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun openingLight() = frames("180-splash", ThemeMode.LIGHT)

    @Test fun openingDark() = frames("181-splash-dark", ThemeMode.DARK)
}
