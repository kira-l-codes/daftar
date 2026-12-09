@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/** Colors and sizes of the home dashboard, copied from the approved Stitch screen "الرئيسية - لوحة الديون". */
internal object D {
    val Surface: Color get() = Palette.Bg
    val Low: Color get() = Palette.Card
    val Container: Color get() = if (Theme.dark) Color(0xFF2B2620) else Color(0xFFF0E6DA)
    val Outline: Color get() = if (Theme.dark) Color(0xFF3F372E) else Color(0xFFD2C5B3)
    val Ink: Color get() = Palette.Ink
    val OnSurface: Color get() = Palette.Ink
    val OnVariant: Color get() = if (Theme.dark) Color(0xFFC9BEAE) else Color(0xFF4F473D)
    /** Green and red as text, lines and chart marks. Light on dark in dark mode. */
    val Green: Color get() = Palette.Green
    val Red: Color get() = Palette.Red
    /** Green and red as solid fills that carry white text. The same in both looks. */
    val GreenFill: Color get() = Color(0xFF4D6540)
    val RedFill: Color get() = Color(0xFFA23C2B)
    val Track: Color get() = if (Theme.dark) Color(0xFF332D26) else Color(0xFFE5DCCD)
    val Edge: Color get() = Theme.Edge
    val Radius = 2.dp
    val Cell = RoundedCornerShape(10.dp)
    val Avatar = RoundedCornerShape(14.dp)
}


/** The look: flat colour, a 2dp ink outline and a small hard offset shadow, like a paper cut-out. */
internal fun Modifier.hard(fill: Color = D.Low, shadow: Dp = 3.dp, radius: Dp = 10.dp, thick: Dp = 2.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .drawBehind { if (shadow.value > 0f) drawRoundRect(D.Edge, topLeft = Offset(shadow.toPx(), shadow.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx())) }
        .clip(shape).background(fill).border(thick, D.Edge, shape)
}

internal fun tone(balance: Long): Color = if (balance > 0) D.Green else if (balance < 0) D.Red else D.OnVariant

/** Always read left to right, like the design's dir="ltr" numbers. */
@Composable
internal fun LtrText(text: String, color: Color, size: TextUnit, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, maxLines: Int = 1) {
    // A long amount (hundreds of millions of lira) shrinks until it fits instead of losing its currency mark to the clip.
    var fit by remember(text, size) { mutableStateOf(1f) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text, color = color, fontFamily = Display, fontSize = size * fit, fontWeight = weight, maxLines = maxLines, softWrap = false, overflow = TextOverflow.Clip, modifier = modifier,
            onTextLayout = { if (it.hasVisualOverflow && fit > 0.5f) fit *= 0.9f },
        )
    }
}

@Composable
internal fun Label(text: String, color: Color, size: TextUnit, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) {
    Text(text, color = color, fontFamily = Display, fontSize = size, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/** "+$120" / "-$210" / "$0". */
internal fun signedAmount(net: Long, cur: Cur): String = (if (net < 0) "-" else if (net > 0) "+" else "") + UiText.amount(Math.abs(net), cur)

@Composable
internal fun Card(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().hard(D.Low).padding(padding)) { content() }
}

@Composable
internal fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(D.Outline))
}

// ---------- header icons: an open book and a gear, drawn here so no icon library is needed ----------

@Composable
internal fun BookIcon() {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val st = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = D.OnVariant
        drawRoundRect(c, topLeft = Offset(4f * u, 3.5f * u), size = Size(16f * u, 17f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * u), style = st)
        drawLine(c, Offset(8.5f * u, 3.5f * u), Offset(8.5f * u, 20.5f * u), strokeWidth = 1.8f * u)
        drawLine(c, Offset(11.5f * u, 8f * u), Offset(16.5f * u, 8f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(11.5f * u, 11.5f * u), Offset(16.5f * u, 11.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    }
}

@Composable
internal fun GearIcon() {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val c = D.OnVariant
        val mid = Offset(12f * u, 12f * u)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val dx = Math.cos(a).toFloat()
            val dy = Math.sin(a).toFloat()
            drawLine(c, Offset(mid.x + dx * 6.4f * u, mid.y + dy * 6.4f * u), Offset(mid.x + dx * 9.6f * u, mid.y + dy * 9.6f * u), strokeWidth = 3.2f * u, cap = StrokeCap.Butt)
        }
        drawCircle(c, radius = 7.2f * u, center = mid, style = Stroke(width = 2.4f * u))
        drawCircle(c, radius = 2.6f * u, center = mid, style = Stroke(width = 1.8f * u))
    }
}

// ---------- home ----------

private enum class PeopleFilter { ALL, OWED, OWE }

private val CardGreen: Color get() = if (Theme.dark) Color(0xFF2B3926) else Color(0xFFD6E8C4)
private val CardRed: Color get() = if (Theme.dark) Color(0xFF45282A) else Color(0xFFFFD9D4)
private val CardAmber: Color get() = if (Theme.dark) Color(0xFF473A1C) else Color(0xFFFFDFA0)
private val CardPlain: Color get() = if (Theme.dark) Color(0xFF241F1B) else Color(0xFFFFF9F5)
private val TagGreen = Color(0xFF5B7048)
private val TagRed = Color(0xFF9E3B2B)
private val TagAmber = Color(0xFF7A5200)
private val TagPlain: Color get() = if (Theme.dark) Color(0xFF3A342D) else Color(0xFFE8E2DC)

internal fun dueText(days: Int): String = when { days < 0 -> "متأخر " + (-days) + " يوم"; days == 0 -> "اليوم"; days == 1 -> "غداً"; else -> "بعد " + days + " أيام" }

@Composable
internal fun HomeScreen(
    data: LedgerData, cur: Cur?, onCur: (Cur) -> Unit,
    onOpen: (String) -> Unit, onAdd: () -> Unit, onMenu: () -> Unit, onReports: () -> Unit, onBack: () -> Unit,
    banner: ReleaseInfo?, onUpdate: () -> Unit, onLater: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, today: () -> LocalDate,
) {
    val shownCur = cur ?: Cur.USD
    var filter by remember { mutableStateOf(PeopleFilter.ALL) }
    var q by remember { mutableStateOf("") }
    val ids = Ledger.order(data.people, data.entries, "", null, SortBy.DATE)
    val byId = data.people.associateBy { it.id }
    val rows = ids.mapNotNull { byId[it] }.filter { p ->
        val mine = data.entries.filter { it.p == p.id && it.c == shownCur }
        val b = Ledger.balance(data.entries, p.id, shownCur)
        Ledger.nameMatches(p.name, q) && mine.isNotEmpty() && when (filter) { PeopleFilter.ALL -> true; PeopleFilter.OWED -> b > 0; PeopleFilter.OWE -> b < 0 }
    }

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack), contentAlignment = Alignment.Center) { ArrowIcon() }
                }
                Text("الأشخاص والديون", color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onReports), contentAlignment = Alignment.Center) { BookIcon() }
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { GearIcon() }
                }
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            LazyColumn(
                Modifier.fillMaxSize().testTag("people-list"),
                contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (banner != null) item { UpdateBanner(banner, onUpdate, onLater) }
                backupWarning(lastBackupMs, backupRemind, data.entries.isNotEmpty(), today)?.let { text -> item { Label(text, D.Red, 12.sp) } }
                item { TotalsStrip(data) }
                item {
                    Row(Modifier.fillMaxWidth().height(48.dp).hard(Theme.Raised, shadow = 2.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchIcon()
                        TextBox(q, { q = it.take(40) }, "ابحث بالاسم", Modifier.weight(1f).testTag("people-search"), size = 15)
                        if (q.isNotEmpty()) Box(Modifier.testTag("people-search-clear").size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable { q = "" }, contentAlignment = Alignment.Center) {
                            Glyph(14.dp, D.OnVariant) { u, c, w -> line(c, w * 1.4f, u, 5f, 5f, 19f, 19f); line(c, w * 1.4f, u, 19f, 5f, 5f, 19f) }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).hard(CardPlain, shadow = 2.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(PeopleFilter.ALL to "الكل", PeopleFilter.OWED to "لي", PeopleFilter.OWE to "عليّ").forEach { (f, label) ->
                                val on = f == filter
                                Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) D.Ink else Color.Transparent).clickable { filter = f }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Label(label, if (on) Theme.OnAccent else D.OnVariant, 14.sp, FontWeight.Bold)
                                }
                            }
                        }
                        Row(Modifier.hard(CardPlain, shadow = 2.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(Cur.USD to "$", Cur.LBP to "ل.ل").forEach { (c, label) ->
                                val on = c == shownCur
                                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) CardAmber else Color.Transparent).then(if (on) Modifier.border(1.5.dp, D.Edge, RoundedCornerShape(8.dp)) else Modifier).clickable { onCur(c) }.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Label(label, D.Ink, 14.sp, FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                if (rows.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(if (data.people.isEmpty()) "الدفتر فارغ" else if (q.isNotBlank()) "لا يوجد شخص بهذا الاسم" else "لا توجد نتائج", D.OnSurface, 20.sp, FontWeight.Bold)
                        Text(if (data.people.isEmpty()) "اضغط + لتسجيل أول مبلغ." else "جرّب فلتراً آخر أو العملة الأخرى.", color = D.OnVariant, fontFamily = Display, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                items(rows.size) { i -> PersonCard(rows[i], data.entries, shownCur, today()) { onOpen(rows[i].id) } }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)) {
            Box(
                Modifier.testTag("add-debt-fab").size(68.dp).clip(RoundedCornerShape(34.dp)).background(D.Ink).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Text("+", color = Theme.OnAccent, fontFamily = Display, fontSize = 36.sp, fontWeight = FontWeight.Light) }
        }
    }
}

@Composable
private fun TotalsStrip(data: LedgerData) {
    val tot = Cur.entries.associateWith { Ledger.totals(data.entries, it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        TotalBox("لي عند الناس", Cur.entries.associateWith { tot.getValue(it).owed }, CardGreen, D.Green, down = true, Modifier.weight(1f))
        TotalBox("عليّ للناس", Cur.entries.associateWith { tot.getValue(it).owe }, CardRed, D.Red, down = false, Modifier.weight(1f))
    }
}

@Composable
private fun TotalBox(title: String, amounts: Map<Cur, Long>, fill: Color, ink: Color, down: Boolean, modifier: Modifier) {
    Column(modifier.hard(fill).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Label(title, ink, 13.sp, FontWeight.Medium)
            Canvas(Modifier.size(16.dp)) {
                val u = size.width / 16f
                val st = 1.8f * u
                drawLine(ink, Offset(8f * u, 2f * u), Offset(8f * u, 14f * u), strokeWidth = st, cap = StrokeCap.Round)
                val tip = if (down) 14f else 2f
                val back = if (down) 9f else 7f
                drawLine(ink, Offset(8f * u, tip * u), Offset(3.5f * u, back * u), strokeWidth = st, cap = StrokeCap.Round)
                drawLine(ink, Offset(8f * u, tip * u), Offset(12.5f * u, back * u), strokeWidth = st, cap = StrokeCap.Round)
            }
        }
        LtrText(UiText.amount(amounts.getValue(Cur.USD), Cur.USD), D.Ink, 22.sp, FontWeight.ExtraBold)
        LtrText(UiText.amount(amounts.getValue(Cur.LBP), Cur.LBP), ink, 13.sp, FontWeight.Bold)
    }
}

@Composable
private fun PersonCard(p: Person, entries: List<Entry>, cur: Cur, now: LocalDate, onClick: () -> Unit) {
    val b = Ledger.balance(entries, p.id, cur)
    val settled = b == 0L
    val fill = when { settled -> CardPlain; b < 0 -> CardRed; cur == Cur.LBP -> CardAmber; else -> CardGreen }
    val tag = when { settled -> TagPlain; b < 0 -> TagRed; cur == Cur.LBP -> TagAmber; else -> TagGreen }
    val text = when { settled -> D.Ink; b < 0 -> D.Red; cur == Cur.LBP -> Theme.AmberText; else -> D.Green }
    val dueEntry = entries.filter { it.p == p.id && it.due.isNotEmpty() && Ledger.validDate(it.due) && Ledger.balance(entries, p.id, it.c) != 0L }.minWithOrNull(compareBy({ it.due }, { it.dueTm }))
    val due = dueEntry?.due
    Row(Modifier.fillMaxWidth().hard(fill).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(tag).border(2.dp, D.Edge, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Label(p.name.trim().take(1), if (settled) D.Ink else Color.White, 22.sp, FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(p.name, D.Ink, 19.sp, FontWeight.ExtraBold, Modifier.weight(1f, fill = false))
            }
            // The due badge sits on the second line so a long amount never squeezes the name into "…".
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(if (settled) "حساب مغلق" else if (b > 0) "لي عنده" else "له عندي", text, 14.sp, FontWeight.Medium)
                if (due != null && !settled) {
                    val days = (LocalDate.parse(due).toEpochDay() - now.toEpochDay()).toInt()
                    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(CardAmber).border(1.5.dp, D.Edge, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Label(dueText(days) + (if (dueEntry != null && dueEntry.dueTm.isNotEmpty()) " · " + TimeFmt.show(dueEntry.dueTm) else ""), if (days < 0) D.Red else D.Ink, 12.sp, FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (settled) Box(Modifier.clip(RoundedCornerShape(6.dp)).background(TagPlain).border(1.5.dp, D.Edge, RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 5.dp)) {
            Label("مسدّد", D.Ink, 14.sp, FontWeight.ExtraBold)
        } else LtrText(UiText.amount(Math.abs(b), cur), text, if (cur == Cur.USD) 22.sp else 18.sp, FontWeight.ExtraBold)
    }
}

/** The design has no backup line. A red line shows only when a backup is overdue, so the reminder setting in the menu keeps working. */
internal fun backupWarning(lastBackupMs: Long, remind: Boolean, hasEntries: Boolean, today: () -> LocalDate): String? {
    if (!remind || !hasEntries) return null
    val days = if (lastBackupMs <= 0L) -1 else ((today().toEpochDay() - java.time.Instant.ofEpochMilli(lastBackupMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).toInt()).coerceAtLeast(0)
    if (days in 0..7) return null
    return if (days < 0) "لا توجد نسخة احتياطية بعد" else "آخر نسخة احتياطية: " + Ledger.backupAgeText(days)
}

@Composable
internal fun CardHeader(title: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Label(title, D.OnSurface, 18.sp, FontWeight.SemiBold, Modifier.weight(1f))
        trailing()
    }
    Rule()
}

@Composable
internal fun CurToggle(cur: Cur, modifier: Modifier = Modifier, onCur: (Cur) -> Unit) {
    Row(modifier.hard(D.Surface).padding(2.dp)) {
        listOf(Cur.USD to "$", Cur.LBP to "ل.ل").forEach { (c, label) ->
            val on = c == cur
            Box(Modifier.clip(D.Cell).background(if (on) D.Ink else Color.Transparent).clickable { onCur(c) }.padding(horizontal = 10.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                Label(label, if (on) Theme.OnAccent else D.OnVariant, 12.sp, FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun ChartCard(data: LedgerData, cur: Cur, selected: String?, range: ChartRange, onRange: (ChartRange) -> Unit, today: () -> LocalDate, onCur: ((Cur) -> Unit)? = null) {
    val series = Ledger.balanceSeries(data.entries, selected?.let { setOf(it) }, cur, today(), range)
    val labels = when (range) {
        ChartRange.MONTH -> listOf("الأسبوع 1", "الأسبوع 2", "الأسبوع 3", "الأسبوع 4")
        ChartRange.THREE_MONTHS -> listOf("الشهر 1", "الشهر 2", "الشهر 3")
        ChartRange.YEAR -> listOf("الربع 1", "الربع 2", "الربع 3", "الربع 4")
    }
    val last = series.last()
    val lastColor = if (last < 0) D.Red else D.Green
    Card {
        Column {
            val chips: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(ChartRange.MONTH to "شهر", ChartRange.THREE_MONTHS to "3 أشهر", ChartRange.YEAR to "سنة").forEach { (r, label) ->
                        val on = r == range
                        Box(
                            Modifier.clip(D.Cell).background(if (on) D.Ink else D.Surface).then(if (on) Modifier else Modifier.border(1.dp, D.Outline, D.Cell)).clickable { onRange(r) }.padding(horizontal = 10.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) { Label(label, if (on) Theme.OnAccent else D.OnVariant, 11.sp, FontWeight.Medium) }
                    }
                }
            }
            if (onCur == null) CardHeader("تطور الرصيد (" + cur.symbol + ")") { chips() }
            else {
                // Person screen: the title row carries the currency toggle, the period chips sit under it.
                CardHeader("تطور الرصيد") { CurToggle(cur, onCur = onCur) }
                Spacer(Modifier.height(12.dp))
                chips()
            }
            Spacer(Modifier.height(16.dp))
            Canvas(Modifier.fillMaxWidth().height(128.dp)) {
                // The design's 320 x 120 drawing, scaled to fit and centered, time running left to right.
                val k = minOf(size.width / 320f, size.height / 120f)
                val ox = (size.width - 320f * k) / 2f
                val oy = (size.height - 120f * k) / 2f
                fun px(x: Float) = ox + x * k
                fun py(y: Float) = oy + y * k
                val dash = PathEffect.dashPathEffect(floatArrayOf(2f * k, 3f * k))
                listOf(20f, 50f, 80f).forEach { y -> drawLine(D.Outline, Offset(px(0f), py(y)), Offset(px(320f), py(y)), strokeWidth = k, pathEffect = dash) }
                drawLine(D.Outline, Offset(px(0f), py(108f)), Offset(px(320f), py(108f)), strokeWidth = k)
                val lo = series.min()
                val hi = series.max()
                val ys = series.map { v -> if (hi == lo) 57f else 88f - (v - lo).toFloat() / (hi - lo).toFloat() * 62f }
                val xs = series.indices.map { 10f + it * 60f }
                for (i in 0 until series.size - 1) drawLine(D.Ink, Offset(px(xs[i]), py(ys[i])), Offset(px(xs[i + 1]), py(ys[i + 1])), strokeWidth = 2f * k, cap = StrokeCap.Round)
                series.indices.forEach { i ->
                    val c = Offset(px(xs[i]), py(ys[i]))
                    if (i == series.size - 1) drawCircle(lastColor, radius = 3.5f * k, center = c)
                    else { drawCircle(D.Surface, radius = 3f * k, center = c); drawCircle(D.Ink, radius = 3f * k, center = c, style = Stroke(width = 2f * k)) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEach { Label(it, D.OnVariant, 11.sp, FontWeight.Medium) }
            }
        }
    }
}

