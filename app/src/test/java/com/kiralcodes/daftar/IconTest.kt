package com.kiralcodes.daftar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * The launcher icon, taken from the app's real resources (@mipmap/ic_launcher) and drawn the way a
 * launcher does: a circle mask, a rounded-square mask, and the themed (monochrome) look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "xxhdpi")
class IconTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val size = 432

    private fun adaptive(res: Int): AdaptiveIconDrawable {
        val d = context.getDrawable(res)
        assertTrue("the launcher icon must be adaptive", d is AdaptiveIconDrawable)
        return d as AdaptiveIconDrawable
    }

    private fun masked(d: AdaptiveIconDrawable, mask: Path): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.clipPath(mask)
        // The adaptive icon is 108dp with a 72dp visible window; scale that window to the bitmap.
        val over = (size * 108f / 72f).toInt()
        val off = -(over - size) / 2
        d.setBounds(off, off, off + over, off + over)
        d.draw(c)
        return bmp
    }

    @Test fun launcherIcon() {
        val icon = adaptive(R.mipmap.ic_launcher)
        val round = adaptive(R.mipmap.ic_launcher_round)
        assertNotNull(icon.foreground); assertNotNull(icon.background); assertNotNull(icon.monochrome)

        val circle = Path().apply { addOval(RectF(0f, 0f, size.toFloat(), size.toFloat()), Path.Direction.CW) }
        val squircle = Path().apply { addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), size * 0.3f, size * 0.3f, Path.Direction.CW) }

        val a = masked(round, circle)
        val b = masked(icon, squircle)
        // Themed icon: the monochrome layer in one colour on a pale tile, as Android 13+ does.
        val themed = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        run {
            val c = Canvas(themed)
            c.clipPath(circle)
            c.drawColor(Color.rgb(0xD6, 0xE3, 0xFF))
            val m = icon.monochrome!!
            m.colorFilter = PorterDuffColorFilter(Color.rgb(0x1F, 0x3A, 0x7A), PorterDuff.Mode.SRC_IN)
            val over = (size * 108f / 72f).toInt(); val off = -(over - size) / 2
            m.setBounds(off, off, off + over, off + over)
            m.draw(c)
        }

        val gap = 40
        val sheet = Bitmap.createBitmap(size * 3 + gap * 4, size + gap * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.rgb(0xE0, 0xE0, 0xE0))
        val p = Paint()
        c.drawBitmap(a, gap.toFloat(), gap.toFloat(), p)
        c.drawBitmap(b, (size + gap * 2).toFloat(), gap.toFloat(), p)
        c.drawBitmap(themed, (size * 2 + gap * 3).toFloat(), gap.toFloat(), p)

        val dir = File(System.getProperty("screens.dir") ?: "build/outputs/screens").apply { mkdirs() }
        FileOutputStream(File(dir, "70-launcher-icon.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Not blank: the centre of the foreground must differ from the corner of the background.
        assertTrue(a.getPixel(size / 2, size / 2) != a.getPixel(size / 6, size / 2))
    }
}
