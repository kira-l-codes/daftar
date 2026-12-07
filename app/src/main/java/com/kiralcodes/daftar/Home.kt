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
    val Surface = Color(0xFFFCF7F1)
    val Low = Color(0xFFFAF3EC)
    val Container = Color(0xFFF0E6DA)
    val Outline = Color(0xFFD2C5B3)
    val Ink = Color(0xFF1A1713)
    val OnSurface = Color(0xFF1A1713)
    val OnVariant = Color(0xFF4F473D)
    val Green = Color(0xFF4D6540)
    val Red = Color(0xFFA23C2B)
    val Track = Color(0xFFE5DCCD)
    val Radius = 2.dp
    val Cell = RoundedCornerShape(10.dp)
    val Avatar = RoundedCornerShape(14.dp)
}

/** Donut colors. Owed to me: green first, then neutrals. I owe: reds. Everyone after the fourth person is one grey "others" slice. */
private val OwedColors = listOf(Color(0xFF2B6A4B), Color(0xFF4A4641), Color(0xFF7D766E), Color(0xFFA8A199))
private val OweColors = listOf(Color(0xFF83251A), Color(0xFFB5594C))
private val OthersColor = Color(0xFFCCC5BF)

/** The look: flat colour, a 2dp ink outline and a small hard offset shadow, like a paper cut-out. */
internal fun Modifier.hard(fill: Color = D.Low, shadow: Dp = 3.dp, radius: Dp = 10.dp, thick: Dp = 2.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .drawBehind { if (shadow.value > 0f) drawRoundRect(D.Ink, topLeft = Offset(shadow.toPx(), shadow.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx())) }
        .clip(shape).background(fill).border(thick, D.Ink, shape)
}

internal fun tone(balance: Long): Color = if (balance > 0) D.Green else if (balance < 0) D.Red else D.OnVariant

/** Always read left to right, like the design's dir="ltr" numbers. */
@Composable
internal fun LtrText(text: String, color: Color, size: TextUnit, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, maxLines: Int = 1) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(text, color = color, fontFamily = Display, fontSize = size, fontWeight = weight, maxLines = maxLines, softWrap = false, overflow = TextOverflow.Clip, modifier = modifier)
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

@Composable
internal fun HomeScreen(
    data: LedgerData, cur: Cur?, onCur: (Cur) -> Unit,
    onOpen: (String) -> Unit, onAdd: () -> Unit, onMenu: () -> Unit, onReports: () -> Unit, onBack: () -> Unit,
    banner: ReleaseInfo?, onUpdate: () -> Unit, onLater: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, today: () -> LocalDate,
) {
    val shownCur = cur ?: Cur.USD
    var selectedId by remember { mutableStateOf<String?>(null) }
    var range by remember { mutableStateOf(ChartRange.MONTH) }
    val ids = Ledger.order(data.people, data.entries, "", null, SortBy.DATE)
    val byId = data.people.associateBy { it.id }
    val selected = selectedId?.takeIf { it in byId }
    val listIds = if (selected != null) listOf(selected) else ids

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 1) Header: back to the new home, the title, then reports and settings
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack), contentAlignment = Alignment.Center) { ArrowIcon() }
                }
                Text("الديون", color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onReports), contentAlignment = Alignment.Center) { BookIcon() }
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { GearIcon() }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (banner != null) item { UpdateBanner(banner, onUpdate, onLater) }
                backupWarning(lastBackupMs, backupRemind, data.entries.isNotEmpty(), today)?.let { text -> item { Label(text, D.Red, 12.sp) } }
                // 2) People strip
                item { PeopleStrip(ids.mapNotNull { byId[it] }, data.entries, selected, onSelect = { selectedId = it }) }
                // 3) Currency cards
                item { CurrencyCards(data) }
                // 4) Donut
                item { DonutCard(data, shownCur, onCur, selected) }
                // 5) Balance chart
                item { ChartCard(data, shownCur, selected, range, { range = it }, today) }
                // 6) People list
                item { PeopleList(listIds.mapNotNull { byId[it] }, data, today, onOpen) }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)) {
            Box(
                Modifier.defaultMinSize(minHeight = 48.dp).clip(D.Cell).background(D.Ink).border(1.dp, D.Ink, D.Cell).clickable(onClick = onAdd).padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) { Label("+ قيد جديد", Color.White, 14.sp, FontWeight.SemiBold) }
        }
    }
}

/** The design has no backup line. A red line shows only when a backup is overdue, so the reminder setting in the menu keeps working. */
internal fun backupWarning(lastBackupMs: Long, remind: Boolean, hasEntries: Boolean, today: () -> LocalDate): String? {
    if (!remind || !hasEntries) return null
    val days = if (lastBackupMs <= 0L) -1 else ((today().toEpochDay() - java.time.Instant.ofEpochMilli(lastBackupMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).toInt()).coerceAtLeast(0)
    if (days in 0..7) return null
    return if (days < 0) "ما في نسخة احتياطية بعد" else "آخر نسخة احتياطية: " + Ledger.backupAgeText(days)
}

@Composable
private fun PeopleStrip(people: List<Person>, entries: List<Entry>, selected: String?, onSelect: (String?) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        StripItem("الكل", "الكل", on = selected == null, onClick = { onSelect(null) }) {
            Label(UiText.count(people.size, "حساب واحد", "حسابات"), D.OnVariant, 11.sp)
        }
        people.forEach { p ->
            val lines = Cur.entries.mapNotNull { c ->
                val b = Ledger.balance(entries, p.id, c)
                if (b == 0L && entries.none { it.p == p.id && it.c == c }) null else c to b
            }
            StripItem(p.name.trim().take(1), p.name, on = selected == p.id, onClick = { onSelect(if (selected == p.id) null else p.id) }) {
                lines.forEach { (c, b) -> LtrText(signedAmount(b, c), tone(b), 11.sp, FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun StripItem(initial: String, name: String, on: Boolean, onClick: () -> Unit, below: @Composable () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).defaultMinSize(minWidth = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(48.dp).clip(D.Avatar).background(if (on) D.Ink else D.Low).border(1.dp, if (on) D.Ink else D.Outline, D.Avatar),
            contentAlignment = Alignment.Center,
        ) { Label(initial, if (on) Color.White else D.OnSurface, if (initial == "الكل") 14.sp else 18.sp, FontWeight.SemiBold) }
        Text(name, color = D.OnSurface, fontFamily = Display, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 76.dp))
        below()
    }
}

@Composable
private fun CurrencyCards(data: LedgerData) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cur.entries.forEach { c ->
            val t = Ledger.totals(data.entries, c)
            Column(Modifier.weight(1f).hard(D.Low).padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label(if (c == Cur.USD) "الدولار الأمريكي" else "الليرة اللبنانية", D.OnVariant, 12.sp, FontWeight.Medium)
                    if (c == Cur.USD) Label("$", D.OnSurface, 18.sp, FontWeight.SemiBold) else Label("ل.ل", D.OnSurface, 14.sp, FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp)); Rule(); Spacer(Modifier.height(10.dp))
                TotalRow("لي", signedAmount(t.owed, c), D.Green, c)
                Spacer(Modifier.height(8.dp))
                TotalRow("عليّ", signedAmount(-t.owe, c), D.Red, c)
            }
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String, color: Color, c: Cur) {
    val tint = if (value.none { it in '1'..'9' }) D.OnVariant else color
    val size = if (c == Cur.USD) (if (value.length <= 8) 18.sp else 15.sp) else (if (value.length <= 15) 15.sp else if (value.length <= 18) 13.sp else 11.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Label(label, D.OnVariant, 11.sp, FontWeight.Medium)
        Spacer(Modifier.width(4.dp))
        LtrText(value, tint, size, FontWeight.SemiBold)
    }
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
internal fun CurToggle(cur: Cur, onCur: (Cur) -> Unit) {
    Row(Modifier.hard(D.Surface).padding(2.dp)) {
        listOf(Cur.USD to "$", Cur.LBP to "ل.ل").forEach { (c, label) ->
            val on = c == cur
            Box(Modifier.clip(D.Cell).background(if (on) D.Ink else Color.Transparent).clickable { onCur(c) }.padding(horizontal = 10.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                Label(label, if (on) Color.White else D.OnVariant, 12.sp, FontWeight.Medium)
            }
        }
    }
}

private class Slice(val pid: String?, val name: String, val amount: Long, val color: Color)

@Composable
private fun DonutCard(data: LedgerData, cur: Cur, onCur: (Cur) -> Unit, selected: String?) {
    val shares = Ledger.debtShares(data.people, data.entries, cur)
    val names = data.people.associate { it.id to it.name }
    val total = shares.sumOf { it.amount }
    var owedN = 0
    var oweN = 0
    val top = shares.take(4).map { s ->
        val col = if (s.owed) OwedColors[(owedN++) % OwedColors.size] else OweColors[(oweN++) % OweColors.size]
        Slice(s.pid, (names[s.pid] ?: "").trim(), s.amount, col)
    }
    val rest = shares.drop(4).sumOf { it.amount }
    val slices = if (rest > 0) top + Slice(null, "آخرون", rest, OthersColor) else top
    Card {
        Column {
            CardHeader("توزيع الديون على الأشخاص") {
                CurToggle(cur, onCur)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val k = size.width / 120f
                        val r = 44f * k
                        val stroke = 14f * k
                        val tl = Offset(size.width / 2 - r, size.height / 2 - r)
                        drawCircle(D.Track, radius = r, style = Stroke(width = stroke))
                        var start = -90f
                        slices.forEach { s ->
                            val sweep = 360f * s.amount / total
                            val dim = selected != null && s.pid != selected
                            drawArc(if (dim) s.color.copy(alpha = 0.35f) else s.color, startAngle = start, sweepAngle = sweep, useCenter = false, topLeft = tl, size = Size(2 * r, 2 * r), style = Stroke(width = stroke))
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Label("الإجمالي", D.OnVariant, 11.sp, FontWeight.Medium)
                        val centre = UiText.amount(total, cur)
                        if (cur == Cur.LBP) {
                            // the lira total is too wide for the ring hole with its symbol, so the symbol sits on its own line
                            LtrText(centre.replace("ل.ل", "").trim(), D.OnSurface, 10.sp, FontWeight.SemiBold)
                            Label("ل.ل", D.OnVariant, 10.sp, FontWeight.Medium)
                        } else LtrText(centre, D.OnSurface, if (centre.length <= 8) 14.sp else 11.sp, FontWeight.SemiBold)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (slices.isEmpty()) Label("ما في أرصدة مفتوحة", D.OnVariant, 13.sp)
                    slices.forEach { s ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(s.color))
                                Label(s.name, D.OnSurface, 13.sp)
                            }
                            Spacer(Modifier.width(6.dp))
                            LtrText(UiText.amount(s.amount, cur), D.OnSurface, 12.sp, FontWeight.Medium)
                        }
                    }
                }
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
                        ) { Label(label, if (on) Color.White else D.OnVariant, 11.sp, FontWeight.Medium) }
                    }
                }
            }
            if (onCur == null) CardHeader("تطور الرصيد (" + cur.symbol + ")") { chips() }
            else {
                // Person screen: the title row carries the currency toggle, the period chips sit under it.
                CardHeader("تطور الرصيد") { CurToggle(cur, onCur) }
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

@Composable
private fun PeopleList(people: List<Person>, data: LedgerData, today: () -> LocalDate, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().hard(D.Low)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Label("سجل الحسابات", D.OnSurface, 18.sp, FontWeight.SemiBold)
            Label(UiText.count(people.size, "شخص واحد", "أشخاص"), D.OnVariant, 11.sp, FontWeight.Medium)
        }
        Rule()
        if (people.isEmpty()) {
            Column(Modifier.fillMaxWidth().background(D.Surface).padding(vertical = 28.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(if (data.people.isEmpty()) "الدفتر فاضي" else "ما في نتائج", D.OnSurface, 20.sp, FontWeight.Bold)
                Text(
                    if (data.people.isEmpty()) "اضغط «+ قيد جديد» لتسجل أول مبلغ." else "جرّب كلمة تانية.",
                    color = D.OnVariant, fontFamily = Display, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        people.forEachIndexed { i, p ->
            if (i > 0) Rule()
            PersonLine(p, data.entries, today) { onOpen(p.id) }
        }
    }
}

@Composable
private fun PersonLine(p: Person, entries: List<Entry>, today: () -> LocalDate, onClick: () -> Unit) {
    val mine = entries.filter { it.p == p.id }
    val last = mine.maxOfOrNull { it.d }
    val days = last?.let { if (Ledger.validDate(it)) (today().toEpochDay() - LocalDate.parse(it).toEpochDay()).toInt().coerceAtLeast(0) else null }
    val shown = Cur.entries.filter { c -> mine.any { it.c == c } }
    val settled = mine.isNotEmpty() && Cur.entries.all { Ledger.balance(entries, p.id, it) == 0L }
    Row(Modifier.fillMaxWidth().background(D.Surface).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(D.Avatar).background(D.Container).border(1.dp, D.Outline, D.Avatar), contentAlignment = Alignment.Center) {
            Label(p.name.trim().take(1), D.OnSurface, 18.sp, FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Label(p.name, D.OnSurface, 17.sp, FontWeight.SemiBold)
            Label(if (days == null) "ما في قيود" else "آخر قيد: " + Ledger.agoText(days), D.OnVariant, 13.sp)
            val due = mine.filter { it.due.isNotEmpty() && Ledger.balance(entries, p.id, it.c) != 0L }.minOfOrNull { it.due }
            if (due != null) Label("الاستحقاق: " + arabicDate(due), if (due < today().toString()) D.Red else D.OnVariant, 12.sp, FontWeight.SemiBold)
        }
        Spacer(Modifier.width(8.dp))
        if (settled) Label("مسدّد ✓", D.Green, 14.sp, FontWeight.SemiBold)
        else Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            shown.forEach { c ->
                val b = Ledger.balance(entries, p.id, c)
                LtrText(signedAmount(b, c), tone(b), if (c == Cur.USD) 14.sp else 12.sp, if (c == Cur.USD) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}
