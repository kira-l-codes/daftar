package com.kiralcodes.daftar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos

/**
 * 1.23.0: the opening screen, "الغلاف بينفتح".
 *
 * The design is Stitch's «شاشة البداية - الغلاف بينفتح (منتصف الحركة)» in the Daftar project. The still shows the
 * notebook caught mid-open, so the build animates into exactly that frame: the cover swings around the spine from
 * lying on the page to standing open to the right, the ruled lines fade in behind it, then the wordmark and the rule
 * under it, and the bottom rule is the real loading bar. Every beat is a fraction of one 1.25 s clock, so the whole
 * thing ends on the same frame no matter how the frames fall, and the caller cross-fades the app in under the frame.
 */
internal object SplashDesign {
    const val TOTAL_MS = 1250f
    /** Where the cover stops: the angle that puts its free edge 64 dp right of the spine, as the approved still has it. */
    const val COVER_DEG = 119f
    /** The Amiri wordmark of the still. The app's own text is Cairo; this one word is the mark. */
    val Wordmark: FontFamily = FontFamily(Font(R.font.amiri_bold, FontWeight.Bold))
}

private fun seg(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun easeOut(p: Float): Float {
    val q = 1f - p
    return 1f - q * q * q
}

@Composable
fun SplashScreen(dark: Boolean, onDone: () -> Unit) {
    Theme.dark = dark
    val bg = Palette.Bg
    val ink = Palette.Ink
    val red = Palette.Red
    val page = Palette.Card
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(1f, tween(SplashDesign.TOTAL_MS.toInt(), easing = LinearEasing))
        onDone()
    }
    val measurer = rememberTextMeasurer()
    Box(Modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawOpening(clock.value * SplashDesign.TOTAL_MS, ink, red, page, measurer)
        }
    }
}

private fun DrawScope.drawOpening(t: Float, ink: Color, red: Color, page: Color, measurer: TextMeasurer) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val s = 1.dp.toPx()

    // 1. 0-150 ms: the 2 dp frame draws in from the four corners.
    val fp = easeOut(seg(t, 0f, 150f))
    if (fp > 0f) {
        val inset = 22f * s
        val stroke = 2f * s
        val left = inset
        val top = inset
        val right = w - inset
        val bottom = h - inset
        // The arms meet in the middle of each side, so the last frame is the whole rectangle.
        val hArm = (right - left) / 2f * fp
        val vArm = (bottom - top) / 2f * fp
        val c = ink.copy(alpha = 0.22f)
        drawLine(c, Offset(left, top), Offset(left + hArm, top), stroke)
        drawLine(c, Offset(left, top), Offset(left, top + vArm), stroke)
        drawLine(c, Offset(right, top), Offset(right - hArm, top), stroke)
        drawLine(c, Offset(right, top), Offset(right, top + vArm), stroke)
        drawLine(c, Offset(left, bottom), Offset(left + hArm, bottom), stroke)
        drawLine(c, Offset(left, bottom), Offset(left, bottom - vArm), stroke)
        drawLine(c, Offset(right, bottom), Offset(right - hArm, bottom), stroke)
        drawLine(c, Offset(right, bottom), Offset(right, bottom - vArm), stroke)
    }

    // 2. 120-520 ms: the notebook rises 24 dp into place.
    val rise = easeOut(seg(t, 120f, 520f))
    val svgLeft = cx - 106f * s
    val svgTop = h * 0.29f + (1f - rise) * 24f * s

    val pageL = svgLeft + 8f * s
    val pageR = svgLeft + 140f * s
    val pageT = svgTop + 24f * s
    val pageB = svgTop + 184f * s
    val edge = 2f * s

    // The cream page.
    drawRect(page, Offset(pageL, pageT), Size(pageR - pageL, pageB - pageT))
    drawRect(ink, Offset(pageL, pageT), Size(pageR - pageL, pageB - pageT), style = Stroke(edge))

    // 3. 150-570 ms: the front cover swings open around the spine, 420 ms, ease-out.
    val open = easeOut(seg(t, 150f, 570f))
    val theta = SplashDesign.COVER_DEG * open * PI.toFloat() / 180f
    val freeX = pageR - 132f * s * cos(theta)
    val skew = 14f * s * open
    val cover = Path().apply {
        moveTo(pageR, pageT)
        lineTo(freeX, pageT - skew)
        lineTo(freeX, pageB - skew)
        lineTo(pageR, pageB)
        close()
    }
    // The hard shadow the open cover casts on the page: 0 to 8 dp.
    val shadowW = 8f * s * easeOut(seg(t, 200f, 600f))
    if (shadowW > 0f) drawRect(ink, Offset(pageR - shadowW, pageT), Size(shadowW, pageB - pageT))
    drawPath(cover, page)
    drawPath(cover, ink, style = Stroke(edge))
    // The 5 dp brick-red strip on the cover's free edge.
    val strip = Path().apply {
        val inward = if (freeX >= pageR) -5f * s else 5f * s
        moveTo(freeX, pageT - skew)
        lineTo(freeX + inward, pageT - skew)
        lineTo(freeX + inward, pageB - skew)
        lineTo(freeX, pageB - skew)
        close()
    }
    drawPath(strip, red)

    // 4. 300-660 ms: «دفتر» and the four ruled lines fade in behind the opening cover.
    val pageWord = easeOut(seg(t, 300f, 480f))
    val wordStyle = TextStyle(fontFamily = SplashDesign.Wordmark, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
    val word = measurer.measure("دفتر", style = wordStyle)
    if (pageWord > 0f) {
        drawText(word, alpha = pageWord, topLeft = Offset(svgLeft + 70f * s - word.size.width / 2f, svgTop + 36f * s))
    }
    val ruleAlpha = 0.28f
    repeat(4) { i ->
        val a = easeOut(seg(t, 300f + i * 40f, 480f + i * 40f)) * ruleAlpha
        if (a > 0f) {
            val y = svgTop + (78f + i * 24f) * s
            drawLine(ink.copy(alpha = a), Offset(svgLeft + 22f * s, y), Offset(svgLeft + 120f * s, y), 1.5f * s)
        }
    }

    // 5. 650-1050 ms: the wordmark wipes in right to left, then the red rule draws outward from its centre.
    val wordTop = svgTop + 196f * s + 40f * s
    val markStyle = TextStyle(fontFamily = SplashDesign.Wordmark, fontSize = 52.sp, fontWeight = FontWeight.Bold, color = ink)
    val mark = measurer.measure("دفتر", style = markStyle)
    val wipe = easeOut(seg(t, 650f, 910f))
    if (wipe > 0f) {
        val left = cx - mark.size.width / 2f
        val right = cx + mark.size.width / 2f
        clipRect(left = right - mark.size.width * wipe, top = wordTop, right = right + 1f, bottom = wordTop + mark.size.height) {
            drawText(mark, topLeft = Offset(left, wordTop))
        }
    }
    val ruleP = easeOut(seg(t, 910f, 1090f))
    if (ruleP > 0f) {
        val full = 130f * s * ruleP
        val y = wordTop + mark.size.height + 12f * s
        drawLine(red, Offset(cx - full / 2f, y), Offset(cx + full / 2f, y), 2f * s)
    }

    // 6. 1050-1250 ms: the bottom rule fills to 35% in red. It is the real loading bar: the caller keeps it here
    // until the app is ready, so a slow start reads as loading instead of a frozen picture.
    val fillP = easeOut(seg(t, 1050f, 1250f))
    val trackW = 300f * s
    val trackR = cx + trackW / 2f
    val trackL = cx - trackW / 2f
    val trackB = h - 64f * s
    drawRect(ink, Offset(trackL, trackB - 2f * s), Size(trackW, 2f * s))
    if (fillP > 0f) {
        val fillW = trackW * 0.35f * fillP
        drawRect(red, Offset(trackR - fillW, trackB - 2f * s), Size(fillW, 2f * s))
    }
}
