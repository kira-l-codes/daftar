@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kiralcodes.daftar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Accounts, money movements and categories, built from the approved Stitch screens:
 * the new home, add record (expense / income), transfer, and the category picker.
 * Colors and sizes come from [D], the same tokens as the debts screens.
 */

// ---------- small drawn icons, so no icon library is needed ----------

@Composable
internal fun Glyph(size: Dp = 24.dp, color: Color = D.OnSurface, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(u: Float, c: Color, w: Float) -> Unit) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        draw(u, color, 1.8f * u)
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.line(c: Color, w: Float, u: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), strokeWidth = w, cap = StrokeCap.Round)

@Composable
internal fun CatIcon(key: String, color: Color = D.OnVariant, size: Dp = 22.dp) {
    Glyph(size, color) { u, c, w ->
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (key) {
            "food" -> {
                line(c, w, u, 7f, 3f, 7f, 21f); line(c, w, u, 4f, 3f, 4f, 9f); line(c, w, u, 10f, 3f, 10f, 9f); line(c, w, u, 4f, 9f, 10f, 9f)
                line(c, w, u, 17f, 3f, 17f, 21f); line(c, w, u, 17f, 3f, 20f, 10f); line(c, w, u, 20f, 10f, 17f, 11f)
            }
            "shop" -> {
                drawRoundRect(c, Offset(4f * u, 8f * u), Size(16f * u, 13f * u), CornerRadius(1.5f * u), style = st)
                drawArc(c, 180f, 180f, false, Offset(8f * u, 3f * u), Size(8f * u, 10f * u), style = st)
            }
            "home" -> {
                val p = Path().apply { moveTo(3f * u, 11f * u); lineTo(12f * u, 3f * u); lineTo(21f * u, 11f * u); moveTo(5.5f * u, 9.5f * u); lineTo(5.5f * u, 20.5f * u); lineTo(18.5f * u, 20.5f * u); lineTo(18.5f * u, 9.5f * u) }
                drawPath(p, c, style = st)
            }
            "transport" -> {
                drawRoundRect(c, Offset(5f * u, 3f * u), Size(14f * u, 15f * u), CornerRadius(3f * u), style = st)
                line(c, w, u, 5f, 11f, 19f, 11f); line(c, w, u, 8f, 18f, 8f, 21f); line(c, w, u, 16f, 18f, 16f, 21f)
                drawCircle(c, 1.2f * u, Offset(8.5f * u, 14.8f * u)); drawCircle(c, 1.2f * u, Offset(15.5f * u, 14.8f * u))
            }
            "car" -> {
                drawRoundRect(c, Offset(3f * u, 11f * u), Size(18f * u, 7f * u), CornerRadius(2f * u), style = st)
                val p = Path().apply { moveTo(6f * u, 11f * u); lineTo(8.5f * u, 6f * u); lineTo(15.5f * u, 6f * u); lineTo(18f * u, 11f * u) }
                drawPath(p, c, style = st)
                drawCircle(c, 1.3f * u, Offset(7.5f * u, 14.5f * u)); drawCircle(c, 1.3f * u, Offset(16.5f * u, 14.5f * u))
            }
            "fun" -> {
                drawCircle(c, 9f * u, Offset(12f * u, 12f * u), style = st)
                drawCircle(c, 1f * u, Offset(9f * u, 10f * u)); drawCircle(c, 1f * u, Offset(15f * u, 10f * u))
                drawArc(c, 20f, 140f, false, Offset(7f * u, 9f * u), Size(10f * u, 8f * u), style = st)
            }
            "net" -> {
                drawArc(c, 215f, 110f, false, Offset(2f * u, 4f * u), Size(20f * u, 20f * u), style = st)
                drawArc(c, 220f, 100f, false, Offset(6f * u, 8f * u), Size(12f * u, 12f * u), style = st)
                drawCircle(c, 1.4f * u, Offset(12f * u, 18.5f * u))
            }
            "bills" -> {
                drawRoundRect(c, Offset(5f * u, 3f * u), Size(14f * u, 18f * u), CornerRadius(1.5f * u), style = st)
                line(c, w, u, 8.5f, 8f, 15.5f, 8f); line(c, w, u, 8.5f, 12f, 15.5f, 12f); line(c, w, u, 8.5f, 16f, 13f, 16f)
            }
            "fees" -> {
                val p = Path().apply { moveTo(3f * u, 9f * u); lineTo(12f * u, 3f * u); lineTo(21f * u, 9f * u); close() }
                drawPath(p, c, style = st)
                line(c, w, u, 6f, 11f, 6f, 17f); line(c, w, u, 12f, 11f, 12f, 17f); line(c, w, u, 18f, 11f, 18f, 17f); line(c, w, u, 3f, 20.5f, 21f, 20.5f)
            }
            "health" -> {
                drawRoundRect(c, Offset(3f * u, 6f * u), Size(18f * u, 14f * u), CornerRadius(2f * u), style = st)
                line(c, w, u, 12f, 9.5f, 12f, 16.5f); line(c, w, u, 8.5f, 13f, 15.5f, 13f); line(c, w, u, 9f, 6f, 9f, 3.5f); line(c, w, u, 15f, 6f, 15f, 3.5f)
            }
            "game" -> {
                drawRoundRect(c, Offset(2.5f * u, 7f * u), Size(19f * u, 11f * u), CornerRadius(5f * u), style = st)
                line(c, w, u, 7f, 10f, 7f, 15f); line(c, w, u, 4.5f, 12.5f, 9.5f, 12.5f)
                drawCircle(c, 1f * u, Offset(15.5f * u, 11f * u)); drawCircle(c, 1f * u, Offset(18f * u, 14f * u))
            }
            "gift" -> {
                drawRoundRect(c, Offset(4f * u, 10f * u), Size(16f * u, 10f * u), CornerRadius(1.5f * u), style = st)
                drawRoundRect(c, Offset(3f * u, 6.5f * u), Size(18f * u, 3.5f * u), CornerRadius(1f * u), style = st)
                line(c, w, u, 12f, 6.5f, 12f, 20f)
                drawArc(c, 90f, 270f, false, Offset(7f * u, 2.5f * u), Size(5f * u, 4f * u), style = st)
                drawArc(c, 180f, 270f, false, Offset(12f * u, 2.5f * u), Size(5f * u, 4f * u), style = st)
            }
            "phone" -> {
                drawRoundRect(c, Offset(7f * u, 2.5f * u), Size(10f * u, 19f * u), CornerRadius(2.5f * u), style = st)
                line(c, w, u, 10.5f, 18.5f, 13.5f, 18.5f)
            }
            "plane" -> {
                val p = Path().apply { moveTo(21f * u, 3f * u); lineTo(3f * u, 10.5f * u); lineTo(10f * u, 13.5f * u); lineTo(13f * u, 20.5f * u); close() }
                drawPath(p, c, style = st); line(c, w, u, 10f, 13.5f, 21f, 3f)
            }
            "star" -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 9.5f else 4.2f
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val x = (12f + r * Math.cos(a).toFloat()) * u
                    val y = (12.5f + r * Math.sin(a).toFloat()) * u
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close(); drawPath(p, c, style = st)
            }
            // 1.24.0: a paper label with a punched hole, the drawer's mark for the tags screen.
            "tag" -> {
                val p = Path().apply { moveTo(4f * u, 12f * u); lineTo(12f * u, 4f * u); lineTo(20f * u, 4f * u); lineTo(20f * u, 12f * u); lineTo(12f * u, 20f * u); close() }
                drawPath(p, c, style = st)
                drawCircle(c, 1.3f * u, Offset(16.5f * u, 7.5f * u), style = st)
            }
            "laptop" -> {
                drawRoundRect(c, Offset(5f * u, 5f * u), Size(14f * u, 10f * u), CornerRadius(1.5f * u), style = st)
                line(c, w, u, 2.5f, 19f, 21.5f, 19f)
            }
            "paw" -> {
                drawCircle(c, 2f * u, Offset(6.5f * u, 10f * u), style = st); drawCircle(c, 2f * u, Offset(17.5f * u, 10f * u), style = st)
                drawCircle(c, 2f * u, Offset(10f * u, 5.5f * u), style = st); drawCircle(c, 2f * u, Offset(14f * u, 5.5f * u), style = st)
                drawArc(c, 180f, 180f, false, Offset(6.5f * u, 11.5f * u), Size(11f * u, 9f * u), style = st); line(c, w, u, 6.5f, 16f, 17.5f, 16f)
            }
            "tool" -> {
                line(c, w, u, 5f, 19f, 14f, 10f)
                drawCircle(c, 4.5f * u, Offset(16f * u, 8f * u), style = st)
                line(c, w, u, 4f, 20f, 6.5f, 20f)
            }
            "heart" -> {
                val p = Path().apply {
                    moveTo(12f * u, 20f * u)
                    cubicTo(2f * u, 13f * u, 4f * u, 4f * u, 9f * u, 5.5f * u)
                    cubicTo(10.5f * u, 6f * u, 11.5f * u, 7f * u, 12f * u, 8f * u)
                    cubicTo(12.5f * u, 7f * u, 13.5f * u, 6f * u, 15f * u, 5.5f * u)
                    cubicTo(20f * u, 4f * u, 22f * u, 13f * u, 12f * u, 20f * u)
                }
                drawPath(p, c, style = st)
            }
            "gym" -> {
                line(c, w * 1.2f, u, 8f, 12f, 16f, 12f); line(c, w * 1.6f, u, 6f, 8f, 6f, 16f); line(c, w * 1.6f, u, 18f, 8f, 18f, 16f)
                line(c, w, u, 3f, 10f, 3f, 14f); line(c, w, u, 21f, 10f, 21f, 14f)
            }
            "coffee" -> {
                drawRoundRect(c, Offset(4f * u, 8f * u), Size(12f * u, 11f * u), CornerRadius(2.5f * u), style = st)
                drawArc(c, -90f, 180f, false, Offset(13f * u, 10f * u), Size(6f * u, 5f * u), style = st)
                line(c, w, u, 8f, 3.5f, 8f, 5.5f); line(c, w, u, 12f, 3.5f, 12f, 5.5f)
            }
            "baby" -> {
                drawCircle(c, 5f * u, Offset(12f * u, 9f * u), style = st)
                drawArc(c, 20f, 140f, false, Offset(9f * u, 8f * u), Size(6f * u, 5f * u), style = st)
                line(c, w, u, 5f, 21f, 19f, 21f); line(c, w, u, 7.5f, 16f, 5f, 21f); line(c, w, u, 16.5f, 16f, 19f, 21f)
            }
            "chart" -> {
                drawRoundRect(c, Offset(4f * u, 12f * u), Size(4f * u, 8f * u), CornerRadius(1f * u), style = st)
                drawRoundRect(c, Offset(10f * u, 6f * u), Size(4f * u, 14f * u), CornerRadius(1f * u), style = st)
                drawRoundRect(c, Offset(16f * u, 9f * u), Size(4f * u, 11f * u), CornerRadius(1f * u), style = st)
            }
            "flag" -> {
                line(c, w, u, 6f, 3f, 6f, 21f)
                val fl = Path().apply { moveTo(6f * u, 4f * u); lineTo(19f * u, 4f * u); lineTo(15f * u, 9f * u); lineTo(19f * u, 14f * u); lineTo(6f * u, 14f * u) }
                drawPath(fl, c, style = st)
            }
            "wallet" -> {
                drawRoundRect(c, Offset(3f * u, 6f * u), Size(18f * u, 14f * u), CornerRadius(2f * u), style = st)
                line(c, w, u, 3f, 10f, 21f, 10f); drawCircle(c, 1.4f * u, Offset(16.5f * u, 15f * u))
            }
            "edu" -> {
                val p = Path().apply { moveTo(2f * u, 9f * u); lineTo(12f * u, 4f * u); lineTo(22f * u, 9f * u); lineTo(12f * u, 14f * u); close() }
                drawPath(p, c, style = st)
                val q = Path().apply { moveTo(6f * u, 11.5f * u); lineTo(6f * u, 16f * u); lineTo(12f * u, 19f * u); lineTo(18f * u, 16f * u); lineTo(18f * u, 11.5f * u) }
                drawPath(q, c, style = st)
            }
            "money" -> {
                drawRoundRect(c, Offset(2.5f * u, 6f * u), Size(19f * u, 12f * u), CornerRadius(1.5f * u), style = st)
                drawCircle(c, 2.8f * u, Offset(12f * u, 12f * u), style = st)
            }
            "transfer" -> {
                line(c, w, u, 4f, 8f, 20f, 8f); line(c, w, u, 16f, 4f, 20f, 8f); line(c, w, u, 16f, 12f, 20f, 8f)
                line(c, w, u, 20f, 16f, 4f, 16f); line(c, w, u, 8f, 12f, 4f, 16f); line(c, w, u, 8f, 20f, 4f, 16f)
            }
            else -> {
                val vec = IconLib.path(key)
                if (vec != null) withTransform({ scale(u, u, Offset.Zero) }) { drawPath(vec, c) }
                else { drawCircle(c, 1.6f * u, Offset(5f * u, 12f * u)); drawCircle(c, 1.6f * u, Offset(12f * u, 12f * u)); drawCircle(c, 1.6f * u, Offset(19f * u, 12f * u)) }
            }
        }
    }
}

@Composable
internal fun CheckIcon() = Glyph { u, c, w -> line(c, w * 1.2f, u, 4f, 12.5f, 9.5f, 18f); line(c, w * 1.2f, u, 9.5f, 18f, 20f, 6.5f) }

@Composable
private fun CloseIcon() = Glyph { u, c, w -> line(c, w * 1.2f, u, 5f, 5f, 19f, 19f); line(c, w * 1.2f, u, 19f, 5f, 5f, 19f) }

@Composable
internal fun ChevronIcon(down: Boolean) = Glyph(20.dp, D.OnVariant) { u, c, w ->
    if (down) { line(c, w, u, 6f, 9f, 12f, 15f); line(c, w, u, 12f, 15f, 18f, 9f) }
    else { line(c, w, u, 15f, 5f, 8f, 12f); line(c, w, u, 8f, 12f, 15f, 19f) }
}

@Composable
private fun SwapIcon() = Glyph(22.dp, D.OnVariant) { u, c, w ->
    line(c, w, u, 8f, 4f, 8f, 19f); line(c, w, u, 4.5f, 15.5f, 8f, 19f); line(c, w, u, 11.5f, 15.5f, 8f, 19f)
    line(c, w, u, 16f, 20f, 16f, 5f); line(c, w, u, 12.5f, 8.5f, 16f, 5f); line(c, w, u, 19.5f, 8.5f, 16f, 5f)
}

@Composable
private fun BackspaceIcon() = Glyph(24.dp, D.OnSurface) { u, c, w ->
    val p = Path().apply { moveTo(9f * u, 5f * u); lineTo(21f * u, 5f * u); lineTo(21f * u, 19f * u); lineTo(9f * u, 19f * u); lineTo(3f * u, 12f * u); close() }
    drawPath(p, c, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    line(c, w, u, 11.5f, 9.5f, 16.5f, 14.5f); line(c, w, u, 16.5f, 9.5f, 11.5f, 14.5f)
}

@Composable
internal fun CalendarIcon(color: Color = D.OnVariant) = Glyph(18.dp, color) { u, c, w ->
    drawRoundRect(c, Offset(3.5f * u, 5f * u), Size(17f * u, 15f * u), CornerRadius(1.5f * u), style = Stroke(width = w))
    line(c, w, u, 3.5f, 10f, 20.5f, 10f); line(c, w, u, 8f, 3f, 8f, 7f); line(c, w, u, 16f, 3f, 16f, 7f)
}

/** 1.20: the clock beside a due time, drawn like the calendar so the two sit together in one row. */
@Composable
internal fun ClockIcon(color: Color = D.OnVariant) = Glyph(18.dp, color) { u, c, w ->
    drawCircle(c, 8.6f * u, Offset(12f * u, 12f * u), style = Stroke(width = w))
    line(c, w, u, 12f, 7.2f, 12f, 12.2f); line(c, w, u, 12f, 12.2f, 15.4f, 14f)
}

@Composable
internal fun TrashGlyph() = Glyph(22.dp, D.Red) { u, c, w ->
    line(c, w, u, 4f, 7f, 20f, 7f); line(c, w, u, 9f, 7f, 9f, 4f); line(c, w, u, 15f, 7f, 15f, 4f); line(c, w, u, 9f, 4f, 15f, 4f)
    drawRoundRect(c, Offset(6f * u, 7f * u), Size(12f * u, 13.5f * u), CornerRadius(1.5f * u), style = Stroke(width = w))
}

@Composable
internal fun SearchIcon() = Glyph(22.dp, D.OnSurface) { u, c, w ->
    drawCircle(c, 6f * u, Offset(10.5f * u, 10.5f * u), style = Stroke(width = w)); line(c, w, u, 15f, 15f, 20f, 20f)
}

@Composable
internal fun IconBox(onClick: () -> Unit, tag: String = "", content: @Composable () -> Unit) {
    Box((if (tag.isEmpty()) Modifier else Modifier.testTag(tag)).size(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

// ---------- colours: accounts and categories ----------

private val AccPalette = listOf(Color(0xFF4D6540), Color(0xFF8B6508), Color(0xFF2F5D62), Color(0xFF3E5C7A), Color(0xFF9A5A3A), Color(0xFF3F5A34))

/** The colours an account card can be given (1.15.0). White text sits on all of them, in light and in dark. */
internal val AccountColors = listOf(
    Color(0xFF4D6540), Color(0xFF8B6508), Color(0xFF2F5D62), Color(0xFF3E5C7A), Color(0xFF9A5A3A),
    Color(0xFF6B4E7A), Color(0xFF9A3F3F), Color(0xFF8A4A5E), Color(0xFF4F5560), Color(0xFF3A3F73),
)

/** A picked colour wins. An account that never had one keeps the colour its place in the list gave it, so old accounts look as before. */
internal fun accColor(data: LedgerData, id: String): Color {
    val i = data.accounts.indexOfFirst { it.id == id }.coerceAtLeast(0)
    val picked = data.accounts.getOrNull(i)?.col ?: -1
    return if (picked in AccountColors.indices) AccountColors[picked] else AccPalette[i % AccPalette.size]
}

internal fun catColor(icon: String): Color = when (icon) {
    "food" -> Color(0xFFA0442E)
    "shop" -> Color(0xFF8B6508)
    "home" -> Color(0xFF4D6540)
    "transport" -> Color(0xFF6B4E7A)
    "car" -> Color(0xFF2F5D62)
    "fun" -> Color(0xFF9A5A3A)
    "net" -> Color(0xFF3E5C7A)
    "bills" -> Color(0xFF7A6A50)
    "fees" -> Color(0xFF5A5148)
    "health" -> Color(0xFF9A3F3F)
    "edu" -> Color(0xFF2F5D62)
    "game" -> Color(0xFF6B4E7A)
    "gift" -> Color(0xFFB5594C)
    "phone" -> Color(0xFF3E5C7A)
    "plane" -> Color(0xFF2F5D62)
    "star" -> Color(0xFF8B6508)
    "laptop" -> Color(0xFF5A5148)
    "paw" -> Color(0xFF9A5A3A)
    "tool" -> Color(0xFF7A6A50)
    "heart" -> Color(0xFFA0442E)
    "gym" -> Color(0xFF3F5A34)
    "coffee" -> Color(0xFF6E4B34)
    "baby" -> Color(0xFFC08A2E)
    "chart" -> Color(0xFF8B6508)
    "flag" -> Color(0xFFE0735F)
    "wallet" -> Color(0xFF4D6540)
    "money" -> Color(0xFF4D6540)
    "transfer" -> Color(0xFF1A1713)
    else -> IconLib.groupColor(icon) ?: Color(0xFF7D766E)
}

/** The icons the user can pick for a goal, an account or their own category. */
internal val PickIcons = listOf(
    "star" to "نجمة", "car" to "سيارة", "plane" to "سفر", "home" to "بيت", "phone" to "موبايل", "laptop" to "كمبيوتر",
    "game" to "ألعاب", "gift" to "هدية", "health" to "صحة", "heart" to "قلب", "edu" to "تعليم", "money" to "ادخار",
    "wallet" to "محفظة", "fees" to "بنك", "shop" to "تسوق", "food" to "أكل", "coffee" to "قهوة", "transport" to "مواصلات",
    "fun" to "ترفيه", "gym" to "رياضة", "paw" to "حيوان", "baby" to "أطفال", "tool" to "صيانة", "flag" to "هدف",
)

/** A grid of round icons to choose from. [selected] gets the thick ring. */
@Composable
private fun IconPicker(selected: String, expandable: Boolean = true, onPick: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(Modifier.fillMaxWidth().testTag("icon-picker"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PickIcons.forEach { (k, _) ->
                val on = k == selected
                Box(Modifier.testTag("icon-" + k).size(48.dp).clip(CircleShape).background(catColor(k)).border(if (on) 4.dp else 2.dp, D.Edge, CircleShape).clickable { onPick(k) }, contentAlignment = Alignment.Center) { CatIcon(k, Color.White, 24.dp) }
            }
        }
        if (expandable) {
            SmallChip(if (more) "إخفاء الأيقونات" else "كل الأيقونات (" + IconLib.all.size + ")", more) { more = !more }
            if (more) MoreIcons(selected, onPick)
        }
    }
}

/** The colours an account card can take. The chosen one gets the thick ring and a tick. */
@Composable
private fun ColorPicker(selected: Color?, onPick: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().testTag("color-picker"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AccountColors.forEachIndexed { i, c ->
            val on = c == selected
            Box(Modifier.testTag("color-" + i).size(48.dp).clip(CircleShape).background(c).border(if (on) 4.dp else 2.dp, D.Edge, CircleShape).clickable { onPick(i) }, contentAlignment = Alignment.Center) {
                if (on) Glyph(24.dp, Color.White) { u, col, w -> line(col, w * 1.6f, u, 5f, 12.5f, 10f, 17.5f); line(col, w * 1.6f, u, 10f, 17.5f, 19f, 7f) }
            }
        }
    }
}

@Composable
internal fun RoundIcon(icon: String, size: Dp = 42.dp, tint: Color? = null) {
    Box(Modifier.size(size).clip(CircleShape).background(tint ?: catColor(icon)).border(2.dp, D.Edge, CircleShape), contentAlignment = Alignment.Center) { CatIcon(icon, Color.White, size * 0.52f) }
}

/** The round icon of a category by id: its icon and the colour the user picked (or the automatic one). */
@Composable
internal fun RoundCat(id: String, data: LedgerData, size: Dp = 42.dp) = RoundIcon(Cats.icon(id, data.cats), size, catTint(id, data.cats))

@Composable
private fun MenuIcon() = Glyph(26.dp, D.OnSurface) { u, c, w -> line(c, w * 1.3f, u, 4f, 7f, 20f, 7f); line(c, w * 1.3f, u, 4f, 12f, 20f, 12f); line(c, w * 1.3f, u, 4f, 17f, 20f, 17f) }

@Composable
internal fun PlusGlyph(color: Color = Color.White, size: Dp = 28.dp) = Glyph(size, color) { u, c, w -> line(c, w * 1.3f, u, 12f, 4f, 12f, 20f); line(c, w * 1.3f, u, 4f, 12f, 20f, 12f) }

/** "≈ $3,420" or "≈ -$20", always left to right. */
private fun approxUsd(cents: Long): String = "≈ " + (if (cents < 0) "-" else "") + UiText.amount(Math.abs(cents), Cur.USD)

// ---------- rows ----------

private fun amountText(t: Tx): String = when (t.kind) {
    TxKind.EXPENSE -> "-" + UiText.amount(t.a, t.c)
    TxKind.INCOME -> "+" + UiText.amount(t.a, t.c)
    TxKind.TRANSFER -> UiText.amount(t.a, t.c)
    TxKind.GOAL -> "-" + UiText.amount(t.a, t.c)
}

private fun amountColor(t: Tx): Color = when (t.kind) {
    TxKind.EXPENSE -> D.Red
    TxKind.INCOME -> D.Green
    TxKind.TRANSFER -> D.OnSurface
    TxKind.GOAL -> D.Red
}

@Composable
internal fun TxRow(t: Tx, data: LedgerData, today: LocalDate, highlight: String = "", labels: List<Tag> = emptyList(), onClassify: (() -> Unit)? = null, receipts: Boolean = false, onClick: () -> Unit) {
    val accName = data.accounts.firstOrNull { it.id == t.acc }?.name ?: "؟"
    val goal = if (t.kind == TxKind.GOAL) data.goals.firstOrNull { it.id == t.to } else null
    val isDebt = Finance.isDebt(t)
    val title = Finance.titleOf(t, data)
    val icon = if (isDebt) "money" else when (t.kind) { TxKind.TRANSFER -> "transfer"; TxKind.GOAL -> goal?.icon ?: "flag"; else -> Cats.icon(t.cat, data.cats) }
    val tint = if (isDebt || t.kind == TxKind.TRANSFER || t.kind == TxKind.GOAL) null else catTint(t.cat, data.cats)
    val where = if (t.kind == TxKind.TRANSFER) accName + " ← " + (data.accounts.firstOrNull { it.id == t.to }?.name ?: "؟") else accName
    val sub = where + " · " + Finance.dayText(t.d, today) + (if (t.tm.isNotEmpty()) " " + TimeFmt.show(t.tm) else "") + (if (t.n.isNotEmpty()) " · " + t.n else "")
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundIcon(icon, tint = tint)
        Column(Modifier.weight(1f)) {
            Highlighted(title, highlight, D.OnSurface, 16.sp, FontWeight.Bold)
            Highlighted(sub, highlight, D.OnVariant, 12.sp, FontWeight.Normal)
        }
        // 1.22.0: a movement saved with no category is classified from here, in one tap.
        if (onClassify != null && Finance.isUnclassified(t)) {
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).border(1.5.dp, D.Edge, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClassify).testTag("classify-" + t.id).padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) { Label("صنّف", D.OnSurface, 12.sp, FontWeight.Bold) }
        }
        LtrText(amountText(t), amountColor(t), 17.sp, FontWeight.Bold)
        // 1.25.0: on the movements screen, whether this movement has a receipt: the print itself, or the dashed gap.
        if (receipts) ReceiptMark(t.pics.isNotEmpty())
        // 1.24.0: the movement's tags, as small tabs at the far end of the row.
        labels.take(2).forEach { tg -> TagTab(tg, small = true) }
    }
}

/** Text with the searched words marked on a soft yellow, found on the plain text (same length, so the marks line up). */
@Composable
private fun Highlighted(text: String, q: String, color: Color, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight) {
    val words = Finance.norm(q).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) { Label(text, color, size, weight); return }
    val flat = String(CharArray(text.length) { Finance.normCh(text[it]) })
    val mark = BooleanArray(text.length)
    // Marks are found on the one-to-one normalised text, so أحمد is marked when you type احمد.
    for (w in words) { var i = flat.indexOf(w); while (i >= 0) { for (k in i until i + w.length) mark[k] = true; i = flat.indexOf(w, i + w.length) } }
    if (mark.none { it }) { Label(text, color, size, weight); return }
    val str = androidx.compose.ui.text.buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            var j = i
            while (j < text.length && mark[j] == mark[i]) j++
            if (mark[i]) pushStyle(androidx.compose.ui.text.SpanStyle(background = Theme.Highlight)) 
            append(text.substring(i, j))
            if (mark[i]) pop()
            i = j
        }
    }
    Text(str, color = color, fontFamily = Display, fontSize = size, fontWeight = weight, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}

// ---------- new home ----------

@Composable
internal fun FinanceHome(
    data: LedgerData, today: () -> LocalDate,
    onAccount: (String?) -> Unit, onTx: (String) -> Unit, onAllTx: () -> Unit, onDebts: () -> Unit,
    onAdd: (TxKind) -> Unit, onMenu: () -> Unit, onReports: () -> Unit, onStats: () -> Unit, onRate: () -> Unit,
    onBudgets: () -> Unit = {}, onGoals: () -> Unit = {}, onRecurring: () -> Unit = {}, onCategories: () -> Unit = {}, onTrail: () -> Unit = {},
    onLabels: () -> Unit = {},
    onReceipts: () -> Unit = {},
    banner: ReleaseInfo?, onUpdate: () -> Unit, onLater: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, initialSheet: Boolean = false, initialDrawer: Boolean = false,
) {
    var sc by remember { mutableStateOf(Cur.USD) }
    var sheet by remember { mutableStateOf(initialSheet) }
    var drawer by remember { mutableStateOf(initialDrawer) }
    val now = today()
    val monthKey = now.toString().substring(0, 7)
    val (income, expense) = Finance.monthTotals(data.txs, monthKey, sc)
    val monthCombined = Finance.monthCombined(data, monthKey)
    val recent = Finance.recent(data.txs + Finance.debtTxs(data), 4)
    val monthLabel = Finance.monthName(now)
    val usdBal = Finance.balanceOf(data, null, Cur.USD)
    val lbpBal = Finance.balanceOf(data, null, Cur.LBP)
    val combined = Finance.combined(data, null)
    BackHandler(enabled = drawer) { drawer = false }

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBox({ drawer = true }, tag = "menu-btn") { MenuIcon() }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("دفتر", color = D.OnSurface, fontFamily = Display, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                }
                IconBox(onMenu) { GearIcon() }
            }
            LazyColumn(
                Modifier.fillMaxSize().testTag("home-list"),
                contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (banner != null) item { UpdateBanner(banner, onUpdate, onLater) }
                backupWarning(lastBackupMs, backupRemind, data.entries.isNotEmpty() || data.txs.isNotEmpty(), today)?.let { text -> item { Label(text, D.Red, 12.sp) } }
                // total
                item {
                    Card(padding = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Label("إجمالي أموالي", D.OnSurface, 16.sp, FontWeight.Bold, Modifier.weight(1f))
                                Box(Modifier.hard(D.Surface, shadow = 0.dp, radius = 6.dp, thick = 1.5.dp).padding(horizontal = 8.dp, vertical = 2.dp)) { LtrText("USD / LBP", D.OnSurface, 11.sp, FontWeight.Bold) }
                            }
                            if (combined != null) {
                                LtrText(approxUsd(combined), D.Ink, 38.sp, FontWeight.ExtraBold, Modifier.testTag("total-combined"))
                                Row(Modifier.clickable(onClick = onRate).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Label("بسعر " + Ledger.group(data.rate) + " ل.ل للدولار", D.OnVariant, 13.sp)
                                    PencilGlyph()
                                }
                            } else {
                                Label(if (data.rate > 0L) "المجموع المحوَّل متوقف. شغّله من سعر الصرف." else "اضبط سعر الصرف إذا أردت مجموعاً واحداً بالدولار.", D.Green, 13.sp, FontWeight.SemiBold, Modifier.clickable(onClick = onRate).padding(vertical = 2.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f).hard(D.Surface, shadow = 0.dp, radius = 8.dp, thick = 1.5.dp).padding(10.dp)) {
                                    Label("الرصيد بالدولار", D.OnVariant, 12.sp)
                                    LtrText((if (usdBal < 0) "-" else "") + UiText.amount(Math.abs(usdBal), Cur.USD), D.Ink, 19.sp, FontWeight.ExtraBold)
                                }
                                Column(Modifier.weight(1f).hard(D.Surface, shadow = 0.dp, radius = 8.dp, thick = 1.5.dp).padding(10.dp)) {
                                    Label("الرصيد بالليرة", D.OnVariant, 12.sp)
                                    LtrText((if (lbpBal < 0) "-" else "") + UiText.amount(Math.abs(lbpBal), Cur.LBP), D.Ink, 19.sp, FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                // accounts
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label("حساباتي", D.OnSurface, 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            Label(UiText.count(data.accounts.size, "حساب واحد", "حسابات"), D.OnVariant, 12.sp)
                        }
                        val slots: List<Account?> = data.accounts + listOf<Account?>(null)
                        slots.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                pair.forEach { a ->
                                    if (a == null) AddAccountCard(Modifier.weight(1f).fillMaxHeight()) { onAccount(null) }
                                    else AccountCard(a, data, Modifier.weight(1f).fillMaxHeight()) { onAccount(a.id) }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                // expenses by category
                item { ExpenseDonut(data, monthKey, monthLabel) }
                // month summary
                item {
                    Card(padding = 16.dp) {
                        Column {
                            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Label("ملخص " + monthLabel, D.OnSurface, 15.sp, FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (monthCombined == null) CurToggle(sc) { sc = it }
                            }
                            Rule()
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp).defaultMinSize(minHeight = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Label("دخل", D.OnVariant, 13.sp)
                                    LtrText(if (monthCombined != null) "≈ +" + UiText.amount(monthCombined.first, Cur.USD) else "+" + UiText.amount(income, sc), D.Green, 21.sp, FontWeight.ExtraBold, Modifier.padding(top = 4.dp))
                                }
                                Box(Modifier.width(2.dp).height(44.dp).background(D.Edge))
                                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                    Label("مصروف", D.OnVariant, 13.sp)
                                    LtrText(if (monthCombined != null) "≈ -" + UiText.amount(monthCombined.second, Cur.USD) else "-" + UiText.amount(expense, sc), D.Red, 21.sp, FontWeight.ExtraBold, Modifier.padding(top = 4.dp))
                                }
                            }
                            if (monthCombined != null) Label("محسوب بسعر " + Ledger.group(data.rate) + " ل.ل للدولار", D.OnVariant, 11.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Label("آخر الحركات", D.OnSurface, 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            if (data.txs.isNotEmpty()) Label("عرض الكل", D.Green, 13.sp, FontWeight.Bold, Modifier.clickable(onClick = onAllTx).padding(vertical = 6.dp))
                        }
                        Box(Modifier.fillMaxWidth().hard(D.Low)) {
                            if (recent.isEmpty()) {
                                Label(if (data.accounts.isEmpty()) "أضف حساباً (نقداً، Whish، بنك) ثم سجّل أول مصروف." else "لا توجد حركات بعد. اضغط + لتسجيل أول مصروف.", D.OnVariant, 14.sp, modifier = Modifier.padding(16.dp))
                            } else {
                                Column {
                                    recent.forEachIndexed { i, t ->
                                        if (i > 0) Rule()
                                        TxRow(t, data, now) { onTx(t.id) }
                                    }
                                }
                            }
                        }
                    }
                }
                item { DebtsCard(data, now, onDebts) }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(start = 16.dp, end = 20.dp, bottom = 22.dp)) {
            Box(Modifier.testTag("add-record").size(60.dp).clip(CircleShape).background(D.Ink).clickable { sheet = true }, contentAlignment = Alignment.Center) { PlusGlyph(Theme.OnAccent, 30.dp) }
        }
        if (sheet) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { sheet = false })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
                Label("إضافة", D.OnVariant, 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp))
                SheetRow("مصروف", D.Red, "bills") { sheet = false; onAdd(TxKind.EXPENSE) }
                Rule()
                SheetRow("دخل", D.Green, "money") { sheet = false; onAdd(TxKind.INCOME) }
                Rule()
                SheetRow("تحويل بين الحسابات", D.OnSurface, "transfer") { sheet = false; onAdd(TxKind.TRANSFER) }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (drawer) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { drawer = false })
            Column(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(300.dp).background(D.Surface).statusBarsPadding().navigationBarsPadding().testTag("drawer")) {
                Row(Modifier.fillMaxWidth().background(D.Ink).padding(horizontal = 20.dp, vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("دفتر", color = Theme.OnAccent, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                        Label("حساباتي ومصاريفي وديوني", Theme.OnAccentSoft, 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                // The entries scroll under the fixed header: on a 720x1600 phone (360x800 dp) fourteen rows
                // run past the bottom, and a drawer that ends at «الوسوم» leaves the rest unreachable.
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 14.dp).testTag("drawer-items")) {
                    DrawerItem("الرئيسية", "home", on = true) { drawer = false }
                    DrawerItem("الحركات", "bills") { drawer = false; onAllTx() }
                    DrawerItem("الإيصالات", "bills") { drawer = false; onReceipts() }
                    DrawerItem("الميزانيات", "wallet") { drawer = false; onBudgets() }
                    DrawerItem("الأهداف", "flag") { drawer = false; onGoals() }
                    DrawerItem("المتكررة", "transfer") { drawer = false; onRecurring() }
                    DrawerItem("مسار الدخل", "wallet") { drawer = false; onTrail() }
                    DrawerItem("الديون", "money") { drawer = false; onDebts() }
                    DrawerItem("التقارير", "chart") { drawer = false; onReports() }
                    DrawerItem("الإحصائيات", "chart") { drawer = false; onStats() }
                    DrawerItem("الفئات", "star") { drawer = false; onCategories() }
                    DrawerItem("الوسوم", "tag") { drawer = false; onLabels() }
                    DrawerItem("سعر الصرف", "transfer") { drawer = false; onRate() }
                    DrawerItem("الإعدادات", "fees") { drawer = false; onMenu() }
                }
            }
        }
    }
}

@Composable
private fun DrawerItem(text: String, icon: String, on: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).then(if (on) Modifier.hard(Palette.GreenSoft, shadow = 0.dp, radius = 14.dp, thick = 2.dp) else Modifier.clip(RoundedCornerShape(14.dp)))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RoundIcon(icon, 36.dp)
        Label(text, D.OnSurface, 17.sp, if (on) FontWeight.ExtraBold else FontWeight.SemiBold)
    }
}

@Composable
private fun PencilGlyph() = Glyph(16.dp, D.OnVariant) { u, c, w ->
    line(c, w, u, 4f, 20f, 8f, 19f); line(c, w, u, 8f, 19f, 19f, 8f); line(c, w, u, 19f, 8f, 16f, 5f); line(c, w, u, 16f, 5f, 5f, 16f); line(c, w, u, 5f, 16f, 4f, 20f)
}

@Composable
private fun ExpenseDonut(data: LedgerData, monthKey: String, monthLabel: String) {
    val rows = Finance.expenseByCategory(data, monthKey)
    if (rows.isEmpty()) return
    val total = rows.sumOf { it.second }
    val shown = rows.take(4)
    val rest = rows.drop(4).sumOf { it.second }
    val parts = shown.map { (id, v) -> Triple(if (id.isEmpty()) "بدون فئة" else Cats.name(id, data.cats), v, catColor(Cats.icon(id, data.cats))) } +
        (if (rest > 0) listOf(Triple("غيرها", rest, Color(0xFF7D766E))) else emptyList())
    Card(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("هيكل المصاريف", D.OnSurface, 16.sp, FontWeight.Bold, Modifier.weight(1f))
                Label(monthLabel, D.OnVariant, 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(120.dp).testTag("donut"), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 24.dp.toPx()
                        val inset = stroke / 2f
                        var start = -90f
                        parts.forEach { (_, v, col) ->
                            val sweep = 360f * v / total
                            drawArc(col, start, sweep, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                            drawArc(D.Edge, start, 1.6f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                            start += sweep
                        }
                        drawCircle(D.Edge, size.width / 2f - 0.5.dp.toPx(), style = Stroke(2.dp.toPx()))
                        drawCircle(D.Edge, size.width / 2f - stroke, style = Stroke(2.dp.toPx()))
                    }
                    LtrText(UiText.amount(total, Cur.USD), D.Ink, 15.sp, FontWeight.ExtraBold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    parts.forEach { (name, v, col) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(col).border(1.5.dp, D.Edge, RoundedCornerShape(3.dp)))
                            Label(name, D.OnSurface, 14.sp, FontWeight.SemiBold, Modifier.weight(1f))
                            LtrText((if (v * 100 / total == 0L) "<1" else (v * 100 / total).toString()) + "%", D.OnVariant, 13.sp, FontWeight.Bold)
                        }
                    }
                }
            }
            Label(if (data.rate > 0L && data.showTotal) "بالدولار، الليرة محوّلة بسعر " + Ledger.group(data.rate) else "بالدولار فقط", D.OnVariant, 11.sp)
        }
    }
}

@Composable
private fun SheetRow(text: String, color: Color, icon: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIcon(icon, 40.dp)
        Label(text, color, 18.sp, FontWeight.Bold)
    }
}

@Composable
private fun AccountCard(a: Account, data: LedgerData, modifier: Modifier, onClick: () -> Unit) {
    val usd = Finance.balance(data, a.id, Cur.USD)
    val lbp = Finance.balance(data, a.id, Cur.LBP)
    val hasBoth = usd != 0L && lbp != 0L
    Column(
        modifier.testTag("acc-" + a.name).heightIn(min = 104.dp).hard(accColor(data, a.id)).clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(a.name, Color.White, 16.sp, FontWeight.ExtraBold, Modifier.weight(1f))
            CatIcon(a.ic.ifEmpty { if (a.name.contains("بنك") || a.name.contains("bank", true)) "fees" else "money" }, Color.White, 20.dp)
        }
        Column {
            val big = if (usd != 0L || lbp == 0L) Cur.USD to usd else Cur.LBP to lbp
            LtrText((if (big.second < 0) "-" else "") + UiText.amount(Math.abs(big.second), big.first), Color.White, 22.sp, FontWeight.ExtraBold)
            if (hasBoth) LtrText((if (lbp < 0) "-" else "") + UiText.amount(Math.abs(lbp), Cur.LBP), Color(0xFFEFE5D7), 13.sp, FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AddAccountCard(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 104.dp).clip(D.Cell).clickable(onClick = onClick).drawBehind {
            drawRoundRect(D.Edge, cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlusGlyph(D.Ink, 26.dp)
            Label("حساب", D.Ink, 15.sp, FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun DebtsCard(data: LedgerData, now: LocalDate, onClick: () -> Unit) {
    val tot = Cur.entries.associateWith { Ledger.totals(data.entries, it) }
    val netCurs = Cur.entries.filter { tot.getValue(it).owed > 0 || tot.getValue(it).owe > 0 }
    val due = Ledger.nextDue(data.people, data.entries)
    Column(Modifier.testTag("debts-card").fillMaxWidth().hard(D.Low).clickable(onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("الديون", D.OnSurface, 18.sp, FontWeight.ExtraBold, Modifier.weight(1f))
            ChevronIcon(down = false)
        }
        if (netCurs.isEmpty()) {
            Label("لا توجد ديون مفتوحة", D.OnVariant, 14.sp)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DebtBlock("لي عند الناس", Cur.entries.map { UiText.amount(tot.getValue(it).owed, it) }, D.GreenFill, Modifier.weight(1f))
                DebtBlock("عليّ للناس", Cur.entries.map { UiText.amount(tot.getValue(it).owe, it) }, Color(0xFF9E3B2B), Modifier.weight(1f))
            }
            Rule()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Label("الصافي:", D.OnSurface, 14.sp, FontWeight.Bold)
                LtrText(netCurs.joinToString(" · ") { signedAmount(tot.getValue(it).net, it) }, if (netCurs.sumOf { tot.getValue(it).net.coerceIn(-1, 1) } >= 0) D.Green else D.Red, 14.sp, FontWeight.ExtraBold)
            }
        }
        if (due != null) {
            val days = (LocalDate.parse(due.date).toEpochDay() - now.toEpochDay()).toInt()
            val who = data.people.firstOrNull { it.id == due.pid }?.name ?: ""
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(D.Surface).border(1.5.dp, D.Edge, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label("أقرب استحقاق: " + who + " " + dueText(days) + (if (due.tm.isNotEmpty()) " · " + TimeFmt.show(due.tm) else ""), if (days < 0) D.Red else D.OnSurface, 13.sp, FontWeight.SemiBold, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DebtBlock(title: String, lines: List<String>, fill: Color, modifier: Modifier) {
    Column(modifier.hard(fill, shadow = 2.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(title, Color(0xFFEFE5D7), 12.sp, FontWeight.SemiBold)
        lines.forEachIndexed { i, t -> LtrText(t, Color.White, if (i == 0) 20.sp else 13.sp, if (i == 0) FontWeight.ExtraBold else FontWeight.Bold) }
    }
}

// ---------- all movements ----------

@Composable
internal fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBox(onBack) { ArrowIcon() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(title, color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { trailing() }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
}

@Composable
private fun FilterIcon() = Glyph(22.dp, D.OnSurface) { u, c, w ->
    line(c, w, u, 4f, 7f, 20f, 7f); line(c, w, u, 4f, 17f, 20f, 17f)
    drawCircle(Theme.Raised, 2.6f * u, Offset(15f * u, 7f * u)); drawCircle(c, 2.6f * u, Offset(15f * u, 7f * u), style = Stroke(width = w))
    drawCircle(Theme.Raised, 2.6f * u, Offset(9f * u, 17f * u)); drawCircle(c, 2.6f * u, Offset(9f * u, 17f * u), style = Stroke(width = w))
}

@Composable
private fun BigSearchIcon() = Glyph(52.dp, D.OnSurface) { u, c, w ->
    drawCircle(c, 6.5f * u, Offset(10.5f * u, 10.5f * u), style = Stroke(width = w)); line(c, w, u, 15.5f, 15.5f, 20f, 20f)
}

/** A removable chip for an active filter. */
@Composable
private fun ActiveChip(text: String, tag: String, onRemove: () -> Unit) {
    Row(
        Modifier.testTag(tag).hard(D.Ink, shadow = 0.dp, radius = 18.dp, thick = 1.5.dp).clickable(onClick = onRemove).padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(14.dp)) { Glyph(14.dp, Theme.OnAccent) { u, c, w -> line(c, w * 1.4f, u, 5f, 5f, 19f, 19f); line(c, w * 1.4f, u, 19f, 5f, 5f, 19f) } }
        Label(text, Theme.OnAccent, 13.sp, FontWeight.Bold)
    }
}

@Composable
internal fun TxListScreen(
    data: LedgerData, today: () -> LocalDate, onBack: () -> Unit, onTx: (String) -> Unit,
    initialFilter: TxFilter = TxFilter(), initialSheet: Boolean = false,
    onChange: (LedgerData) -> Unit = {}, newId: () -> String = { "x" + System.currentTimeMillis().toString(36) },
    onLabels: () -> Unit = {},
) {
    var f by remember { mutableStateOf(initialFilter) }
    var sheet by remember { mutableStateOf(initialSheet) }
    var groupByTag by remember { mutableStateOf(false) }
    var noReceipt by remember { mutableStateOf(false) }
    var classify by remember { mutableStateOf<Tx?>(null) }
    // 1.26.0: the list's own state, so the voice pill knows which way it is being read.
    val voiceList = androidx.compose.foundation.lazy.rememberLazyListState()
    val now = today()
    val all = Finance.newestFirst(data.txs + Finance.debtTxs(data))
    val missingCount = all.count { it.pics.isEmpty() }
    val list = all.filter { Finance.matches(it, data, f) }.filter { !noReceipt || it.pics.isEmpty() }
    BackHandler(enabled = sheet) { sheet = false }
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("الحركات", onBack)
            // 1.24.0: the tags sit on the edge of the list as paper tabs, one tap to filter, and the strip stays put while the movements scroll.
            if (data.labels.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 19.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.height(30.dp).clip(RoundedCornerShape(8.dp)).background(if (f.label.isEmpty()) D.Ink else Theme.Raised)
                                .border(1.5.dp, if (f.label.isEmpty()) D.Edge else D.Outline, RoundedCornerShape(8.dp))
                                .clickable { f = f.copy(label = "") }.testTag("tag-tab-all").padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Label("الكل", if (f.label.isEmpty()) Theme.OnAccent else D.OnSurface, 12.sp, FontWeight.Bold) }
                        Tags.byUse(data).forEach { t ->
                            TagTab(t, on = f.label == t.id, onClick = { f = f.copy(label = if (f.label == t.id) "" else t.id) })
                        }
                        AddTagTab(false, onClick = onLabels)
                    }
                    Box(Modifier.clickable { groupByTag = !groupByTag }.testTag("tx-group").padding(vertical = 6.dp)) {
                        Label(if (groupByTag) "تجميع: وسم" else "تجميع: أسبوع", D.OnVariant, 11.sp, FontWeight.Bold)
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            }
            if (all.isEmpty()) {
                Label("لا توجد حركات بعد.", D.OnVariant, 15.sp, modifier = Modifier.padding(16.dp))
            } else {
                // 1.26.0: the bottom padding leaves the voice pill room, so it never covers the last movement.
                LazyColumn(Modifier.fillMaxSize(), state = voiceList, contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 14.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.weight(1f).height(48.dp).hard(Theme.Raised, shadow = 2.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SearchIcon()
                                TextBox(f.q, { f = f.copy(q = it.take(60)) }, "ابحث بالملاحظة أو الشخص أو الفئة", Modifier.weight(1f).testTag("search-field"), size = 15)
                                if (f.q.isNotEmpty()) Box(Modifier.testTag("clear-search").size(28.dp).clip(CircleShape).clickable { f = f.copy(q = "") }, contentAlignment = Alignment.Center) {
                                    Glyph(14.dp, D.OnVariant) { u, c, w -> line(c, w * 1.4f, u, 5f, 5f, 19f, 19f); line(c, w * 1.4f, u, 19f, 5f, 5f, 19f) }
                                }
                            }
                            Box(Modifier.testTag("open-filter").size(48.dp).hard(if (f.count > 0) D.Container else Theme.Raised, shadow = 2.dp).clickable { sheet = true }, contentAlignment = Alignment.Center) {
                                FilterIcon()
                                if (f.count > 0) Box(Modifier.align(Alignment.TopStart).padding(2.dp).size(18.dp).clip(CircleShape).background(D.RedFill), contentAlignment = Alignment.Center) { Label(f.count.toString(), Color.White, 11.sp, FontWeight.ExtraBold) }
                            }
                        }
                    }
                    // 1.25.0: the two chips from the approved design: everything, or only the movements still missing a receipt.
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Chip("الكل", !noReceipt) { noReceipt = false }
                            Chip("بلا إيصال · " + missingCount, noReceipt) { noReceipt = true }
                        }
                    }
                    if (f.count > 0) item {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (f.type.isNotEmpty()) ActiveChip(typeName(f.type), "chip-type") { f = f.copy(type = "") }
                            f.cur?.let { c -> ActiveChip(if (c == Cur.USD) "$" else "ل.ل", "chip-cur") { f = f.copy(cur = null, min = 0L, max = 0L) } }
                            data.accounts.filter { it.id in f.accs }.forEach { a -> ActiveChip(a.name, "chip-acc") { f = f.copy(accs = f.accs - a.id) } }
                            catGroups(data).filter { it.id in f.cats }.forEach { g -> ActiveChip(catLabel(g), "chip-cat") { f = f.copy(cats = f.cats - g.id) } }
                            if (f.from.isNotEmpty() || f.to.isNotEmpty()) ActiveChip(rangeText(f.from, f.to), "chip-date") { f = f.copy(from = "", to = "") }
                            if (f.cur != null && (f.min > 0 || f.max > 0)) ActiveChip(amountRangeText(f), "chip-amount") { f = f.copy(min = 0L, max = 0L) }
                            if (f.label.isNotEmpty()) Tags.byId(data, f.label)?.let { t -> ActiveChip(t.name, "chip-label") { f = f.copy(label = "") } }
                            Label("مسح الكل", D.Red, 13.sp, FontWeight.Bold, Modifier.testTag("clear-all").clickable { f = TxFilter(q = f.q) }.padding(8.dp))
                        }
                    }
                    if (f.active) item {
                        val (usdIn, usdOut) = Finance.resultTotals(list, Cur.USD)
                        val (lbpIn, lbpOut) = Finance.resultTotals(list, Cur.LBP)
                        val cs = if (f.cur != null) listOf(f.cur!!) else Cur.entries.toList()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f).hard(D.GreenFill, shadow = 2.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Label("الدخل", Color(0xFFD9E8CC), 12.sp, FontWeight.SemiBold)
                                    cs.forEachIndexed { i, c -> LtrText("+" + UiText.amount(if (c == Cur.USD) usdIn else lbpIn, c), Color.White, if (i == 0) 20.sp else 13.sp, FontWeight.ExtraBold) }
                                }
                                Column(Modifier.weight(1f).hard(D.RedFill, shadow = 2.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Label("المصروف", Color(0xFFF2C9BE), 12.sp, FontWeight.SemiBold)
                                    cs.forEachIndexed { i, c -> LtrText("-" + UiText.amount(if (c == Cur.USD) usdOut else lbpOut, c), Color.White, if (i == 0) 20.sp else 13.sp, FontWeight.ExtraBold) }
                                }
                            }
                            Label(list.size.toString() + " حركة", D.OnVariant, 12.sp, FontWeight.SemiBold, Modifier.testTag("result-count"))
                        }
                    }
                    if (list.isEmpty()) item {
                        Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(84.dp).hard(Theme.Raised, shadow = 3.dp), contentAlignment = Alignment.Center) { BigSearchIcon() }
                            Label("لا توجد حركات مطابقة", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                            Text("جرّب كلمة أخرى أو امسح الفلاتر.", color = D.OnVariant, fontFamily = Display, fontSize = 13.sp)
                            Box(Modifier.testTag("clear-filters").hard(D.GreenFill, shadow = 2.dp).clickable { f = TxFilter() }.padding(horizontal = 22.dp, vertical = 11.dp)) { Label("مسح الفلاتر", Color.White, 15.sp, FontWeight.ExtraBold) }
                        }
                    } else if (groupByTag) {
                        // Grouped by tag: one section per tag that has movements, then the movements that carry none.
                        val byTag = list.groupBy { t -> t.labels.firstOrNull { Tags.byId(data, it) != null } ?: "" }
                        val order = Tags.byUse(data).map { it.id }.filter { byTag.containsKey(it) } + listOf("")
                        order.forEach { id ->
                            val rows = byTag[id] ?: return@forEach
                            if (rows.isEmpty()) return@forEach
                            item(key = "th" + id) {
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val tg = Tags.byId(data, id)
                                    if (tg == null) Label("بدون وسم", D.OnSurface, 14.sp, FontWeight.ExtraBold, Modifier.weight(1f)) else { TagTab(tg, small = true); Spacer(Modifier.weight(1f)) }
                                    Label(UiText.count(rows.size, "حركة واحدة", "حركات"), D.OnVariant, 12.sp, FontWeight.SemiBold)
                                }
                            }
                            item(key = "tg" + id) {
                                Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 2.dp)) {
                                    Column {
                                        rows.forEachIndexed { i, t ->
                                            if (i > 0) Rule()
                                            TxRow(t, data, now, highlight = f.q, labels = Tags.of(data, t.labels), onClassify = if (Finance.isUnclassified(t)) ({ classify = t }) else null, receipts = true) { onTx(t.id) }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        var lastDay = ""
                        var lastWeek = ""
                        val groups = list.groupBy { it.d }
                        groups.forEach { (day, rows) ->
                            if (Ledger.validDate(day)) {
                                val ws = Stats.weekStart(LocalDate.parse(day)).toString()
                                if (ws != lastWeek) {
                                    lastWeek = ws
                                    val wStart = LocalDate.parse(ws)
                                    val wEnd = wStart.plusDays(6)
                                    val weekTxs = list.filter { Ledger.validDate(it.d) && LocalDate.parse(it.d).let { d -> !d.isBefore(wStart) && !d.isAfter(wEnd) } }
                                    item(key = "w" + ws) {
                                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Label(Stats.weekLabel(wStart, now), D.OnSurface, 14.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                                            Cur.entries.forEach { c ->
                                                val (wIn, wOut) = Stats.flowOf(weekTxs, c)
                                                if (wIn > 0L) LtrText("+" + UiText.amount(wIn, c), D.Green, 12.sp, FontWeight.Bold, Modifier.padding(start = 8.dp))
                                                if (wOut > 0L) LtrText("-" + UiText.amount(wOut, c), D.Red, 12.sp, FontWeight.Bold, Modifier.padding(start = 8.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            if (day != lastDay) { lastDay = day; item(key = "h" + day) { Label(Finance.dayText(day, now), D.OnVariant, 13.sp, FontWeight.Bold) } }
                            item(key = "g" + day) {
                                Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 2.dp)) {
                                    Column {
                                        rows.forEachIndexed { i, t ->
                                            if (i > 0) Rule()
                                            TxRow(t, data, now, highlight = f.q, labels = Tags.of(data, t.labels), onClassify = if (Finance.isUnclassified(t)) ({ classify = t }) else null, receipts = true) { onTx(t.id) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (sheet) FilterSheet(data, f, now, onClose = { sheet = false }, onApply = { f = it; sheet = false })
        val picking = classify
        if (picking != null) {
            ClassifySheet(
                data = data, tx = picking, newId = newId,
                onPick = { id -> onChange(Finance.classify(data, picking.id, id)); classify = null },
                onCreate = { c -> onChange(Finance.classify(data.copy(cats = data.cats + c), picking.id, c.id)); classify = null },
                onClose = { classify = null },
            )
        }
        // 1.26.0: the voice entry sits over the list and borrows its scroll state.
        VoiceEntryOverlay(data = data, listState = voiceList, newId = newId, onChange = onChange)
    }
}

private fun typeName(t: String) = when (t) { "i" -> "دخل"; "e" -> "مصروف"; "t" -> "تحويل"; "d" -> "دين"; else -> "الكل" }

private fun catGroups(data: LedgerData): List<CatNode> = (Cats.groups(TxKind.EXPENSE, data.cats) + Cats.groups(TxKind.INCOME, data.cats)).distinctBy { it.id }

private fun catLabel(g: CatNode) = if (g.id == "in.other") "أخرى (دخل)" else g.name

private fun rangeText(from: String, to: String): String =
    (if (from.isNotEmpty()) Plans.dmy(from) else "...") + " - " + (if (to.isNotEmpty()) Plans.dmy(to) else "...")

private fun amountRangeText(f: TxFilter): String {
    val c = f.cur ?: return ""
    val lo = if (f.min > 0) Ledger.formatAmount(f.min, c) else "..."
    val hi = if (f.max > 0) Ledger.formatAmount(f.max, c) else "..."
    return lo + " - " + hi + " " + (if (c == Cur.USD) "$" else "ل.ل")
}

@Composable
private fun FilterSheet(data: LedgerData, applied: TxFilter, now: LocalDate, onClose: () -> Unit, onApply: (TxFilter) -> Unit) {
    var d by remember { mutableStateOf(applied) }
    var minS by remember { mutableStateOf(applied.min.takeIf { it > 0 && applied.cur != null }?.let { Calc.fromMinor(it, applied.cur!!) } ?: "") }
    var maxS by remember { mutableStateOf(applied.max.takeIf { it > 0 && applied.cur != null }?.let { Calc.fromMinor(it, applied.cur!!) } ?: "") }
    var pick by remember { mutableStateOf(0) }
    fun withAmounts(x: TxFilter): TxFilter {
        val c = x.cur ?: return x.copy(min = 0L, max = 0L)
        return x.copy(min = if (minS.isBlank()) 0L else Ledger.parseAmount(minS, c) ?: 0L, max = if (maxS.isBlank()) 0L else Ledger.parseAmount(maxS, c) ?: 0L)
    }
    val draft = withAmounts(d)
    val matching = Finance.search(data, draft).size
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onClose))
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.testTag("filter-sheet").fillMaxWidth().heightIn(max = 640.dp).background(D.Surface).navigationBarsPadding().clickable(enabled = false) {}) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBox(onClose, tag = "close-filter") { CloseIcon() }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label("تصفية الحركات", D.OnSurface, 19.sp, FontWeight.ExtraBold) }
                Spacer(Modifier.size(44.dp))
            }
            Rule()
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Section("النوع") {
                    listOf("" to "الكل", "i" to "دخل", "e" to "مصروف", "t" to "تحويل", "d" to "دين").forEach { (k, t) -> SmallChip(t, d.type == k) { d = d.copy(type = k) } }
                }
                Section("العملة") {
                    listOf<Pair<Cur?, String>>(null to "الكل", Cur.USD to "$", Cur.LBP to "ل.ل").forEach { (c, t) -> SmallChip(t, d.cur == c) { d = d.copy(cur = c) } }
                }
                if (data.accounts.isNotEmpty()) Section("الحساب") {
                    data.accounts.forEach { a -> SmallChip(a.name, a.id in d.accs) { d = d.copy(accs = if (a.id in d.accs) d.accs - a.id else d.accs + a.id) } }
                }
                Section("الفئة") {
                    catGroups(data).forEach { g ->
                        val on = g.id in d.cats
                        Row(
                            Modifier.hard(if (on) D.Ink else D.Low, shadow = 0.dp, radius = 18.dp, thick = 1.5.dp).clickable { d = d.copy(cats = if (on) d.cats - g.id else d.cats + g.id) }.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(catColor(g.icon)))
                            Label(catLabel(g), if (on) Theme.OnAccent else D.OnSurface, 13.sp, FontWeight.Bold)
                        }
                    }
                }
                if (data.labels.isNotEmpty()) Section("الوسوم") {
                    Tags.byUse(data).forEach { t -> SmallChip(t.name, d.label == t.id) { d = d.copy(label = if (d.label == t.id) "" else t.id) } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("الفترة", D.OnVariant, 13.sp, FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DateBox("من", d.from, Modifier.weight(1f).testTag("date-from"), { pick = 1 }) { d = d.copy(from = "") }
                        DateBox("إلى", d.to, Modifier.weight(1f).testTag("date-to"), { pick = 2 }) { d = d.copy(to = "") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val today = now.toString()
                        val weekStart = now.minusDays((now.dayOfWeek.value - 1).toLong()).toString()
                        val monthStart = now.withDayOfMonth(1).toString()
                        val threeStart = now.minusMonths(2).withDayOfMonth(1).toString()
                        SmallChip("اليوم", d.from == today && d.to == today) { d = d.copy(from = today, to = today) }
                        SmallChip("هذا الأسبوع", d.from == weekStart && d.to == today) { d = d.copy(from = weekStart, to = today) }
                        SmallChip("هذا الشهر", d.from == monthStart && d.to == today) { d = d.copy(from = monthStart, to = today) }
                        SmallChip("آخر 3 شهور", d.from == threeStart && d.to == today) { d = d.copy(from = threeStart, to = today) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("المبلغ", D.OnVariant, 13.sp, FontWeight.Bold)
                    val c = d.cur
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f).height(46.dp).hard(Theme.Raised, shadow = 0.dp, thick = 1.5.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                            if (c != null) TextBox(minS, { minS = Ledger.cleanTyping(it, c) }, "من", Modifier.fillMaxWidth().testTag("amount-min"), keyboard = KeyboardType.Decimal, size = 15, transform = ThousandsTransform)
                            else Label("من", Theme.Hint, 15.sp)
                        }
                        Box(Modifier.weight(1f).height(46.dp).hard(Theme.Raised, shadow = 0.dp, thick = 1.5.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                            if (c != null) TextBox(maxS, { maxS = Ledger.cleanTyping(it, c) }, "إلى", Modifier.fillMaxWidth().testTag("amount-max"), keyboard = KeyboardType.Decimal, size = 15, transform = ThousandsTransform)
                            else Label("إلى", Theme.Hint, 15.sp)
                        }
                    }
                    if (c == null) Label("اختر دولار أو ليرة لتحديد المبلغ.", D.OnVariant, 12.sp)
                }
            }
            Rule()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(50.dp).hard(D.Ink, shadow = 0.dp).clickable { onApply(draft) }.testTag("apply-filter"), contentAlignment = Alignment.Center) { Label("تطبيق ($matching)", Theme.OnAccent, 16.sp, FontWeight.ExtraBold) }
                Box(Modifier.width(120.dp).height(50.dp).hard(D.Low).clickable { d = TxFilter(q = applied.q); minS = ""; maxS = "" }.testTag("reset-filter"), contentAlignment = Alignment.Center) { Label("إعادة ضبط", D.OnSurface, 15.sp, FontWeight.ExtraBold) }
            }
        }
    }
    if (pick != 0) {
        val start = (if (pick == 1) d.from else d.to).takeIf { Ledger.validDate(it) }?.let { LocalDate.parse(it) } ?: now
        val state = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2100)
        DatePickerDialog(
            onDismissRequest = { pick = 0 },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val iso = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        d = if (pick == 1) d.copy(from = iso, to = if (d.to.isNotEmpty() && d.to < iso) iso else d.to) else d.copy(to = iso, from = if (d.from.isNotEmpty() && d.from > iso) iso else d.from)
                    }
                    pick = 0
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { pick = 0 }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(title, D.OnVariant, 13.sp, FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun DateBox(label: String, iso: String, modifier: Modifier, onPick: () -> Unit, onClear: () -> Unit) {
    Row(modifier.height(46.dp).hard(Theme.Raised, shadow = 0.dp, thick = 1.5.dp).clickable(onClick = onPick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, D.OnVariant, 12.sp)
        Box(Modifier.weight(1f)) { if (iso.isNotEmpty()) LtrText(Plans.dmy(iso), D.OnSurface, 15.sp, FontWeight.Bold) else Label("--/--/----", Theme.Hint, 15.sp) }
        if (iso.isNotEmpty()) Box(Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onClear), contentAlignment = Alignment.Center) {
            Glyph(12.dp, D.OnVariant) { u, c, w -> line(c, w * 1.4f, u, 5f, 5f, 19f, 19f); line(c, w * 1.4f, u, 19f, 5f, 5f, 19f) }
        }
    }
}

// ---------- one account ----------

@Composable
internal fun AccountView(data: LedgerData, accId: String, today: () -> LocalDate, onBack: () -> Unit, onEdit: () -> Unit, onTx: (String) -> Unit, onAdd: () -> Unit) {
    val acc = data.accounts.firstOrNull { it.id == accId }
    var period by remember { mutableStateOf(0) }
    var curFilter by remember { mutableStateOf<Cur?>(null) }
    var showAll by remember { mutableStateOf(false) }
    val now = today()
    val monthKey = now.toString().substring(0, 7)
    val color = accColor(data, accId)
    val from = when (period) { 0 -> now.withDayOfMonth(1); 1 -> now.minusMonths(2).withDayOfMonth(1); else -> null }
    val list = Finance.newestFirst((data.txs + Finance.debtTxs(data)).filter { it.acc == accId || it.to == accId })
        .filter { (curFilter == null || it.c == curFilter) && (from == null || (Ledger.validDate(it.d) && !LocalDate.parse(it.d).isBefore(from))) }
    val combined = Finance.combined(data, accId)

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            ScreenHeader(acc?.name ?: "حساب", onBack) { IconBox(onEdit, tag = "edit-account") { PencilIcon() } }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Cur.entries.forEach { c ->
                            val b = Finance.balance(data, accId, c)
                            val (inc, exp) = Finance.monthTotals(data.txs.filter { it.acc == accId }, monthKey, c)
                            Column(Modifier.weight(1f).hard(color).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Label(if (c == Cur.USD) "دولار" else "ليرة", Color(0xFFEFE5D7), 12.sp, FontWeight.SemiBold)
                                LtrText((if (b < 0) "-" else "") + UiText.amount(Math.abs(b), c), Color.White, 22.sp, FontWeight.ExtraBold)
                                LtrText("+" + UiText.amount(inc, c), Color(0xFFD9E8CC), 11.sp, FontWeight.SemiBold)
                                LtrText("-" + UiText.amount(exp, c), Color(0xFFF2C9BE), 11.sp, FontWeight.SemiBold)
                            }
                        }
                    }
                }
                if (combined != null) item {
                    Label(approxUsd(combined) + " بسعر " + Ledger.group(data.rate) + " ل.ل للدولار", D.OnVariant, 13.sp, FontWeight.SemiBold)
                }
                item {
                    Card(padding = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Label("آخر 30 يوم", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                            var trendCur by remember { mutableStateOf(if ((acc?.open(Cur.USD) ?: 0L) != 0L || Finance.balance(data, accId, Cur.USD) != 0L) Cur.USD else Cur.LBP) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("$" to Cur.USD, "ل.ل" to Cur.LBP).forEach { (t, c) -> SmallChip(t, trendCur == c) { trendCur = c } }
                            }
                            val vals = remember(data, trendCur) { Stats.dailyBalances(data, trendCur, now.minusDays(29), now, accId) }
                            TrendBlock(vals, trendCur, now.minusDays(29), if (trendCur == Cur.USD) D.Green else Theme.LbpBlue)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("هذا الشهر", "3 أشهر", "الكل").forEachIndexed { i, t -> SmallChip(t, period == i) { period = i } }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf<Pair<String, Cur?>>("الكل" to null, "$" to Cur.USD, "ل.ل" to Cur.LBP).forEach { (t, c) -> SmallChip(t, curFilter == c) { curFilter = c } }
                    }
                }
                if (list.isEmpty()) item { Label("لا توجد حركات في هذه الفترة.", D.OnVariant, 14.sp) }
                else {
                    val shown = if (showAll) list else list.take(5)
                    var lastDay = ""
                    shown.forEach { t ->
                        if (t.d != lastDay) { lastDay = t.d; val day = t.d; item(key = "h" + day) { Label(Finance.dayText(day, now), D.OnVariant, 13.sp, FontWeight.Bold, Modifier.padding(top = 4.dp)) } }
                        item(key = t.id) { Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 2.dp)) { TxRow(t, data, now) { onTx(t.id) } } }
                    }
                    if (!showAll && list.size > 5) item {
                        Box(Modifier.fillMaxWidth().height(48.dp).hard(Theme.Raised, shadow = 2.dp).clickable { showAll = true }.testTag("show-more"), contentAlignment = Alignment.Center) {
                            Label("عرض المزيد (" + (list.size - 5) + ")", D.OnSurface, 15.sp, FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(start = 16.dp, end = 20.dp, bottom = 22.dp)) {
            Box(Modifier.testTag("add-record").size(60.dp).clip(CircleShape).background(D.Ink).clickable(onClick = onAdd), contentAlignment = Alignment.Center) { PlusGlyph(Theme.OnAccent, 30.dp) }
        }
    }
}

// ---------- exchange rate ----------

@Composable
internal fun RateScreen(data: LedgerData, onBack: () -> Unit, onSave: (LedgerData) -> Unit) {
    var text by remember { mutableStateOf(if (data.rate > 0L) data.rate.toString() else "") }
    var show by remember { mutableStateOf(data.showTotal) }
    var error by remember { mutableStateOf("") }
    val rate = text.toLongOrNull()?.takeIf { it in 1L..100_000_000L }
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
        ScreenHeader("سعر الصرف", onBack)
        Column(Modifier.padding(start = 16.dp, end = 19.dp, top = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.fillMaxWidth().hard(D.Low).padding(16.dp)) {
                Label("ل.ل لكل 1 دولار", D.OnVariant, 13.sp)
                TextBox(text, { text = it.filter { ch -> ch in '0'..'9' }.take(9); error = "" }, "89,500", Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp).testTag("rate-field"), keyboard = KeyboardType.Number, size = 34, transform = ThousandsTransform)
            }
            if (rate != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Label("مثال: \$100 = " + Ledger.group(rate * 100) + " ل.ل", D.OnSurface, 14.sp, FontWeight.SemiBold)
                    Label("1,000,000 ل.ل = " + UiText.amount(Finance.usdCents(1_000_000L, rate), Cur.USD), D.OnSurface, 14.sp, FontWeight.SemiBold)
                }
            }
            Row(Modifier.fillMaxWidth().hard(D.Low).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("اعرض المجموع المحوّل", D.OnSurface, 16.sp, FontWeight.Bold)
                    Label("مجموع واحد بالدولار على الرئيسية", D.OnVariant, 12.sp)
                }
                androidx.compose.material3.Switch(checked = show, onCheckedChange = { show = it }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = D.Green, checkedThumbColor = Theme.OnAccent))
            }
            Text("الأرصدة تبقى بعملتها دائماً. يُستخدم السعر فقط لحساب المجموع، وبسعر واحد لكل الحركات، وليس سعر كل يوم. أنت تغيّره بنفسك.", color = D.OnVariant, fontFamily = Display, fontSize = 13.sp)
            if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(52.dp).hard(D.Ink, shadow = 0.dp).clickable {
                    if (text.isNotEmpty() && rate == null) error = "اكتب رقماً صحيحاً (مثلاً 89500)." else onSave(data.copy(rate = rate ?: 0L, showTotal = show))
                }.testTag("save-rate"), contentAlignment = Alignment.Center) { Label("حفظ", Theme.OnAccent, 17.sp, FontWeight.ExtraBold) }
                Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Label("إلغاء", D.OnSurface, 17.sp, FontWeight.ExtraBold) }
            }
            if (data.rate > 0L) Label("مسح السعر", D.Red, 14.sp, FontWeight.Bold, Modifier.clickable { onSave(data.copy(rate = 0L)) }.padding(8.dp))
        }
    }
}

// ---------- account form ----------

@Composable
internal fun AccountForm(data: LedgerData, accId: String?, newId: () -> String, onBack: () -> Unit, onSave: (LedgerData) -> Unit) {
    val existing = data.accounts.firstOrNull { it.id == accId }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var usd by remember { mutableStateOf(existing?.openUsd?.takeIf { it > 0 }?.let { Calc.fromMinor(it, Cur.USD) } ?: "") }
    var lbp by remember { mutableStateOf(existing?.openLbp?.takeIf { it > 0 }?.let { Calc.fromMinor(it, Cur.LBP) } ?: "") }
    var icon by remember { mutableStateOf(existing?.ic ?: "") }
    // A new account starts on the next colour in turn; an old one that never picked keeps its colour until a choice is made.
    var col by remember { mutableStateOf(existing?.col ?: (data.accounts.size % AccountColors.size)) }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = "اكتب اسم الحساب."; return }
        if (data.accounts.any { it.id != existing?.id && it.name.trim().equals(n, ignoreCase = true) }) { error = "في حساب بنفس الاسم."; return }
        val ou = if (usd.isBlank()) 0L else Ledger.parseAmount(usd, Cur.USD) ?: run { error = "الرصيد بالدولار غير مفهوم."; return }
        val ol = if (lbp.isBlank()) 0L else Ledger.parseAmount(lbp, Cur.LBP) ?: run { error = "الرصيد بالليرة غير مفهوم."; return }
        val acc = Account(existing?.id ?: newId(), n.take(40), ou, ol, icon, col)
        onSave(data.copy(accounts = if (existing == null) data.accounts + acc else data.accounts.map { if (it.id == acc.id) acc else it }))
    }

    Column(Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar(if (existing != null) "تعديل الحساب" else "حساب جديد", onBack)
        Labeled("اسم الحساب") { Boxed { TextBox(name, { name = it.take(40) }, "نقداً، Whish، حساب البنك...", Modifier.fillMaxWidth().padding(vertical = 14.dp)) } }
        Labeled("الأيقونة") { IconPicker(icon) { icon = it } }
        Labeled("لون البطاقة") { ColorPicker(if (col in AccountColors.indices) AccountColors[col] else existing?.let { accColor(data, it.id) }) { col = it } }
        Labeled("الرصيد الحالي بالدولار (اختياري)") {
            Boxed { TextBox(usd, { usd = Ledger.cleanTyping(it, Cur.USD) }, "0", Modifier.fillMaxWidth().padding(vertical = 14.dp), keyboard = KeyboardType.Decimal, transform = ThousandsTransform) }
        }
        Labeled("الرصيد الحالي بالليرة (اختياري)") {
            Boxed { TextBox(lbp, { lbp = Ledger.cleanTyping(it, Cur.LBP) }, "0", Modifier.fillMaxWidth().padding(vertical = 14.dp), keyboard = KeyboardType.Decimal, transform = ThousandsTransform) }
        }
        Text("الرصيد يتغيّر تلقائياً مع كل مصروف ودخل وتحويل. يبقى الدولار والليرة منفصلين.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
        if (error.isNotEmpty()) Text(error, color = Palette.Red, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp))
        InkButton("حفظ الحساب", { save() }, Modifier.fillMaxWidth())
        if (existing != null) {
            Text("حذف الحساب", color = Palette.Red, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp).clickable { confirmDelete = true }.padding(8.dp))
        }
    }
    if (confirmDelete && existing != null) {
        val n = Finance.touching(data, existing.id)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف " + existing.name + "؟") },
            text = { Text(if (n == 0) "لا توجد حركات على هذا الحساب." else "ستُحذف معه " + UiText.count(n, "حركة وحدة", "حركات") + " (التحويلات منه وإليه أيضاً). الديون لا تتأثر.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(Finance.deleteAccount(data, existing.id)) }) { Text("حذف", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

// ---------- add record: expense / income / transfer ----------

@Composable
private fun PickBox(label: String, modifier: Modifier, icon: String? = null, onClick: () -> Unit) {
    Row(
        modifier.height(48.dp).hard(D.Low).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) CatIcon(icon, D.OnVariant, 20.dp)
        Label(label, D.OnSurface, 15.sp, modifier = Modifier.weight(1f))
        ChevronIcon(down = true)
    }
}

@Composable
internal fun SmallChip(text: String, on: Boolean, icon: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.hard(if (on) D.Ink else D.Low, shadow = 0.dp, radius = 18.dp, thick = 1.5.dp).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) CatIcon(icon, if (on) Theme.OnAccent else D.OnVariant, 16.dp)
        Label(text, if (on) Theme.OnAccent else D.OnSurface, 13.sp, FontWeight.Bold)
    }
}

@Composable
private fun Key(k: String, modifier: Modifier, tint: Color = Color.Unspecified, onPress: () -> Unit) {
    val op = k == "÷" || k == "×" || k == "-" || k == "+"
    Box(
        modifier.height(50.dp).hard(if (op) tint.copy(alpha = 0.22f).compositeOver(D.Container) else Theme.Raised).clickable(onClick = onPress),
        contentAlignment = Alignment.Center,
    ) {
        if (k == "⌫") BackspaceIcon() else Text(k, color = D.OnSurface, fontFamily = Display, fontSize = if (op) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun TxEditor(
    data: LedgerData, txId: String?, kind0: TxKind, lastCur: Cur?, onLastCur: (Cur) -> Unit, startInCategories: Boolean = false, accPreset: String = "",
    today: () -> LocalDate, newId: () -> String,
    onClose: () -> Unit, onSave: (LedgerData) -> Unit, onChangeData: (LedgerData) -> Unit, onNewAccount: () -> Unit,
    onManageCats: (Boolean) -> Unit = {}, onTrail: (String) -> Unit = {},
    onPhoto: (PhotoSource, (String) -> Unit) -> Unit = { _, _ -> },
) {
    val existing = data.txs.firstOrNull { it.id == txId }
    val accounts = data.accounts
    var kind by remember { mutableStateOf(existing?.kind ?: kind0) }
    var expr by remember { mutableStateOf(existing?.let { Calc.fromMinor(it.a, it.c) } ?: "") }
    var cur by remember { mutableStateOf(existing?.c ?: lastCur ?: Cur.USD) }
    var acc by remember { mutableStateOf(existing?.acc ?: accPreset.takeIf { id -> accounts.any { it.id == id } } ?: data.txs.lastOrNull()?.acc?.takeIf { id -> accounts.any { it.id == id } } ?: accounts.firstOrNull()?.id ?: "") }
    var to by remember { mutableStateOf(existing?.to?.takeIf { it.isNotEmpty() } ?: accounts.firstOrNull { it.id != acc }?.id ?: "") }
    var cat by remember { mutableStateOf(existing?.cat ?: "") }
    var date by remember { mutableStateOf(existing?.let { LocalDate.parse(it.d) } ?: today()) }
    var note by remember { mutableStateOf(existing?.n ?: "") }
    var timeText by remember { mutableStateOf(if (existing != null) existing.tm.replace(":", "") else java.time.LocalTime.now().let { "%02d%02d".format(it.hour, it.minute) }) }
    var error by remember { mutableStateOf("") }
    var pickAcc by remember { mutableStateOf(0) }
    var pickCat by remember { mutableStateOf(startInCategories) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(existing?.let { data.pins[it.id] } ?: "") }
    var labels by remember { mutableStateOf(existing?.labels ?: emptyList()) }
    // 1.25.0: the receipt photos already on this movement. They are files of their own, so they are not saved with the form.
    var pics by remember { mutableStateOf(existing?.pics ?: emptyList()) }
    var pickPic by remember { mutableStateOf(false) }
    var fromLibrary by remember { mutableStateOf(false) }
    var previewPic by remember { mutableStateOf<String?>(null) }
    var pickLink by remember { mutableStateOf(false) }
    var warnSave by remember { mutableStateOf<Pair<Tx, LedgerData>?>(null) }

    BackHandler(enabled = pickCat) { pickCat = false }
    if (pickCat) {
        CategoryPicker(data, if (kind == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE, cat, newId, onPick = { cat = it; pickCat = false }, onBack = { pickCat = false }, onChangeData = onChangeData, onManage = { onManageCats(kind == TxKind.INCOME) })
        return
    }

    val accent = when (kind) { TxKind.EXPENSE, TxKind.GOAL -> D.Red; TxKind.INCOME -> D.Green; TxKind.TRANSFER -> D.Ink }

    fun commit() {
        val minor = Calc.minor(expr, cur)
        when {
            minor == null -> { error = "اكتب مبلغاً صحيحاً."; return }
            accounts.none { it.id == acc } -> { error = "اختر حساباً (أو أضف واحداً)."; return }
            kind == TxKind.TRANSFER && accounts.none { it.id == to } -> { error = "التحويل يحتاج إلى حسابين."; return }
            kind == TxKind.TRANSFER && to == acc -> { error = "اختر حسابين مختلفين."; return }
            timeText.isNotEmpty() && Finance.timeFromDigits(timeText) == null -> { error = "اكتب الوقت صح، مثلاً 18:30."; return }
        }
        val tx = Tx(
            existing?.id ?: newId(), kind, acc, if (kind == TxKind.TRANSFER) to else "", cur, minor!!,
            if (kind == TxKind.TRANSFER) "" else cat, date.toString(), note.trim(), Finance.timeFromDigits(timeText) ?: "",
            labels = labels,
            pics = pics,
        )
        onLastCur(cur)
        val keepPin = pin.takeIf { kind == TxKind.EXPENSE || kind == TxKind.TRANSFER }.orEmpty()
        val pins = data.pins - tx.id + (if (keepPin.isNotEmpty()) mapOf(tx.id to keepPin) else emptyMap())
        val next = data.copy(txs = if (existing == null) data.txs + tx else data.txs.map { if (it.id == tx.id) tx else it }, pins = pins)
        // 1.18.1: a save that takes the account's balance in this currency below zero asks first. Nothing is converted or moved between currencies.
        val after = Finance.balanceAfterSave(data, tx)
        if (after != null && after < 0L) { warnSave = tx to next; return }
        onSave(next)
    }

    // 1.19.2: the save button evaluates an open sum (the panel shows its running result) and saves that amount.
    fun ok() = commit()

    fun accLabel(id: String): String = accounts.firstOrNull { it.id == id }?.let { a ->
        val b = Finance.balance(data, a.id, cur)
        a.name + " · " + (if (b < 0) "-" else "") + UiText.amount(Math.abs(b), cur)
    } ?: "اختر حساباً"

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconBox(onClose) { CloseIcon() }
            Label(if (existing != null) "تعديل الحركة" else "حركة جديدة", D.OnSurface, 17.sp, FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) IconBox({ confirmDelete = true }) { TrashGlyph() }
                Row(
                    Modifier.height(40.dp).hard(accent, radius = 10.dp).clickable { ok() }.testTag("save-record").padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Glyph(18.dp, Theme.OnAccent) { u, c, w -> line(c, w * 1.4f, u, 4f, 12.5f, 9.5f, 18f); line(c, w * 1.4f, u, 9.5f, 18f, 20f, 6.5f) }
                    Label("حفظ", Theme.OnAccent, 15.sp, FontWeight.Bold)
                }
            }
        }
        Rule()
        // 1.19.2: everything between the header and the keypad scrolls when a big system font or display size leaves too little room; the amount panel keeps a minimum height so the currency switch never clips.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val avail = maxHeight
        var topH by remember { mutableIntStateOf(0) }
        var botH by remember { mutableIntStateOf(0) }
        val dens = LocalDensity.current
        val minPanel = (120f * dens.fontScale.coerceAtLeast(1f) + 20f).dp
        val panelH = with(dens) { maxOf(minPanel, avail - (topH + botH).toDp()) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.onSizeChanged { topH = it.height }.fillMaxWidth().padding(16.dp).hard(D.Low).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(TxKind.INCOME to "دخل", TxKind.EXPENSE to "مصروف", TxKind.TRANSFER to "تحويل").forEach { (k, label) ->
                val on = k == kind
                val fill = when (k) { TxKind.EXPENSE, TxKind.GOAL -> D.Red; TxKind.INCOME -> D.Green; TxKind.TRANSFER -> D.Ink }
                val color = if (on) Theme.OnAccent else D.OnVariant
                Box(
                    Modifier.weight(1f).height(42.dp).clip(D.Cell).then(if (on) Modifier.background(fill) else Modifier)
                        .clickable {
                            if ((k == TxKind.INCOME) != (kind == TxKind.INCOME)) cat = ""
                            kind = k; error = ""
                        },
                    contentAlignment = Alignment.Center,
                ) { Label(label, color, 15.sp, FontWeight.SemiBold) }
            }
        }
        // 1.19.1: the expense screen's income-link row leaves this panel short; when it is, the amount shrinks so the currency switch never clips out of view.
        BoxWithConstraints(Modifier.height(panelH).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).hard(accent.copy(alpha = 0.16f).compositeOver(D.Surface)).padding(vertical = 8.dp).testTag("amount-panel"), contentAlignment = Alignment.Center) {
            val tight = maxHeight < (150f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
            val shown = Calc.display(expr)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                LtrText(shown, accent, if (shown.length > 16) 30.sp else if (shown.length > 10) 40.sp else if (tight) 34.sp else 56.sp, FontWeight.Bold)
                if (Calc.hasOperator(expr)) {
                    Calc.minor(expr, cur)?.let { LtrText("= " + UiText.amount(it, cur), D.OnVariant, if (tight) 13.sp else 15.sp, modifier = Modifier.padding(top = 2.dp)) }
                }
                Spacer(Modifier.height(if (tight) 4.dp else 10.dp))
                CurToggle(cur, Modifier.testTag("cur-toggle")) { cur = it }
            }
        }
        Column(Modifier.onSizeChanged { botH = it.height }.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (kind == TxKind.TRANSFER) {
                PickBox("من: " + accLabel(acc), Modifier.fillMaxWidth()) { pickAcc = 1 }
                Box(Modifier.fillMaxWidth().clickable { val t = acc; acc = to; to = t }, contentAlignment = Alignment.Center) { SwapIcon() }
                PickBox("إلى: " + accLabel(to), Modifier.fillMaxWidth()) { pickAcc = 2 }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickBox("الحساب: " + (accounts.firstOrNull { it.id == acc }?.name ?: "اختر"), Modifier.weight(1f)) { pickAcc = 1 }
                    PickBox("الفئة: " + (if (cat.isEmpty()) "اختر" else Cats.name(cat, data.cats)), Modifier.weight(1f), icon = Cats.icon(cat, data.cats)) { pickCat = true }
                }
                val inKind = if (kind == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE
                Label("الأكثر استخداماً", D.OnVariant, 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Finance.mostUsed(data.txs, inKind, data.cats, 4).forEach { id -> SmallChip(Cats.chipName(id, data.cats), cat == id, icon = Cats.icon(id, data.cats)) { cat = id } }
                }
                // 1.24.0: tags sit under the categories; a new tag made here is saved with the file right away so it is ready for the next movement too.
                TagRow(
                    data, labels,
                    onToggle = { id -> labels = if (id in labels) labels - id else labels + id },
                    onCreate = { name, col ->
                        val (next, tag) = Tags.add(data, name, col, newId)
                        if (tag != null) { onChangeData(next); labels = labels + tag.id }
                    },
                )
            }
            val linkChoices = if (kind == TxKind.EXPENSE || kind == TxKind.TRANSFER) Trail.choices(data, existing?.id ?: "", cur, date.toString()) else emptyList()
            val pinned = linkChoices.firstOrNull { it.income.id == pin }
            if (linkChoices.isNotEmpty()) {
                PickBox("الدخل: " + (pinned?.let { incomeTitle(it.income, data) } ?: "تلقائي (الأقدم أولاً)"), Modifier.fillMaxWidth().testTag("tx-link")) { pickLink = true }
            }
            if (kind == TxKind.INCOME && existing != null) {
                PickBox("مسار هذا الدخل", Modifier.fillMaxWidth().testTag("tx-trail")) { onTrail(existing.id) }
            }
            // 1.25.0: the receipt (إيصال). A movement keeps up to three photos; they live on the phone, not in the ledger.
            if (kind != TxKind.TRANSFER) {
                ReceiptField(
                    pics = pics,
                    onPick = { pickPic = true },
                    onRemove = { n -> pics = pics - n },
                    onOpen = { n -> previewPic = n },
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    TextBox(note, { note = it.take(200) }, "ملاحظة (اختياري)", Modifier.fillMaxWidth().padding(vertical = 10.dp), size = 15)
                    Rule()
                }
                Row(
                    Modifier.height(44.dp).hard(D.Low).clickable { pickDate = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CalendarIcon()
                    Label(Finance.dayText(date.toString(), today()), D.OnSurface, 13.sp)
                }
                val timeCtx = androidx.compose.ui.platform.LocalContext.current
                if (TimeFmt.h12) {
                    // 12-hour mode: the chip shows 6:42 م and opens the clock to change it.
                    val shown = Finance.timeFromDigits(timeText)
                    Box(
                        Modifier.height(44.dp).width(96.dp).hard(D.Low).testTag("tx-time").clickable {
                            val h = shown?.substring(0, 2)?.toInt() ?: 12
                            val m = shown?.substring(3)?.toInt() ?: 0
                            android.app.TimePickerDialog(timeCtx, if (Theme.dark) android.R.style.Theme_Material_Dialog_Alert else 0, { _, hh, mm -> timeText = "%02d%02d".format(hh, mm); error = "" }, h, m, false).show()
                        }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Label(if (shown != null) TimeFmt.show(shown) else "ص/م", D.OnSurface, 14.sp) }
                } else
                Box(Modifier.height(44.dp).width(78.dp).hard(D.Low).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    TextBox(timeText, { timeText = it.filter { ch -> ch in '0'..'9' }.take(4); error = "" }, "HH:mm", Modifier.fillMaxWidth().testTag("tx-time"), keyboard = KeyboardType.Number, size = 15, transform = TimeTransform)
                }
            }
            if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
        }
        }
        }
        Rule()
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.fillMaxWidth().background(D.Low).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // 1.19.2: no wide bottom row and no "=" key: the top save button works out an open sum (120+30) and saves it.
                listOf(listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"), listOf("1", "2", "3", "-"), listOf(".", "0", "⌫", "+")).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { k -> Key(k, Modifier.weight(1f), accent) { expr = Calc.press(expr, k); error = "" } }
                    }
                }
            }
        }
    }
    if (pickLink) {
        LinkSheet(data, Trail.choices(data, existing?.id ?: "", cur, date.toString()), pin, onDone = { pin = it; pickLink = false }, onClose = { pickLink = false })
    }
    }
    if (pickAcc != 0) {
        AlertDialog(
            onDismissRequest = { pickAcc = 0 },
            title = { Text(if (kind == TxKind.TRANSFER) (if (pickAcc == 1) "من حساب" else "إلى حساب") else "الحساب") },
            text = {
                Column {
                    accounts.forEach { a ->
                        Text(
                            accLabel(a.id), fontSize = 17.sp, fontWeight = if ((if (pickAcc == 1) acc else to) == a.id) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable { if (pickAcc == 1) acc = a.id else to = a.id; pickAcc = 0 }.padding(vertical = 12.dp),
                        )
                    }
                    Text("+ حساب جديد", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().clickable { pickAcc = 0; onNewAccount() }.padding(vertical = 12.dp))
                }
            },
            confirmButton = { TextButton(onClick = { pickAcc = 0 }) { Text("إغلاق") } },
        )
    }
    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2100)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
    // 1.18.1: "كمل" saves with the balance going below zero in this currency; "غيّر العملة" flips the movement's currency instead.
    val pending = warnSave
    if (pending != null) {
        val (ptx, pnext) = pending
        val curBare = if (ptx.c == Cur.LBP) "ليرة" else "دولار"
        val curDef = if (ptx.c == Cur.LBP) "الليرة" else "الدولار"
        val otherDef = if (ptx.c == Cur.LBP) "الدولار" else "الليرة"
        val before = Finance.balance(data, ptx.acc, ptx.c)
        val after = Finance.balance(pnext, ptx.acc, ptx.c)
        val accName = accounts.firstOrNull { it.id == ptx.acc }?.name ?: ""
        AlertDialog(
            onDismissRequest = { warnSave = null },
            modifier = Modifier.testTag("overdraw-warn"),
            title = { Text(if (before <= 0L) "لا يوجد $curBare في هذا الحساب" else "الرصيد غير كافٍ") },
            text = {
                Text(
                    (if (before <= 0L) "حساب «$accName» لا يحتوي $curBare." else "حساب «$accName» يحتوي " + UiText.amount(before, ptx.c) + " فقط.") +
                        " إذا أكملت، سيصبح رصيد $curDef فيه " + UiText.signed(after, ptx.c) + ". لن يُخصم أي شيء من $otherDef."
                )
            },
            confirmButton = { TextButton(onClick = { warnSave = null; onSave(pnext) }) { Text("متابعة", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { warnSave = null; cur = if (ptx.c == Cur.LBP) Cur.USD else Cur.LBP }) { Text("غيّر العملة") } },
        )
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف هذه الحركة؟") },
            text = { Text("يعود رصيد الحساب كما لو لم تحدث.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(data.copy(txs = data.txs.filterNot { it.id == existing.id }, pins = data.pins - existing.id)) }) { Text("حذف", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
    // 1.25.0: the three ways to put a photo on this movement, and the picture itself when a thumbnail is tapped.
    if (pickPic) {
        val add = { n: String -> if (n.isNotEmpty() && pics.size < ReceiptLogic.MAX_PICS && n !in pics) pics = pics + n }
        ReceiptSheet(
            libraryCount = ReceiptLogic.withPhoto(data),
            onCamera = { pickPic = false; onPhoto(PhotoSource.CAMERA, add) },
            onGallery = { pickPic = false; onPhoto(PhotoSource.GALLERY, add) },
            onLibrary = { pickPic = false; fromLibrary = true },
            onDismiss = { pickPic = false },
        )
    }
    if (fromLibrary) {
        ReceiptLibraryDialog(
            data,
            onPick = { n -> fromLibrary = false; if (pics.size < ReceiptLogic.MAX_PICS && n !in pics) pics = pics + n },
            onDismiss = { fromLibrary = false },
        )
    }
    previewPic?.let { n -> ReceiptPreview(n) { previewPic = null } }
}

// ---------- category picker ----------

@Composable
internal fun CategoryPicker(
    data: LedgerData, kind: TxKind, selected: String, newId: () -> String,
    onPick: (String) -> Unit, onBack: () -> Unit, onChangeData: (LedgerData) -> Unit, onManage: () -> Unit = {},
) {
    var open by remember { mutableStateOf(setOf<String>()) }
    var searching by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val all = Cats.groups(kind, data.cats)
    val query = q.trim()
    val groups = if (query.isEmpty()) all else all.filter { g -> g.name.contains(query) || g.subs.any { it.second.contains(query) } }
    val top = Finance.mostUsed(data.txs, kind, data.cats, 3)

    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconBox(onBack) { ArrowIcon() }
            Text("الفئة", color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            IconBox({ searching = !searching; if (!searching) q = "" }) { SearchIcon() }
        }
        Rule()
        if (searching) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { TextBox(q, { q = it }, "ابحث عن فئة...", Modifier.fillMaxWidth().padding(vertical = 8.dp)) }
            Rule()
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (!searching) {
                item {
                  Column {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("الأكثر استخداماً", D.OnVariant, 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            top.forEach { id ->
                                Row(
                                    Modifier.weight(1f).height(48.dp).hard(if (id == selected) D.Container else D.Low, shadow = 2.dp).clickable { onPick(id) }.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    RoundCat(id, data, 32.dp)
                                    Label(Cats.chipName(id, data.cats), D.OnSurface, 13.sp)
                                }
                            }
                        }
                    }
                    Rule()
                    Label("كل الفئات", D.OnVariant, 13.sp, modifier = Modifier.padding(16.dp))
                  }
                }
            }
            items(groups, key = { it.id }) { g ->
              Column {
                val isOpen = g.id in open || (query.isNotEmpty() && g.subs.isNotEmpty())
                Row(
                    Modifier.fillMaxWidth().clickable { if (g.subs.isEmpty()) onPick(g.id) else open = if (g.id in open) open - g.id else open + g.id }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RoundIcon(g.icon, 42.dp, catTintOf(g.col))
                    Label(g.name, D.OnSurface, 18.sp, if (g.id == selected) FontWeight.Bold else FontWeight.Normal, Modifier.weight(1f))
                    if (g.subs.isNotEmpty()) ChevronIcon(down = isOpen) else if (g.id == selected) Label("✓", D.Green, 18.sp, FontWeight.Bold)
                }
                Rule()
                if (isOpen) {
                    g.subs.filter { query.isEmpty() || g.name.contains(query) || it.second.contains(query) }.forEach { (sid, sname) ->
                        Box(Modifier.fillMaxWidth().background(D.Low).clickable { onPick(sid) }.padding(start = 70.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                            Label(sname, D.OnSurface, 16.sp, if (sid == selected) FontWeight.Bold else FontWeight.Normal)
                        }
                        Rule()
                    }
                }
              }
            }
            item {
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f).testTag("cat-sheet-add").clickable { adding = true }.padding(20.dp), contentAlignment = Alignment.Center) { Label("+ فئة جديدة", D.OnSurface, 15.sp, FontWeight.Bold) }
                    Box(Modifier.weight(1f).testTag("cat-sheet-manage").clickable { onManage() }.padding(20.dp), contentAlignment = Alignment.Center) { Label("تعديل الفئات", D.OnSurface, 15.sp, FontWeight.Bold) }
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var parent by remember { mutableStateOf("") }
        var icon by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("فئة جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextBox(name, { name = it.take(40) }, "اسم الفئة", Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    IconPicker(icon, expandable = false) { icon = it }
                    Text("داخل:", color = Palette.Muted, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallChip("فئة رئيسية", parent.isEmpty()) { parent = "" }
                        all.forEach { g -> SmallChip(g.name, parent == g.id) { parent = g.id } }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim()
                    if (n.isNotEmpty()) {
                        val c = Category(newId(), n, parent, kind == TxKind.INCOME, icon)
                        adding = false
                        onChangeData(data.copy(cats = data.cats + c))
                        onPick(c.id)
                    }
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("إلغاء") } },
        )
    }
}

// ---------- budgets, goals, reports (1.6) ----------

private fun monthKeyOf(d: LocalDate): String = "%04d-%02d".format(d.year, d.monthValue)
private fun monthLabelOf(d: LocalDate): String = "%02d/%04d".format(d.monthValue, d.year)

/** The flat bar: ink outline, fill from the start edge (the right side in RTL). */
@Composable
private fun PlanBar(percent: Int, fill: Color, modifier: Modifier = Modifier, track: Color = Theme.Raised) {
    Box(modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(track).border(2.dp, D.Edge, RoundedCornerShape(8.dp))) {
        if (percent > 0) Box(Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(fill).border(2.dp, D.Edge, RoundedCornerShape(8.dp)))
    }
}

@Composable
private fun Pill(text: String, fill: Color, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(fill).border(2.dp, D.Edge, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Label(text, color, 13.sp, FontWeight.ExtraBold)
    }
}

@Composable
internal fun DashedAdd(text: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.testTag(tag).fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .drawBehind { drawRoundRect(D.Edge, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))) },
        contentAlignment = Alignment.Center,
    ) { Label(text, D.OnSurface, 17.sp, FontWeight.ExtraBold) }
}

private val Mustard = Color(0xFFF2BD5B)
private val Brick = Color(0xFFA23C2B)

private fun rateLine(data: LedgerData): String? = if (data.rate > 0L) "≈ بسعر " + Ledger.group(data.rate) else null

// ----- budgets -----

@Composable
internal fun BudgetsScreen(data: LedgerData, today: () -> LocalDate, newId: () -> String, onBack: () -> Unit, onSave: (LedgerData) -> Unit) {
    val now = today()
    var shift by remember { mutableStateOf(0) }
    val month = now.withDayOfMonth(1).plusMonths(shift.toLong())
    val key = monthKeyOf(month)
    var editing by remember { mutableStateOf<String?>(null) } // "" = new, else budget id
    val rows = Plans.rows(data, key)
    val total = Plans.monthTotal(data, key)
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("الميزانيات", onBack)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBox({ shift -= 1 }, tag = "month-prev") { Box(Modifier.graphicsLayer(scaleX = -1f)) { ChevronIcon(false) } }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label(monthLabelOf(month), D.OnSurface, 17.sp, FontWeight.ExtraBold) }
                    IconBox({ shift += 1 }, tag = "month-next") { ChevronIcon(false) }
                }
                if (total != null) {
                    val (spent, limit) = total
                    val st = Plans.state(spent, limit)
                    val pct = Plans.percentRaw(spent, limit)
                    Column(Modifier.fillMaxWidth().testTag("budget-total").hard(D.Low).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label("ميزانية الشهر", D.OnSurface, 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            Pill("$pct%", when (st) { BudgetState.OK -> (if (Theme.dark) Color(0xFF2B3926) else Color(0xFFD4E7C5)); BudgetState.NEAR -> Mustard; BudgetState.OVER -> Brick }, if (st == BudgetState.OVER) Color.White else if (st == BudgetState.NEAR) Color(0xFF1A1713) else D.Ink)
                        }
                        Row {
                            Label("صُرف " + UiText.amount(spent, Cur.USD) + " من " + UiText.amount(limit, Cur.USD), D.OnSurface, 15.sp, FontWeight.Bold, Modifier.weight(1f))
                            Label(if (spent > limit) "تجاوزت " + UiText.amount(spent - limit, Cur.USD) else "باقي " + UiText.amount(limit - spent, Cur.USD), if (spent > limit) Brick else D.Green, 15.sp, FontWeight.ExtraBold)
                        }
                        PlanBar(Plans.percent(spent, limit), when (st) { BudgetState.OK -> D.Green; BudgetState.NEAR -> Mustard; BudgetState.OVER -> Brick })
                        if (rows.any { it.budget.c == Cur.LBP } && rateLine(data) != null) Label(rateLine(data)!!, D.OnVariant, 13.sp)
                    }
                }
                rows.forEach { r ->
                    val b = r.budget
                    val icon = Cats.icon(b.cat, data.cats)
                    val barColor = when (r.state) { BudgetState.OK -> D.Green; BudgetState.NEAR -> Mustard; BudgetState.OVER -> Brick }
                    Column(Modifier.fillMaxWidth().testTag("budget-" + b.id).hard(D.Low).clickable { editing = b.id }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RoundIcon(icon, 44.dp, catTint(b.cat, data.cats))
                            Label(Cats.chipName(b.cat, data.cats), D.OnSurface, 19.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            when (r.state) {
                                BudgetState.NEAR -> Pill("قريب من الحد", Mustard, D.Ink)
                                BudgetState.OVER -> Label("تجاوزت الحد بـ " + UiText.amount(r.over, b.c), Brick, 14.sp, FontWeight.ExtraBold)
                                BudgetState.OK -> Label("باقي " + UiText.amount(r.remaining, b.c), D.Green, 15.sp, FontWeight.ExtraBold)
                            }
                        }
                        Label("صُرف " + UiText.amount(r.spent, b.c) + " من " + UiText.amount(b.limit, b.c), D.OnSurface, 15.sp, FontWeight.Bold)
                        PlanBar(r.percent, barColor)
                        if (r.state == BudgetState.NEAR) Label("باقي " + UiText.amount(r.remaining, b.c), D.OnVariant, 13.sp)
                        if (b.c == Cur.LBP && data.rate > 0L) Label("≈ " + UiText.amount(Finance.usdCents(b.limit, data.rate), Cur.USD) + " " + rateLine(data), D.OnVariant, 13.sp)
                    }
                }
                if (rows.isEmpty()) Label("حدّد سقفاً شهرياً لكل فئة مصروف، وسنحذّرك قبل بلوغه.", D.OnVariant, 14.sp)
                DashedAdd("+ ميزانية جديدة", "add-budget") { editing = "" }
            }
        }
        val e = editing
        if (e != null) BudgetSheet(data, data.budgets.firstOrNull { it.id == e }, newId, onClose = { editing = null }, onSave = { next -> editing = null; onSave(next) })
    }
}

@Composable
private fun BudgetSheet(data: LedgerData, existing: Budget?, newId: () -> String, onClose: () -> Unit, onSave: (LedgerData) -> Unit) {
    val choices = Cats.groups(TxKind.EXPENSE, data.cats).flatMap { g -> listOf(CatNode(g.id, g.name, g.icon, emptyList())) + g.subs.filter { it.first != g.id }.map { CatNode(it.first, it.second, g.icon, emptyList()) } }
    val free = choices.filter { g -> data.budgets.none { it.cat == g.id && it.id != existing?.id } }
    var cat by remember { mutableStateOf(existing?.cat ?: free.firstOrNull()?.id ?: "") }
    var cur by remember { mutableStateOf(existing?.c ?: Cur.USD) }
    var amount by remember { mutableStateOf(existing?.let { Calc.fromMinor(it.limit, it.c) } ?: "") }
    var error by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onClose))
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().testTag("budget-sheet").background(D.Surface).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Label(if (existing == null) "إضافة ميزانية" else "تعديل الميزانية", D.OnSurface, 22.sp, FontWeight.ExtraBold)
                Label("اختر الفئة", D.OnVariant, 14.sp, FontWeight.Bold)
                FlowRow(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()).testTag("budget-cats"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (if (existing != null) choices.filter { it.id == existing.cat } else free).forEach { g ->
                        val on = g.id == cat
                        Row(
                            Modifier.testTag("bcat-" + g.id).clip(RoundedCornerShape(50)).background(catColor(g.icon)).border(if (on) 4.dp else 2.dp, D.Edge, RoundedCornerShape(50))
                                .clickable { cat = g.id }.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) { CatIcon(g.icon, Color.White, 18.dp); Label(g.name, Color.White, 15.sp, FontWeight.ExtraBold) }
                    }
                }
                if (existing == null && free.isEmpty()) Label("كل الفئات لديها ميزانية.", D.OnVariant, 14.sp)
                Label("الحد الشهري", D.OnVariant, 14.sp, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Segment(listOf("$", "ل.ل"), if (cur == Cur.USD) 0 else 1, { if (existing == null) { cur = if (it == 0) Cur.USD else Cur.LBP; amount = "" } }, Modifier.width(110.dp))
                    TextBox(amount, { amount = Ledger.cleanTyping(it, cur); error = "" }, "0", Modifier.weight(1f).testTag("budget-amount"), keyboard = KeyboardType.Decimal, size = 28, transform = ThousandsTransform)
                }
                if (cur == Cur.LBP && data.rate > 0L) {
                    val v = if (amount.isBlank()) null else Ledger.parseAmount(amount, Cur.LBP)
                    if (v != null) Label("≈ " + UiText.amount(Finance.usdCents(v, data.rate), Cur.USD) + " " + rateLine(data), D.OnVariant, 13.sp)
                }
                if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.testTag("save-budget").weight(1f).height(52.dp).hard(D.Ink, shadow = 0.dp).clickable {
                        val v = Ledger.parseAmount(amount, cur)
                        if (cat.isEmpty()) error = "اختر فئة."
                        else if (v == null || v <= 0L) error = "اكتب الحد الشهري."
                        else {
                            val b = Budget(existing?.id ?: newId(), cat, cur, v)
                            onSave(data.copy(budgets = if (existing == null) data.budgets + b else data.budgets.map { if (it.id == b.id) b else it }))
                        }
                    }, contentAlignment = Alignment.Center) { Label("حفظ", Theme.OnAccent, 17.sp, FontWeight.ExtraBold) }
                    Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Label("إلغاء", D.OnSurface, 17.sp, FontWeight.ExtraBold) }
                }
                if (existing != null) Label("حذف الميزانية", D.Red, 15.sp, FontWeight.Bold, Modifier.testTag("delete-budget").clickable { onSave(data.copy(budgets = data.budgets.filterNot { it.id == existing.id })) }.padding(8.dp))
            }
        }
    }
}

// ----- goals -----

private val GoalFill = listOf(Color(0xFF42553A) to Color.White, Color(0xFF33302D) to Color.White, Mustard to Color(0xFF1A1713))

@Composable
internal fun GoalsScreen(data: LedgerData, onBack: () -> Unit, onOpen: (String) -> Unit, onNew: () -> Unit) {
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("الأهداف", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            data.goals.forEachIndexed { i, g ->
                val (bg, fg) = GoalFill[i % GoalFill.size]
                val accent = if (bg == Mustard) D.Green else if (i % GoalFill.size == 1) Color(0xFFB5CC9E) else Mustard
                Column(Modifier.fillMaxWidth().testTag("goal-" + g.id).hard(bg).clickable { onOpen(g.id) }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Theme.Raised).border(2.dp, D.Edge, CircleShape), contentAlignment = Alignment.Center) { CatIcon(g.icon, D.Ink, 24.dp) }
                        Column(Modifier.weight(1f)) {
                            Label(g.name, fg, 20.sp, FontWeight.ExtraBold)
                            Label("تم جمع " + UiText.amount(Plans.saved(g), g.c) + " من " + UiText.amount(g.target, g.c), fg, 14.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LtrText(Plans.goalPercent(g).toString() + "%", fg, 16.sp, FontWeight.ExtraBold)
                        PlanBar(Plans.goalPercent(g), accent, Modifier.weight(1f))
                    }
                    Row {
                        Label("الهدف: " + Plans.dmy(g.date), fg, 13.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (data.goals.isEmpty()) Label("حدّد هدف ادخار (سيارة، سفر، طوارئ) وتابع تقدّمك.", D.OnVariant, 14.sp)
            DashedAdd("+ هدف جديد", "add-goal", onNew)
            rateLine(data)?.let { Label("المبالغ بالليرة تُحسب بسعر الصرف المكتوب " + Ledger.group(data.rate) + " ل.ل", D.OnVariant, 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

private fun arabicMonthOf(iso: String): String = if (Ledger.validDate(iso)) monthLabelOf(LocalDate.parse(iso)) else iso

/** Shows typed digits as HH:mm. */
internal object TimeTransform : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val d = text.text
        val out = StringBuilder()
        d.forEachIndexed { i, ch -> if (i == 2) out.append(':'); out.append(ch) }
        val map = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset + (if (offset > 2) 1 else 0)
            override fun transformedToOriginal(offset: Int): Int = (offset - (if (offset > 2) 1 else 0)).coerceIn(0, d.length)
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(out.toString()), map)
    }
}

@Composable
internal fun GoalForm(data: LedgerData, goalId: String?, today: () -> LocalDate, newId: () -> String, onBack: () -> Unit, onSave: (LedgerData) -> Unit) {
    val existing = data.goals.firstOrNull { it.id == goalId }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var icon by remember { mutableStateOf(existing?.icon ?: "star") }
    var cur by remember { mutableStateOf(existing?.c ?: Cur.USD) }
    var amount by remember { mutableStateOf(existing?.let { Calc.fromMinor(it.target, it.c) } ?: "") }
    var gdate by remember { mutableStateOf(existing?.date?.takeIf { Ledger.validDate(it) }?.let { LocalDate.parse(it) } ?: today().plusMonths(12).withDayOfMonth(1)) }
    var pickGDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
        ScreenHeader(if (existing == null) "هدف جديد" else "تعديل الهدف", onBack)
        Column(Modifier.padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Label("اسم الهدف", D.OnVariant, 14.sp, FontWeight.Bold)
            Box(Modifier.fillMaxWidth().hard(D.Low).padding(horizontal = 14.dp)) { TextBox(name, { name = it.take(40); error = "" }, "سيارة، سفر، طوارئ...", Modifier.fillMaxWidth().padding(vertical = 14.dp).testTag("goal-name")) }
            Label("الأيقونة", D.OnVariant, 14.sp, FontWeight.Bold)
            IconPicker(icon) { icon = it }
            Label("المبلغ المطلوب", D.OnVariant, 14.sp, FontWeight.Bold)
            Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Segment(listOf("$", "ل.ل"), if (cur == Cur.USD) 0 else 1, { if (existing == null || existing.contribs.isEmpty()) { cur = if (it == 0) Cur.USD else Cur.LBP; amount = "" } }, Modifier.width(110.dp))
                TextBox(amount, { amount = Ledger.cleanTyping(it, cur); error = "" }, "0", Modifier.weight(1f).testTag("goal-amount"), keyboard = KeyboardType.Decimal, size = 28, transform = ThousandsTransform)
            }
            Label("تاريخ الهدف", D.OnVariant, 14.sp, FontWeight.Bold)
            Box(Modifier.fillMaxWidth().hard(D.Low).clickable { pickGDate = true }.padding(horizontal = 14.dp, vertical = 14.dp).testTag("goal-date")) { Label(Plans.dmy(gdate.toString()), D.OnSurface, 22.sp, FontWeight.Bold) }
            if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.testTag("save-goal").weight(1f).height(52.dp).hard(D.Ink, shadow = 0.dp).clickable {
                    val v = Ledger.parseAmount(amount, cur)
                    val date: LocalDate? = gdate
                    if (name.isBlank()) error = "اكتب اسم الهدف."
                    else if (date == null) error = "اكتب التاريخ كامل: يوم/شهر/سنة."
                    else if (v == null || v <= 0L) error = "اكتب المبلغ المطلوب."
                    else {
                        val g = Goal(existing?.id ?: newId(), name.trim().take(40), icon, cur, v, date.toString(), existing?.contribs ?: emptyList())
                        onSave(data.copy(goals = if (existing == null) data.goals + g else data.goals.map { if (it.id == g.id) g else it }))
                    }
                }, contentAlignment = Alignment.Center) { Label("حفظ", Theme.OnAccent, 17.sp, FontWeight.ExtraBold) }
                Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onBack), contentAlignment = Alignment.Center) { Label("إلغاء", D.OnSurface, 17.sp, FontWeight.ExtraBold) }
            }
            if (existing != null) Label("حذف الهدف", D.Red, 15.sp, FontWeight.Bold, Modifier.clickable { confirmDelete = true }.padding(8.dp))
        }
    }
    if (pickGDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = gdate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2100)
        DatePickerDialog(
            onDismissRequest = { pickGDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { gdate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickGDate = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { pickGDate = false }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف " + existing.name + "؟") },
            text = { Text(if (existing.contribs.any { it.lk }) "ستُحذف المساهمات، وستعود المبالغ المضافة إلى حساباتها." else "ستُحذف المساهمات المسجّلة. أرصدة الحسابات لن تتغيّر.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(Plans.deleteGoal(data, existing.id)) }) { Text("حذف", color = D.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
internal fun GoalDetail(data: LedgerData, goalId: String, today: () -> LocalDate, newId: () -> String, onBack: () -> Unit, onEdit: () -> Unit, onSave: (LedgerData) -> Unit) {
    val g = data.goals.firstOrNull { it.id == goalId }
    var adding by remember { mutableStateOf(false) }
    var delCid by remember { mutableStateOf("") }
    if (g == null) { Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding()) { ScreenHeader("الهدف", onBack) }; return }
    val now = today()
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("تفاصيل الهدف", onBack) { IconBox(onEdit, tag = "edit-goal") { PencilIcon() } }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.fillMaxWidth().hard(D.Low).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundIcon(g.icon, 46.dp)
                        Label(g.name, D.OnSurface, 24.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                        Box(Modifier.clip(RoundedCornerShape(50)).background(D.Surface).border(2.dp, D.Edge, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp)) { LtrText(Plans.dmy(g.date), D.OnSurface, 13.sp, FontWeight.ExtraBold) }
                    }
                    val pct = Plans.goalPercent(g)
                    Box(Modifier.size(180.dp).testTag("goal-ring"), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = 26.dp.toPx()
                            val inset = stroke / 2f
                            drawArc(D.Container, -90f, 360f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                            drawArc(D.Green, -90f, 360f * pct / 100f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                            drawCircle(D.Edge, size.width / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                            drawCircle(D.Edge, size.width / 2f - stroke, style = Stroke(2.dp.toPx()))
                        }
                        LtrText("$pct%", D.Ink, 34.sp, FontWeight.ExtraBold)
                    }
                    Label("تم جمع " + UiText.amount(Plans.saved(g), g.c) + " من " + UiText.amount(g.target, g.c), D.OnSurface, 17.sp, FontWeight.ExtraBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).hard(if (Theme.dark) Color(0xFF45282A) else Color(0xFFFFD9D2), shadow = 0.dp).padding(12.dp)) { Label("باقي", D.Red, 13.sp); Label(UiText.amount(Plans.remaining(g), g.c), D.Ink, 20.sp, FontWeight.ExtraBold) }
                        Column(Modifier.weight(1f).hard(if (Theme.dark) Color(0xFF2B3926) else Color(0xFFD4E7C5), shadow = 0.dp).padding(12.dp)) { Label("المطلوب شهرياً", D.Green, 13.sp); Label(UiText.amount(Plans.perMonth(g, now), g.c), D.Ink, 20.sp, FontWeight.ExtraBold) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Label("المساهمات", D.OnSurface, 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                    Label(g.contribs.size.toString(), D.OnVariant, 14.sp, FontWeight.Bold)
                }
                if (g.contribs.isEmpty()) Label("لا توجد مساهمات بعد. اضغط إضافة مبلغ.", D.OnVariant, 14.sp)
                g.contribs.sortedByDescending { it.d }.forEach { c ->
                    val acc = data.accounts.firstOrNull { it.id == c.acc }
                    Row(Modifier.fillMaxWidth().hard(D.Low).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(accColor(data, c.acc)).border(2.dp, D.Edge, CircleShape), contentAlignment = Alignment.Center) { CatIcon("money", Color.White, 22.dp) }
                        Column(Modifier.weight(1f)) {
                            Label(acc?.name ?: "حساب محذوف", D.OnSurface, 17.sp, FontWeight.ExtraBold)
                            Label(arabicDate(c.d), D.OnVariant, 13.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            LtrText("+" + UiText.amount(c.a, c.c), D.Green, 17.sp, FontWeight.ExtraBold)
                            Plans.approxIn(c, g.c)?.let { LtrText("≈ " + UiText.amount(it, g.c), D.OnVariant, 12.sp) }
                        }
                        Label("حذف", D.Red, 12.sp, FontWeight.Bold, Modifier.testTag("del-" + c.id).clickable { if (c.lk) delCid = c.id else onSave(Plans.removeContribution(data, g.id, c.id)) }.padding(6.dp))
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp)) {
            Row(Modifier.testTag("add-contribution").clip(RoundedCornerShape(50)).background(D.Ink).clickable { adding = true }.padding(horizontal = 26.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlusGlyph(Theme.OnAccent, 22.dp); Label("إضافة مبلغ", Theme.OnAccent, 18.sp, FontWeight.ExtraBold)
            }
        }
        if (delCid.isNotEmpty()) {
            val c = g.contribs.firstOrNull { it.id == delCid }
            AlertDialog(
                onDismissRequest = { delCid = "" },
                title = { Text("حذف المساهمة؟") },
                text = { Text("المبلغ " + (c?.let { UiText.amount(it.a, it.c) } ?: "") + " يعود إلى حسابه.") },
                confirmButton = { TextButton(onClick = { val id = delCid; delCid = ""; onSave(Plans.removeContribution(data, g.id, id)) }) { Text("حذف", color = D.Red) } },
                dismissButton = { TextButton(onClick = { delCid = "" }) { Text("إلغاء") } },
            )
        }
        if (adding) ContributionSheet(data, g, now, newId, onClose = { adding = false }, onSave = { next -> adding = false; onSave(next) })
    }
}

@Composable
private fun ContributionSheet(data: LedgerData, g: Goal, now: LocalDate, newId: () -> String, onClose: () -> Unit, onSave: (LedgerData) -> Unit) {
    var acc by remember { mutableStateOf(data.accounts.firstOrNull()?.id ?: "") }
    var amount by remember { mutableStateOf("") }
    var cur by remember { mutableStateOf(g.c) }
    var error by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onClose))
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().testTag("contribution-sheet").background(D.Surface).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Label("إضافة مبلغ لـ " + g.name, D.OnSurface, 22.sp, FontWeight.ExtraBold)
                if (data.accounts.isEmpty()) Label("أضف حساباً أولاً.", D.OnVariant, 14.sp)
                else {
                    Label("من أي حساب", D.OnVariant, 14.sp, FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.accounts.forEach { a ->
                            val on = a.id == acc
                            Box(Modifier.clip(RoundedCornerShape(50)).background(accColor(data, a.id)).border(if (on) 4.dp else 2.dp, D.Edge, RoundedCornerShape(50)).clickable { acc = a.id }.padding(horizontal = 16.dp, vertical = 9.dp)) { Label(a.name, Color.White, 15.sp, FontWeight.ExtraBold) }
                        }
                    }
                }
                Label("المبلغ", D.OnVariant, 14.sp, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Segment(listOf("$", "ل.ل"), if (cur == Cur.USD) 0 else 1, { val n = if (it == 0) Cur.USD else Cur.LBP; if (n == g.c || data.rate > 0L) { cur = n; amount = "" } }, Modifier.width(110.dp).testTag("contribution-cur"))
                    TextBox(amount, { amount = Ledger.cleanTyping(it, cur); error = "" }, "0", Modifier.weight(1f).testTag("contribution-amount"), keyboard = KeyboardType.Decimal, size = 28, transform = ThousandsTransform)
                }
                if (cur != g.c) {
                    val pv = if (amount.isBlank()) null else Ledger.parseAmount(amount, cur)?.let { Plans.convert(it, cur, g.c, data.rate) }
                    if (pv != null) Label("≈ " + UiText.amount(pv, g.c) + " " + rateLine(data), D.OnVariant, 13.sp)
                } else if (data.rate <= 0L) Label("اكتب سعر الصرف لتتمكن من الإضافة بعملة أخرى.", D.OnVariant, 12.sp)
                Label("يُسحب المبلغ من الحساب المختار ويُسجَّل في حركاته. إذا حذفت المساهمة يعود.", D.OnVariant, 12.sp)
                if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.testTag("save-contribution").weight(1f).height(52.dp).hard(D.Ink, shadow = 0.dp).clickable {
                        val v = Ledger.parseAmount(amount, cur)
                        val counted = v?.let { Plans.convert(it, cur, g.c, data.rate) }
                        if (acc.isEmpty()) error = "اختر حساباً."
                        else if (v == null || v <= 0L || counted == null || counted <= 0L) error = "اكتب المبلغ."
                        else onSave(Plans.contribute(data, g.id, Contribution(newId(), acc, cur, v, now.toString(), counted, if (cur == g.c) 0L else data.rate), java.time.LocalTime.now().let { "%02d:%02d".format(it.hour, it.minute) }))
                    }, contentAlignment = Alignment.Center) { Label("حفظ", Theme.OnAccent, 17.sp, FontWeight.ExtraBold) }
                    Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Label("إلغاء", D.OnSurface, 17.sp, FontWeight.ExtraBold) }
                }
            }
        }
    }
}

// ----- reports (spending view) -----

@Composable
internal fun FinanceReportsScreen(data: LedgerData, today: () -> LocalDate, onBack: () -> Unit) {
    val now = today()
    var period by remember { mutableStateOf(0) }
    val months = Plans.monthKeys(now, intArrayOf(1, 3, 12)[period])
    val rows = Plans.expenseByCategory(data, months)
    val total = rows.sumOf { it.second }
    val shown = rows.take(4)
    val rest = rows.drop(4).sumOf { it.second }
    val parts = shown.map { (id, v) -> Triple(if (id.isEmpty()) "بدون فئة" else Cats.name(id, data.cats), v, catColor(Cats.icon(id, data.cats))) } +
        (if (rest > 0) listOf(Triple("غيرها", rest, Color(0xFF7D766E))) else emptyList())
    val flow = Plans.monthlyFlow(data, now, 6)
    val thisM = flow.last()
    val prevM = flow[flow.size - 2]
    val prevCats = Finance.expenseByCategory(data, prevM.first).toMap()
    val nowCats = Finance.expenseByCategory(data, thisM.first)
    val topRise = nowCats.map { (id, v) -> Triple(id, v - (prevCats[id] ?: 0L), prevCats[id] ?: 0L) }.filter { it.second > 0 }.maxByOrNull { it.second }
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("التقارير", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("هذا الشهر", "3 أشهر", "سنة").forEachIndexed { i, t ->
                    Box(Modifier.testTag("period-$i").weight(1f).height(46.dp).hard(if (i == period) D.GreenFill else Theme.Raised).clickable { period = i }, contentAlignment = Alignment.Center) {
                        Label(t, if (i == period) Color.White else D.OnSurface, 16.sp, FontWeight.ExtraBold)
                    }
                }
            }
            Card(padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Label("هيكل المصاريف", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                    if (total <= 0L) Label("لا توجد مصاريف في هذه الفترة.", D.OnVariant, 14.sp)
                    else {
                        Box(Modifier.size(170.dp).align(Alignment.CenterHorizontally).testTag("report-donut"), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = 30.dp.toPx()
                                val inset = stroke / 2f
                                var start = -90f
                                parts.forEach { (_, v, col) ->
                                    val sweep = 360f * v / total
                                    drawArc(col, start, sweep, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                                    drawArc(D.Edge, start, 1.6f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                                    start += sweep
                                }
                                drawCircle(D.Edge, size.width / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                                drawCircle(D.Edge, size.width / 2f - stroke, style = Stroke(2.dp.toPx()))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                LtrText(UiText.amount((total + 50L) / 100L * 100L, Cur.USD), D.Ink, 20.sp, FontWeight.ExtraBold)
                                Label("المجموع", D.OnVariant, 12.sp)
                            }
                        }
                        parts.forEach { (name, v, col) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(col).border(1.5.dp, D.Edge, RoundedCornerShape(4.dp)))
                                Label(name, D.OnSurface, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                LtrText(UiText.amount((v + 50L) / 100L * 100L, Cur.USD), D.OnVariant, 13.sp)
                                LtrText((if (v * 100 / total == 0L) "<1" else (v * 100 / total).toString()) + "%", D.OnSurface, 14.sp, FontWeight.ExtraBold, Modifier.width(44.dp))
                            }
                        }
                    }
                }
            }
            Card(padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Label("الدخل مقابل المصروف", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(14.dp).background(D.Green).border(1.5.dp, D.Edge)); Label("الدخل", D.OnSurface, 13.sp) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(14.dp).background(Color(0xFFB5594C)).border(1.5.dp, D.Edge)); Label("المصروف", D.OnSurface, 13.sp) }
                    }
                    val maxV = flow.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1L)
                    Row(Modifier.fillMaxWidth().height(150.dp).testTag("flow-bars"), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                        flow.forEach { (_, inc, exp) ->
                            Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                                Box(Modifier.width(14.dp).fillMaxHeight((inc.toFloat() / maxV).coerceIn(0.02f, 1f)).background(D.Green).border(1.5.dp, D.Edge))
                                Box(Modifier.width(14.dp).fillMaxHeight((exp.toFloat() / maxV).coerceIn(0.02f, 1f)).background(Color(0xFFB5594C)).border(1.5.dp, D.Edge))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        flow.forEach { (k, _, _) -> Label(k.substring(5), D.OnVariant, 11.sp) }
                    }
                }
            }
            Card(padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Label("مقارنة بالشهر الماضي", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CompareCell("المصروف", Plans.change(thisM.third, prevM.third), up = Brick, down = D.Green, modifier = Modifier.weight(1f))
                        CompareCell("الدخل", Plans.change(thisM.second, prevM.second), up = D.Green, down = Brick, modifier = Modifier.weight(1f))
                    }
                    if (topRise != null) {
                        val (id, _, before) = topRise
                        val pct = if (before > 0) Plans.change(nowCats.first { it.first == id }.second, before) else null
                        Row(Modifier.fillMaxWidth().hard(D.Surface, shadow = 0.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoundCat(id, data, 36.dp)
                            Label("الفئة الأكثر ارتفاعاً: " + Cats.name(id, data.cats), D.OnSurface, 14.sp, FontWeight.SemiBold, Modifier.weight(1f))
                            if (pct != null) LtrText("+$pct%", Brick, 15.sp, FontWeight.ExtraBold)
                        }
                    }
                }
            }
            Label(if (data.rate > 0L) "المجموع بسعر " + Ledger.group(data.rate) + " ل.ل للدولار" else "بالدولار فقط. اكتب سعر الصرف لتدخل الليرة بالحساب.", D.OnVariant, 12.sp)
        }
    }
}

@Composable
private fun CompareCell(title: String, pct: Int?, up: Color, down: Color, modifier: Modifier) {
    Column(modifier.hard(D.Surface, shadow = 0.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(title, D.OnVariant, 13.sp)
        if (pct == null) LtrText("-", D.OnVariant, 24.sp, FontWeight.ExtraBold)
        else LtrText((if (pct > 0) "+" else "") + "$pct%", if (pct > 0) up else if (pct < 0) down else D.OnVariant, 24.sp, FontWeight.ExtraBold)
    }
}

// ----- recurring (1.12.0) -----

@Composable
internal fun RecurringScreen(data: LedgerData, today: () -> LocalDate, newId: () -> String, onBack: () -> Unit, onSave: (LedgerData) -> Unit) {
    var editing by remember { mutableStateOf<String?>(null) } // "" = new, else rule id
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("المتكررة", onBack)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                data.recurring.forEach { r ->
                    val income = r.kind == TxKind.INCOME
                    val title = if (r.n.isNotBlank()) r.n else Cats.name(r.cat, data.cats)
                    Column(Modifier.fillMaxWidth().testTag("rec-" + r.id).hard(D.Low).clickable { editing = r.id }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RoundCat(r.cat, data, 44.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Label(title, D.OnSurface, 18.sp, FontWeight.ExtraBold)
                                Label(data.accounts.firstOrNull { it.id == r.acc }?.name ?: "", D.OnVariant, 13.sp)
                            }
                            Label((if (income) "+" else "-") + UiText.amount(r.a, r.c), if (income) D.Green else D.Red, 18.sp, FontWeight.ExtraBold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(Recurrence.when_(r), D.OnSurface, 14.sp, FontWeight.Bold, Modifier.weight(1f))
                            if (r.on) Label("القادم: " + Plans.dmy(r.next), D.OnVariant, 13.sp) else Pill("متوقف", Mustard, D.Ink)
                        }
                    }
                }
                if (data.recurring.isEmpty()) Label("الإيجار، الراتب، الاشتراكات: سجّلها مرة وستُنزل تلقائياً في موعدها كل شهر أو كل أسبوع.", D.OnVariant, 14.sp)
                if (data.accounts.isEmpty()) Label("أضف حساباً أولاً.", D.OnVariant, 14.sp)
                else DashedAdd("+ حركة متكررة", "add-recurring") { editing = "" }
                Label("تُنزل الحركات عند فتح التطبيق. إذا لم تفتحه عدة أيام، تُنزل كلها بتواريخها.", D.OnVariant, 12.sp)
            }
        }
        val e = editing
        if (e != null) RecurringSheet(data, data.recurring.firstOrNull { it.id == e }, today, newId, onClose = { editing = null }, onSave = { next -> editing = null; onSave(next) })
    }
}

@Composable
private fun RecurringSheet(data: LedgerData, existing: Recurring?, today: () -> LocalDate, newId: () -> String, onClose: () -> Unit, onSave: (LedgerData) -> Unit) {
    var income by remember { mutableStateOf(existing?.kind == TxKind.INCOME) }
    var acc by remember { mutableStateOf(existing?.acc ?: data.accounts.firstOrNull()?.id ?: "") }
    var cur by remember { mutableStateOf(existing?.c ?: Cur.USD) }
    var amount by remember { mutableStateOf(existing?.let { Calc.fromMinor(it.a, it.c) } ?: "") }
    var cat by remember { mutableStateOf(existing?.cat ?: "") }
    var note by remember { mutableStateOf(existing?.n ?: "") }
    var weekly by remember { mutableStateOf(existing?.weekly ?: false) }
    var day by remember { mutableStateOf(existing?.day?.toString() ?: today().dayOfMonth.toString()) }
    var wday by remember { mutableStateOf(existing?.takeIf { it.weekly }?.day ?: today().dayOfWeek.value) }
    var on by remember { mutableStateOf(existing?.on ?: true) }
    var error by remember { mutableStateOf("") }
    val choices = Cats.groups(if (income) TxKind.INCOME else TxKind.EXPENSE, data.cats).flatMap { g -> listOf(CatNode(g.id, g.name, g.icon, emptyList())) + g.subs.filter { it.first != g.id }.map { CatNode(it.first, it.second, g.icon, emptyList()) } }
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onClose))
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().testTag("recurring-sheet").background(D.Surface).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Label(if (existing == null) "حركة متكررة جديدة" else "تعديل الحركة المتكررة", D.OnSurface, 22.sp, FontWeight.ExtraBold)
                Segment(listOf("مصروف", "دخل"), if (income) 1 else 0, { income = it == 1; cat = "" }, Modifier.fillMaxWidth().testTag("rec-kind"))
                Label("المبلغ", D.OnVariant, 14.sp, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Segment(listOf("$", "ل.ل"), if (cur == Cur.USD) 0 else 1, { cur = if (it == 0) Cur.USD else Cur.LBP; amount = "" }, Modifier.width(110.dp))
                    TextBox(amount, { amount = Ledger.cleanTyping(it, cur); error = "" }, "0", Modifier.weight(1f).testTag("rec-amount"), keyboard = KeyboardType.Decimal, size = 28, transform = ThousandsTransform)
                }
                Label("الحساب", D.OnVariant, 14.sp, FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.accounts.forEach { a -> SmallChip(a.name, a.id == acc) { acc = a.id } }
                }
                Label("الفئة", D.OnVariant, 14.sp, FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { g ->
                        val sel = g.id == cat
                        Row(
                            Modifier.testTag("rcat-" + g.id).clip(RoundedCornerShape(50)).background(catColor(g.icon)).border(if (sel) 4.dp else 2.dp, D.Edge, RoundedCornerShape(50))
                                .clickable { cat = if (sel) "" else g.id }.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) { CatIcon(g.icon, Color.White, 18.dp); Label(g.name, Color.White, 15.sp, FontWeight.ExtraBold) }
                    }
                }
                Label("الاسم (اختياري)، مثلاً إيجار البيت", D.OnVariant, 14.sp, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp)) { TextBox(note, { note = it.take(200) }, "", Modifier.fillMaxWidth().testTag("rec-note"), size = 17) }
                Label("كل كم", D.OnVariant, 14.sp, FontWeight.Bold)
                Segment(listOf("كل شهر", "كل أسبوع"), if (weekly) 1 else 0, { weekly = it == 1; error = "" }, Modifier.fillMaxWidth().testTag("rec-freq"))
                if (weekly) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Recurrence.WEEKDAYS.forEachIndexed { i, n -> SmallChip(n, wday == i + 1) { wday = i + 1 } }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("يوم", D.OnSurface, 16.sp, FontWeight.Bold)
                        TextBox(day, { day = it.filter { ch -> ch in '0'..'9' }.take(2); error = "" }, "1", Modifier.weight(1f).testTag("rec-day"), keyboard = KeyboardType.Number, size = 22)
                    }
                    Label("في الشهر القصير يُنزل في آخر يوم منه.", D.OnVariant, 12.sp)
                }
                if (existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("مفعّلة", D.OnSurface, 16.sp, FontWeight.Bold, Modifier.weight(1f))
                        Segment(listOf("نعم", "متوقفة"), if (on) 0 else 1, { on = it == 0 }, Modifier.width(150.dp).testTag("rec-on"))
                    }
                }
                if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.testTag("save-recurring").weight(1f).height(52.dp).hard(D.Ink, shadow = 0.dp).clickable {
                        val v = Ledger.parseAmount(amount, cur)
                        val d = if (weekly) wday else day.toIntOrNull() ?: 0
                        if (v == null || v <= 0L) error = "اكتب المبلغ."
                        else if (acc.isEmpty() || data.accounts.none { it.id == acc }) error = "اختر حساباً."
                        else if (!Recurrence.validDay(weekly, d)) error = "اكتب يوماً من 1 إلى 31."
                        else {
                            val t = today()
                            val same = existing != null && existing.weekly == weekly && existing.day == d
                            // A rule that is edited keeps its next date unless the day changed; a resumed rule starts from today, never back-filling the pause.
                            val next = if (existing != null && same && existing.on == on || existing != null && same && !on) existing.next
                            else Recurrence.firstOnOrAfter(weekly, d, t).toString()
                            val r = Recurring(existing?.id ?: newId(), if (income) TxKind.INCOME else TxKind.EXPENSE, acc, cur, v, cat, note.trim(), weekly, d, next, on)
                            onSave(data.copy(recurring = if (existing == null) data.recurring + r else data.recurring.map { if (it.id == r.id) r else it }))
                        }
                    }, contentAlignment = Alignment.Center) { Label("حفظ", Theme.OnAccent, 17.sp, FontWeight.ExtraBold) }
                    Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Label("إلغاء", D.OnSurface, 17.sp, FontWeight.ExtraBold) }
                }
                if (existing != null) {
                    Label("حذف (الحركات التي نزلت تبقى)", D.Red, 15.sp, FontWeight.Bold, Modifier.testTag("delete-recurring").clickable { onSave(data.copy(recurring = data.recurring.filterNot { it.id == existing.id })) }.padding(8.dp))
                }
            }
        }
    }
}
