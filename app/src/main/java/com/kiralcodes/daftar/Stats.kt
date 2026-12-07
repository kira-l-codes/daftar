package com.kiralcodes.daftar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Statistics: everything is computed per currency. USD and LBP are never merged here. */
object Stats {

    /** Income +, expense/goal -, transfer 0 (it only moves between accounts). */
    private fun signed(t: Tx): Long = when (t.kind) {
        TxKind.INCOME -> t.a
        TxKind.EXPENSE, TxKind.GOAL -> -t.a
        TxKind.TRANSFER -> 0L
    }

    /** Total balance over all accounts at the end of [day], one currency. Debts tied to an account count, like Finance.balance. */
    fun balanceOn(data: LedgerData, c: Cur, day: LocalDate): Long {
        var sum = data.accounts.sumOf { it.open(c) }
        for (t in data.txs) {
            if (t.c != c || !Ledger.validDate(t.d)) continue
            if (!LocalDate.parse(t.d).isAfter(day)) sum += signed(t)
        }
        for (e in data.entries) {
            if (e.acc.isEmpty() || e.c != c || !Ledger.validDate(e.d)) continue
            if (!LocalDate.parse(e.d).isAfter(day)) sum -= e.s * e.a
        }
        return sum
    }

    /** One account's balance at the end of [day], one currency. */
    fun accountBalanceOn(data: LedgerData, accId: String, c: Cur, day: LocalDate): Long {
        val acc = data.accounts.firstOrNull { it.id == accId } ?: return 0L
        var sum = acc.open(c)
        for (t in data.txs) {
            if (t.c != c || !Ledger.validDate(t.d)) continue
            if (LocalDate.parse(t.d).isAfter(day)) continue
            when (t.kind) {
                TxKind.INCOME -> if (t.acc == accId) sum += t.a
                TxKind.EXPENSE, TxKind.GOAL -> if (t.acc == accId) sum -= t.a
                TxKind.TRANSFER -> { if (t.acc == accId) sum -= t.a; if (t.to == accId) sum += t.a }
            }
        }
        for (e in data.entries) {
            if (e.acc != accId || e.c != c || !Ledger.validDate(e.d)) continue
            if (!LocalDate.parse(e.d).isAfter(day)) sum -= e.s * e.a
        }
        return sum
    }

    /** [points] balances oldest first, spread evenly from [from] to [to]. */
    fun series(balance: (LocalDate) -> Long, from: LocalDate, to: LocalDate, points: Int): List<Long> {
        if (points <= 1 || !to.isAfter(from)) return listOf(balance(to))
        val span = ChronoUnit.DAYS.between(from, to)
        return (0 until points).map { i -> balance(from.plusDays(Math.round(span.toDouble() * i / (points - 1)))) }
    }

    /** The Monday of [d]'s week. */
    fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    class Flow(val count: Int, val income: Long, val expense: Long, val days: Int) {
        val net: Long get() = income - expense
        /** Expense spread over the period's days, rounded half up. */
        val perDay: Long get() = if (days <= 0) 0L else (expense * 2 + days) / (2L * days)
        /** Income + expense over the records, rounded half up. 0 with no records. */
        val perRecord: Long get() = if (count <= 0) 0L else ((income + expense) * 2 + count) / (2L * count)
    }

    /** Income and expense of one currency in [from..to] (debts, transfers and goal moves never count). */
    fun flow(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate): Flow {
        var count = 0
        var inc = 0L
        var exp = 0L
        for (t in data.txs) {
            if (t.c != c || (t.kind != TxKind.INCOME && t.kind != TxKind.EXPENSE) || !Ledger.validDate(t.d)) continue
            val d = LocalDate.parse(t.d)
            if (d.isBefore(from) || d.isAfter(to)) continue
            count++
            if (t.kind == TxKind.INCOME) inc += t.a else exp += t.a
        }
        return Flow(count, inc, exp, ChronoUnit.DAYS.between(from, to).toInt() + 1)
    }

    /** Expenses of one currency in [from..to] grouped by top-level category, biggest first. */
    fun expenseByCategory(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate): List<Pair<String, Long>> {
        val sums = LinkedHashMap<String, Long>()
        for (t in data.txs) {
            if (t.kind != TxKind.EXPENSE || t.c != c || !Ledger.validDate(t.d)) continue
            val d = LocalDate.parse(t.d)
            if (d.isBefore(from) || d.isAfter(to)) continue
            val top = if (t.cat.isEmpty()) "" else Cats.top(t.cat, data.cats)
            sums[top] = (sums[top] ?: 0L) + t.a
        }
        return sums.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key to it.value }
    }

    /** Income of one currency in [from..to] grouped by category, biggest first. */
    fun incomeByCategory(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate): List<Pair<String, Long>> {
        val sums = LinkedHashMap<String, Long>()
        for (t in data.txs) {
            if (t.kind != TxKind.INCOME || t.c != c || !Ledger.validDate(t.d)) continue
            val d = LocalDate.parse(t.d)
            if (d.isBefore(from) || d.isAfter(to)) continue
            val top = if (t.cat.isEmpty()) "" else Cats.top(t.cat, data.cats)
            sums[top] = (sums[top] ?: 0L) + t.a
        }
        return sums.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key to it.value }
    }

    /** The [n] biggest expense records of one currency in [from..to]. */
    fun topExpenses(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate, n: Int): List<Tx> =
        data.txs.filter {
            if (it.kind != TxKind.EXPENSE || it.c != c || !Ledger.validDate(it.d)) false
            else LocalDate.parse(it.d).let { d -> !d.isBefore(from) && !d.isAfter(to) }
        }.sortedWith(compareByDescending<Tx> { it.a }.thenByDescending { it.d }).take(n)

    /** Expense totals of the last [n] weeks (Monday-start), oldest first, one currency. */
    fun weeklyExpenses(data: LedgerData, c: Cur, today: LocalDate, n: Int): List<Pair<LocalDate, Long>> {
        val thisWeek = weekStart(today)
        return (n - 1 downTo 0).map { k ->
            val start = thisWeek.minusWeeks(k.toLong())
            val end = start.plusDays(6)
            start to data.txs.filter {
                it.kind == TxKind.EXPENSE && it.c == c && Ledger.validDate(it.d) &&
                    LocalDate.parse(it.d).let { d -> !d.isBefore(start) && !d.isAfter(end) }
            }.sumOf { it.a }
        }
    }

    /** Income and expense of an already-filtered movement list, one currency (only real income/expense records count). */
    fun flowOf(txs: List<Tx>, c: Cur): Pair<Long, Long> {
        var inc = 0L
        var exp = 0L
        for (t in txs) {
            if (t.c != c) continue
            if (t.kind == TxKind.INCOME) inc += t.a else if (t.kind == TxKind.EXPENSE) exp += t.a
        }
        return inc to exp
    }

    /** "هذا الأسبوع" / "الأسبوع الماضي" / the week's Monday as DD/MM/YYYY. */
    fun weekLabel(start: LocalDate, today: LocalDate): String = when (start) {
        weekStart(today) -> "هذا الأسبوع"
        weekStart(today).minusWeeks(1) -> "الأسبوع الماضي"
        else -> "أسبوع " + Plans.dmy(start.toString())
    }
}

private val LbpBlue = Color(0xFF264B73)

@Composable
private fun PeriodChips(period: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("شهر", "3 أشهر", "سنة").forEachIndexed { i, t ->
            Box(Modifier.testTag("stats-period-$i").weight(1f).height(46.dp).hard(if (i == period) D.Green else Color.White).clickable { onPick(i) }, contentAlignment = Alignment.Center) {
                Label(t, if (i == period) Color.White else D.OnSurface, 16.sp, FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
internal fun TrendChart(usd: List<Long>, lbp: List<Long>, modifier: Modifier = Modifier) {
    // Each currency is scaled to its own range: the chart shows the shape of each trend, not USD against LBP.
    fun norm(v: List<Long>): List<Float> {
        val min = v.minOrNull() ?: 0L; val max = v.maxOrNull() ?: 0L
        if (max == min) return v.map { 0.5f }
        return v.map { (it - min).toFloat() / (max - min) }
    }
    val u = norm(usd); val l = norm(lbp)
    Canvas(modifier.fillMaxWidth().height(140.dp).testTag("trend-chart")) {
        val w = size.width; val h = size.height; val pad = 8.dp.toPx()
        fun drawLine(vals: List<Float>, color: Color) {
            if (vals.size < 2) return
            val path = Path()
            vals.forEachIndexed { i, f ->
                val x = pad + (w - 2 * pad) * i / (vals.size - 1)
                val y = h - pad - (h - 2 * pad) * (0.08f + 0.84f * f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(2.5.dp.toPx()))
            vals.forEachIndexed { i, f ->
                val x = pad + (w - 2 * pad) * i / (vals.size - 1)
                val y = h - pad - (h - 2 * pad) * (0.08f + 0.84f * f)
                drawCircle(color, 3.dp.toPx(), Offset(x, y))
            }
        }
        drawLine(u, D.Green)
        drawLine(l, LbpBlue)
    }
}

@Composable
internal fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).background(color).border(1.5.dp, D.Ink))
        Label(text, D.OnSurface, 13.sp)
    }
}

@Composable
internal fun StatsScreen(data: LedgerData, today: () -> LocalDate, onBack: () -> Unit) {
    val now = today()
    var period by remember { mutableStateOf(0) }
    var tab by remember { mutableStateOf(0) }
    val from = when (period) { 0 -> now.withDayOfMonth(1); 1 -> now.minusMonths(2).withDayOfMonth(1); else -> now.minusMonths(11).withDayOfMonth(1) }
    val hasUsd = remember(data, period) { Stats.flow(data, Cur.USD, from, now).count > 0 || data.accounts.any { it.open(Cur.USD) != 0L } }
    var spendCur by remember { mutableStateOf(Cur.USD) }
    if (!hasUsd && spendCur == Cur.USD) spendCur = Cur.LBP

    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("الإحصائيات", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PeriodChips(period) { period = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("نظرة عامة", "المصاريف", "التقارير").forEachIndexed { i, t ->
                    Box(Modifier.testTag("stats-tab-$i").weight(1f).height(42.dp).hard(if (i == tab) D.Ink else Color.White, shadow = 2.dp).clickable { tab = i }, contentAlignment = Alignment.Center) {
                        Label(t, if (i == tab) Color.White else D.OnSurface, 15.sp, FontWeight.ExtraBold)
                    }
                }
            }

            if (tab == 0) {
                // ---- overview ----
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("تطوّر الرصيد", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Legend(D.Green, "دولار: " + UiText.amount(Stats.balanceOn(data, Cur.USD, now), Cur.USD))
                            Legend(LbpBlue, "ليرة: " + UiText.amount(Stats.balanceOn(data, Cur.LBP, now), Cur.LBP))
                        }
                        TrendChart(
                            Stats.series({ d -> Stats.balanceOn(data, Cur.USD, d) }, from, now, 10),
                            Stats.series({ d -> Stats.balanceOn(data, Cur.LBP, d) }, from, now, 10),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            LtrText(Plans.dmy(from.toString()), D.OnVariant, 11.sp)
                            LtrText(Plans.dmy(now.toString()), D.OnVariant, 11.sp)
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("الرصيد حسب الحساب", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        if (data.accounts.isEmpty()) Label("ما في حسابات بعد.", D.OnVariant, 14.sp)
                        val maxAbs = data.accounts.flatMap { a -> Cur.entries.map { c -> Math.abs(Stats.accountBalanceOn(data, a.id, c, now)) } }.maxOrNull() ?: 0L
                        data.accounts.forEach { a ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Label(a.name, D.OnSurface, 15.sp, FontWeight.SemiBold)
                                Cur.entries.forEach { c ->
                                    val b = Stats.accountBalanceOn(data, a.id, c, now)
                                    if (b != 0L || a.open(c) != 0L) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            val frac = if (maxAbs <= 0L) 0.02f else (Math.abs(b).toFloat() / maxAbs).coerceIn(0.02f, 1f)
                                            Box(Modifier.weight(1f).height(14.dp)) {
                                                Box(Modifier.fillMaxWidth(frac).height(14.dp).background(if (c == Cur.USD) D.Green else LbpBlue).border(1.5.dp, D.Ink))
                                            }
                                            LtrText((if (b < 0) "-" else "") + UiText.amount(Math.abs(b), c), D.OnSurface, 13.sp, FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("الرصيد حسب العملة", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val usd = Stats.balanceOn(data, Cur.USD, now)
                        val lbp = Stats.balanceOn(data, Cur.LBP, now)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Legend(D.Green, "دولار")
                            Spacer(Modifier.weight(1f))
                            LtrText((if (usd < 0) "-" else "") + UiText.amount(Math.abs(usd), Cur.USD), D.OnSurface, 16.sp, FontWeight.ExtraBold)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Legend(LbpBlue, "ليرة")
                            Spacer(Modifier.weight(1f))
                            LtrText((if (lbp < 0) "-" else "") + UiText.amount(Math.abs(lbp), Cur.LBP), D.OnSurface, 16.sp, FontWeight.ExtraBold)
                        }
                        Label("العملتان منفصلتان دائماً، ما في مجموع مدموج.", D.OnVariant, 12.sp)
                    }
                }
            } else if (tab == 1) {
                // ---- spending ----
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("$" to Cur.USD, "ل.ل" to Cur.LBP).forEach { (t, c) ->
                        Box(Modifier.testTag("stats-cur-" + c.id).height(38.dp).hard(if (spendCur == c) D.Green else Color.White, shadow = 2.dp).clickable { spendCur = c }.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                            Label(t, if (spendCur == c) Color.White else D.OnSurface, 15.sp, FontWeight.ExtraBold)
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("المصاريف حسب الفئة", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val rows = Stats.expenseByCategory(data, spendCur, from, now)
                        val total = rows.sumOf { it.second }
                        if (total <= 0L) Label("ما في مصاريف بهالفترة.", D.OnVariant, 14.sp)
                        else {
                            val shown = rows.take(5)
                            val rest = rows.drop(5).sumOf { it.second }
                            val palette = listOf(D.Green, Color(0xFFB5594C), Color(0xFFC7A252), LbpBlue, Color(0xFF7D766E), Color(0xFF8A5A83))
                            val parts = shown.mapIndexed { i, (id, v) -> Triple(if (id.isEmpty()) "بدون فئة" else Cats.name(id, data.cats), v, palette[i % palette.size]) } +
                                (if (rest > 0) listOf(Triple("غيرها", rest, palette[5])) else emptyList())
                            Box(Modifier.size(170.dp).align(Alignment.CenterHorizontally).testTag("stats-donut"), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val stroke = 30.dp.toPx()
                                    val inset = stroke / 2f
                                    var start = -90f
                                    parts.forEach { (_, v, col) ->
                                        val sweep = 360f * v / total
                                        drawArc(col, start, sweep, false, Offset(inset, inset), androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                                        drawArc(D.Ink, start, 1.6f, false, Offset(inset, inset), androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                                        start += sweep
                                    }
                                    drawCircle(D.Ink, size.width / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                                    drawCircle(D.Ink, size.width / 2f - stroke, style = Stroke(2.dp.toPx()))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LtrText(UiText.amount(total, spendCur), D.Ink, 20.sp, FontWeight.ExtraBold)
                                    Label("المجموع", D.OnVariant, 12.sp)
                                }
                            }
                            parts.forEach { (name, v, col) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(col).border(1.5.dp, D.Ink, RoundedCornerShape(4.dp)))
                                    Label(name, D.OnSurface, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                    LtrText(UiText.amount(v, spendCur), D.OnVariant, 13.sp)
                                    LtrText((if (v * 100 / total == 0L) "<1" else (v * 100 / total).toString()) + "%", D.OnSurface, 14.sp, FontWeight.ExtraBold, Modifier.width(44.dp))
                                }
                            }
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("المصروف الأسبوعي", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val weeks = Stats.weeklyExpenses(data, spendCur, now, 6)
                        val maxV = weeks.maxOf { it.second }.coerceAtLeast(1L)
                        Row(Modifier.fillMaxWidth().height(120.dp).testTag("stats-week-bars"), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                            weeks.forEach { (_, v) ->
                                Box(Modifier.weight(1f).padding(horizontal = 6.dp).height((118 * (v.toFloat() / maxV).coerceIn(0.02f, 1f)).dp).background(D.Green).border(1.5.dp, D.Ink))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            weeks.forEach { (s, _) -> LtrText(Plans.dmy(s.toString()).substring(0, 5), D.OnVariant, 11.sp) }
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("أكبر 5 مصاريف", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val tops = Stats.topExpenses(data, spendCur, from, now, 5)
                        if (tops.isEmpty()) Label("ما في مصاريف بهالفترة.", D.OnVariant, 14.sp)
                        tops.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoundIcon(Cats.icon(t.cat, data.cats), 36.dp)
                                Column(Modifier.weight(1f)) {
                                    Label(Cats.name(t.cat, data.cats) + if (t.n.isNotEmpty()) " - " + t.n else "", D.OnSurface, 14.sp, FontWeight.SemiBold)
                                    LtrText(Plans.dmy(t.d), D.OnVariant, 12.sp)
                                }
                                LtrText("-" + UiText.amount(t.a, t.c), D.Red, 15.sp, FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            } else {
                // ---- reports ----
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Label("جدول التدفق النقدي", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val flows = Cur.entries.map { c -> c to Stats.flow(data, c, from, now) }
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Label("", D.OnVariant, 13.sp, FontWeight.SemiBold, Modifier.weight(1.4f))
                            flows.forEach { (c, _) -> Label(if (c == Cur.USD) "دولار" else "ل.ل", D.OnVariant, 13.sp, FontWeight.SemiBold, Modifier.weight(1f)) }
                        }
                        val titles = listOf("عدد الحركات", "معدل المصروف باليوم", "معدل الحركة", "مجموع الدخل", "مجموع المصروف", "صافي التدفق")
                        titles.forEach { title ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Label(title, D.OnSurface, 13.sp, FontWeight.SemiBold, Modifier.weight(1.4f))
                                flows.forEach { (c, f) ->
                                    // The lambda formats with the $ shape; re-format in the column's own currency.
                                    val raw = when (title) {
                                        "عدد الحركات" -> f.count.toString()
                                        "معدل المصروف باليوم" -> UiText.amount(f.perDay, c)
                                        "معدل الحركة" -> UiText.amount(f.perRecord, c)
                                        "مجموع الدخل" -> "+" + UiText.amount(f.income, c)
                                        "مجموع المصروف" -> "-" + UiText.amount(f.expense, c)
                                        else -> (if (f.net >= 0) "+" else "-") + UiText.amount(Math.abs(f.net), c)
                                    }
                                    LtrText(raw, D.OnSurface, 13.sp, FontWeight.Bold, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("سجل الدخل والمصاريف", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val exp = Cur.entries.map { c -> c to Stats.expenseByCategory(data, c, from, now).toMap() }
                        val inc = Cur.entries.map { c -> c to Stats.incomeByCategory(data, c, from, now).toMap() }
                        val ids = (exp.flatMap { it.second.keys } + inc.flatMap { it.second.keys }).distinct()
                        if (ids.isEmpty()) Label("ما في حركات بهالفترة.", D.OnVariant, 14.sp)
                        ids.forEach { id ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoundIcon(if (id.isEmpty()) "other" else Cats.icon(id, data.cats), 36.dp)
                                Label(if (id.isEmpty()) "بدون فئة" else Cats.name(id, data.cats), D.OnSurface, 14.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                Column(horizontalAlignment = Alignment.End) {
                                    inc.forEach { (c, m) -> m[id]?.let { v -> LtrText("+" + UiText.amount(v, c), D.Green, 13.sp, FontWeight.ExtraBold) } }
                                    exp.forEach { (c, m) -> m[id]?.let { v -> LtrText("-" + UiText.amount(v, c), D.Red, 13.sp, FontWeight.ExtraBold) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
