package com.kiralcodes.daftar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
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

    /** One balance per day from [from] to [to] inclusive, oldest first: the truthful shape of the trend. */
    fun dailySeries(balance: (LocalDate) -> Long, from: LocalDate, to: LocalDate): List<Long> {
        if (!to.isAfter(from)) return listOf(balance(to))
        val days = ChronoUnit.DAYS.between(from, to).toInt()
        return (0..days).map { balance(from.plusDays(it.toLong())) }
    }

    /**
     * The same numbers as [dailySeries] over [balanceOn] (all accounts) or [accountBalanceOn] (one account), but each movement is read once,
     * so a year of daily points over thousands of movements stays quick on a phone. Days run from [from] to [to] inclusive, oldest first.
     */
    fun dailyBalances(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate, accId: String? = null): List<Long> {
        val first = if (to.isAfter(from)) from else to
        val days = ChronoUnit.DAYS.between(first, to).toInt()
        val acc = if (accId != null) data.accounts.firstOrNull { it.id == accId } else null
        if (accId != null && acc == null) return List(days + 1) { 0L }
        var base = if (acc != null) acc.open(c) else data.accounts.sumOf { it.open(c) }
        val delta = LongArray(days + 1)
        fun put(dateText: String, v: Long) {
            if (v == 0L || !Ledger.validDate(dateText)) return
            val d = LocalDate.parse(dateText)
            if (d.isAfter(to)) return
            if (d.isBefore(first)) base += v else delta[ChronoUnit.DAYS.between(first, d).toInt()] += v
        }
        for (t in data.txs) {
            if (t.c != c) continue
            if (acc == null) put(t.d, signed(t))
            else when (t.kind) {
                TxKind.INCOME -> if (t.acc == acc.id) put(t.d, t.a)
                TxKind.EXPENSE, TxKind.GOAL -> if (t.acc == acc.id) put(t.d, -t.a)
                TxKind.TRANSFER -> { var v = 0L; if (t.acc == acc.id) v -= t.a; if (t.to == acc.id) v += t.a; put(t.d, v) }
            }
        }
        for (e in data.entries) {
            if (e.c != c) continue
            if (acc == null) { if (e.acc.isNotEmpty()) put(e.d, -e.s * e.a) } else if (e.acc == acc.id) put(e.d, -e.s * e.a)
        }
        var run = base
        return (0..days).map { i -> run += delta[i]; run }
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

    /** Expenses of one currency in [from..to] inside one main category, split by the exact category used (the main one itself means "no sub-category"), biggest first. */
    fun expenseBySub(data: LedgerData, c: Cur, from: LocalDate, to: LocalDate, top: String): List<Pair<String, Long>> {
        val sums = LinkedHashMap<String, Long>()
        for (t in data.txs) {
            if (t.kind != TxKind.EXPENSE || t.c != c || t.cat.isEmpty() || !Ledger.validDate(t.d)) continue
            val d = LocalDate.parse(t.d)
            if (d.isBefore(from) || d.isAfter(to)) continue
            if (Cats.top(t.cat, data.cats) != top) continue
            sums[t.cat] = (sums[t.cat] ?: 0L) + t.a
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

private val LbpBlue: Color get() = Theme.LbpBlue

@Composable
private fun PeriodChips(period: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("شهر", "3 أشهر", "سنة").forEachIndexed { i, t ->
            Box(Modifier.testTag("stats-period-$i").weight(1f).height(46.dp).hard(if (i == period) D.GreenFill else Theme.Raised).clickable { onPick(i) }, contentAlignment = Alignment.Center) {
                Label(t, if (i == period) Color.White else D.OnSurface, 16.sp, FontWeight.ExtraBold)
            }
        }
    }
}

/** The day index a touch at [px] (of [w] pixels) lands on: day 0 (oldest) sits at the right edge, matching the dates. */
private fun trendIndex(px: Float, w: Float, pad: Float, n: Int): Int {
    if (n <= 1 || w <= 2 * pad) return 0
    return Math.round((w - pad - px) / ((w - 2 * pad) / (n - 1))).coerceIn(0, n - 1)
}

/**
 * One currency's balance trend, drawn truthfully: one step per day (oldest at the right, like an RTL page),
 * an area down to the zero line, the scale always anchored at zero, and start/end values, min/max and dates
 * printed next to it. Drag or tap the chart to read any day's exact balance. Draws itself in on first show.
 */
@Composable
internal fun TrendBlock(values: List<Long>, cur: Cur, from: LocalDate, color: Color) {
    val n = values.size
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val prog = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { prog.animateTo(1f, tween(650)) }
    val first = values.firstOrNull() ?: 0L
    val last = values.lastOrNull() ?: 0L
    val lo = minOf(0L, values.minOrNull() ?: 0L)
    val hi = maxOf(0L, values.maxOrNull() ?: 0L)
    // The labels show the period's real high and low; the scale itself is anchored at zero.
    val dataMax = values.maxOrNull() ?: 0L
    val dataMin = values.minOrNull() ?: 0L
    val shown = if (selected == null) first else values[selected!!.coerceIn(0, n - 1)]
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Label(if (selected == null) "بداية الفترة" else Plans.dmy(from.plusDays((selected ?: 0).toLong()).toString()), D.OnVariant, 11.sp)
                LtrText((if (shown < 0) "-" else "") + UiText.amount(Math.abs(shown), cur), D.OnSurface, 14.sp, FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Label("اليوم", D.OnVariant, 11.sp)
                LtrText((if (last < 0) "-" else "") + UiText.amount(Math.abs(last), cur), color, 14.sp, FontWeight.ExtraBold)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(80.dp).height(150.dp), verticalArrangement = Arrangement.SpaceBetween) {
                LtrText((if (dataMax < 0) "-" else "") + UiText.amount(Math.abs(dataMax), cur), D.OnVariant, 10.sp)
                LtrText((if (dataMin < 0) "-" else "") + UiText.amount(Math.abs(dataMin), cur), D.OnVariant, 10.sp)
            }
            Canvas(
                Modifier.weight(1f).height(150.dp).testTag("trend-chart")
                    .pointerInput(values) {
                        val pad = 10.dp.toPx()
                        detectTapGestures { off -> selected = trendIndex(off.x, size.width.toFloat(), pad, n) }
                    }
                    .pointerInput(values) {
                        val pad = 10.dp.toPx()
                        detectDragGestures { change, _ -> selected = trendIndex(change.position.x, size.width.toFloat(), pad, n) }
                    },
            ) {
                val w = size.width; val h = size.height
                val pad = 10.dp.toPx(); val padY = 8.dp.toPx()
                val top = if (hi == lo) hi + 1 else hi + (hi - lo) / 12
                val bottom = if (hi == lo) lo - 1 else lo - (hi - lo) / 12
                fun y(v: Long): Float = h - padY - (h - 2 * padY) * ((v - bottom).toFloat() / (top - bottom))
                fun x(i: Int): Float = if (n <= 1) w / 2f else w - pad - (w - 2 * pad) * i / (n - 1)
                val zeroY = y(0L).coerceIn(padY, h - padY)
                if (lo < 0L && hi > 0L) drawLine(D.OnVariant.copy(alpha = 0.5f), Offset(0f, zeroY), Offset(w, zeroY), 1.dp.toPx())
                val line = Path()
                val area = Path()
                line.moveTo(x(0), y(values[0]))
                area.moveTo(x(0), zeroY); area.lineTo(x(0), y(values[0]))
                for (i in 1 until n) {
                    line.lineTo(x(i), y(values[i - 1])); line.lineTo(x(i), y(values[i]))
                    area.lineTo(x(i), y(values[i - 1])); area.lineTo(x(i), y(values[i]))
                }
                area.lineTo(x(n - 1), zeroY); area.close()
                clipRect(left = w * (1f - prog.value) - 1f, top = -1f, right = w + 1f, bottom = h + 1f) {
                    drawPath(area, color.copy(alpha = 0.16f))
                    drawPath(line, color, style = Stroke(2.5.dp.toPx()))
                    drawCircle(color, 3.dp.toPx(), Offset(x(0), y(values[0])))
                    drawCircle(color, 3.5.dp.toPx(), Offset(x(n - 1), y(values[n - 1])))
                }
                selected?.let { s ->
                    val i = s.coerceIn(0, n - 1)
                    drawLine(D.Ink.copy(alpha = 0.6f), Offset(x(i), padY), Offset(x(i), h - padY), 1.dp.toPx())
                    drawCircle(D.Edge, 5.5.dp.toPx(), Offset(x(i), y(values[i])))
                    drawCircle(color, 3.5.dp.toPx(), Offset(x(i), y(values[i])))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LtrText(Plans.dmy(from.toString()), D.OnVariant, 11.sp)
            LtrText(Plans.dmy(from.plusDays((n - 1).coerceAtLeast(0).toLong()).toString()), D.OnVariant, 11.sp)
        }
        Label("اسحب على الرسمة لعرض رصيد أي يوم", D.OnVariant, 11.sp)
    }
}

@Composable
internal fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).background(color).border(1.5.dp, D.Edge))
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
    var trendCur by remember { mutableStateOf(if (hasUsd) Cur.USD else Cur.LBP) }

    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("الإحصائيات", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PeriodChips(period) { period = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("نظرة عامة", "المصاريف", "التقارير").forEachIndexed { i, t ->
                    Box(Modifier.testTag("stats-tab-$i").weight(1f).height(42.dp).hard(if (i == tab) D.Ink else Theme.Raised, shadow = 2.dp).clickable { tab = i }, contentAlignment = Alignment.Center) {
                        Label(t, if (i == tab) Theme.OnAccent else D.OnSurface, 15.sp, FontWeight.ExtraBold)
                    }
                }
            }

            if (tab == 0) {
                // ---- overview ----
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Label("تطوّر الرصيد", D.OnSurface, 20.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("$" to Cur.USD, "ل.ل" to Cur.LBP).forEach { (t, c) ->
                                    Box(Modifier.testTag("stats-trend-cur-" + c.id).height(34.dp).hard(if (trendCur == c) D.GreenFill else Theme.Raised, shadow = 2.dp).clickable { trendCur = c }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                        Label(t, if (trendCur == c) Color.White else D.OnSurface, 14.sp, FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                        val trendVals = remember(data, period, trendCur) { Stats.dailyBalances(data, trendCur, from, now) }
                        TrendBlock(trendVals, trendCur, from, if (trendCur == Cur.USD) D.Green else LbpBlue)
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("الرصيد حسب الحساب", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        if (data.accounts.isEmpty()) Label("لا توجد حسابات بعد.", D.OnVariant, 14.sp)
                        // Each currency gets its own scale: a bar compares accounts of the same currency, never dollars against lira.
                        val maxAbs = Cur.entries.associateWith { c -> data.accounts.maxOfOrNull { a -> Math.abs(Stats.accountBalanceOn(data, a.id, c, now)) } ?: 0L }
                        data.accounts.forEach { a ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Label(a.name, D.OnSurface, 15.sp, FontWeight.SemiBold)
                                Cur.entries.forEach { c ->
                                    val b = Stats.accountBalanceOn(data, a.id, c, now)
                                    if (b != 0L || a.open(c) != 0L) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            val mx = maxAbs[c] ?: 0L
                                            val frac = if (mx <= 0L) 0.02f else (Math.abs(b).toFloat() / mx).coerceIn(0.02f, 1f)
                                            Box(Modifier.weight(1f).height(14.dp)) {
                                                Box(Modifier.fillMaxWidth(frac).height(14.dp).background(if (c == Cur.USD) D.Green else LbpBlue).border(1.5.dp, D.Edge))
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
                        Label("العملتان منفصلتان دائماً، ولا يوجد مجموع مدمج.", D.OnVariant, 12.sp)
                    }
                }
            } else if (tab == 1) {
                // ---- spending ----
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("$" to Cur.USD, "ل.ل" to Cur.LBP).forEach { (t, c) ->
                        Box(Modifier.testTag("stats-cur-" + c.id).height(38.dp).hard(if (spendCur == c) D.GreenFill else Theme.Raised, shadow = 2.dp).clickable { spendCur = c }.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                            Label(t, if (spendCur == c) Color.White else D.OnSurface, 15.sp, FontWeight.ExtraBold)
                        }
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("المصاريف حسب الفئة", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val rows = Stats.expenseByCategory(data, spendCur, from, now)
                        val total = rows.sumOf { it.second }
                        if (total <= 0L) Label("لا توجد مصاريف في هذه الفترة.", D.OnVariant, 14.sp)
                        else {
                            val shown = rows.take(5)
                            val rest = rows.drop(5).sumOf { it.second }
                            val palette = listOf(D.Green, Color(0xFFB5594C), Color(0xFFC7A252), LbpBlue, Color(0xFF7D766E), Color(0xFF8A5A83))
                            val parts = shown.mapIndexed { i, (id, v) -> Triple(if (id.isEmpty()) "بدون فئة" else Cats.name(id, data.cats), v, palette[i % palette.size]) } +
                                (if (rest > 0) listOf(Triple("غيرها", rest, palette[5])) else emptyList())
                            val partIds = shown.map { it.first } + (if (rest > 0) listOf("\u0000") else emptyList())
                            val donutProg = remember(total, spendCur, period) { Animatable(0f) }
                            LaunchedEffect(total, spendCur, period) { donutProg.animateTo(1f, tween(650)) }
                            var selSlice by remember(parts) { mutableStateOf<Int?>(null) }
                            var openSubs by remember(spendCur, period) { mutableStateOf(emptySet<String>()) }
                            Box(Modifier.size(170.dp).align(Alignment.CenterHorizontally).testTag("stats-donut"), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize().pointerInput(parts) {
                                    detectTapGestures { off ->
                                        val cx = size.width / 2f; val cy = size.height / 2f
                                        val dx = off.x - cx; val dy = off.y - cy
                                        val r = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                                        val outer = size.width / 2f; val inner = outer - 30.dp.toPx()
                                        if (r < inner || r > outer) selSlice = null
                                        else {
                                            val a = (Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 450f) % 360f
                                            var acc = 0f
                                            var hit: Int? = null
                                            parts.forEachIndexed { i, (_, v, _) ->
                                                val sweep = 360f * v / total
                                                if (hit == null && a >= acc && a < acc + sweep) hit = i
                                                acc += sweep
                                            }
                                            selSlice = if (hit == selSlice) null else hit
                                        }
                                    }
                                }) {
                                    val stroke = 30.dp.toPx()
                                    var start = -90f
                                    parts.forEachIndexed { i, (_, v, col) ->
                                        val sweep = 360f * v / total * donutProg.value
                                        val st = if (i == selSlice) stroke * 1.22f else stroke
                                        drawArc(col, start, sweep, false, Offset(st / 2f, st / 2f), androidx.compose.ui.geometry.Size(size.width - st, size.height - st), style = Stroke(st))
                                        drawArc(D.Edge, start, 1.6f, false, Offset(st / 2f, st / 2f), androidx.compose.ui.geometry.Size(size.width - st, size.height - st), style = Stroke(st))
                                        start += sweep
                                    }
                                    drawCircle(D.Edge, size.width / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                                    drawCircle(D.Edge, size.width / 2f - stroke, style = Stroke(2.dp.toPx()))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val sel = selSlice?.let { parts.getOrNull(it) }
                                    if (sel != null) {
                                        Label(sel.first, D.Ink, 13.sp, FontWeight.ExtraBold)
                                        LtrText(UiText.amount(sel.second, spendCur), D.Ink, 18.sp, FontWeight.ExtraBold)
                                    } else {
                                        LtrText(UiText.amount(total, spendCur), D.Ink, 20.sp, FontWeight.ExtraBold)
                                        Label("المجموع", D.OnVariant, 12.sp)
                                    }
                                }
                            }
                            Label("المس أي جزء لعرض فئته", D.OnVariant, 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            parts.forEachIndexed { pi, (name, v, col) ->
                                val pid = partIds[pi]
                                val subs = if (pid.isEmpty() || pid == "\u0000") emptyList() else Stats.expenseBySub(data, spendCur, from, now, pid)
                                val canOpen = subs.any { it.first != pid }
                                val isOpen = canOpen && pid in openSubs
                                Column(Modifier.fillMaxWidth().testTag("stats-leg-" + pid), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth().then(if (canOpen) Modifier.clickable { openSubs = if (isOpen) openSubs - pid else openSubs + pid } else Modifier), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(col).border(1.5.dp, D.Edge, RoundedCornerShape(4.dp)))
                                        Label(name, D.OnSurface, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                        LtrText(UiText.amount(v, spendCur), D.OnVariant, 13.sp)
                                        LtrText((if (v * 100 / total == 0L) "<1" else (v * 100 / total).toString()) + "%", D.OnSurface, 14.sp, FontWeight.ExtraBold, Modifier.width(44.dp))
                                        if (canOpen) ChevronIcon(down = isOpen)
                                    }
                                    if (isOpen) subs.forEach { (sid, sv) ->
                                        Row(Modifier.fillMaxWidth().testTag("stats-sub-" + sid).padding(start = 26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            RoundCat(sid, data, 24.dp)
                                            Label(if (sid == pid) "عام" else Cats.name(sid, data.cats), D.OnVariant, 14.sp, modifier = Modifier.weight(1f))
                                            LtrText(UiText.amount(sv, spendCur), D.OnVariant, 13.sp)
                                            LtrText((if (sv * 100 / v == 0L) "<1" else (sv * 100 / v).toString()) + "%", D.OnVariant, 13.sp, FontWeight.Bold, Modifier.width(44.dp))
                                        }
                                    }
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
                        val barProg = remember(spendCur) { Animatable(0f) }
                        LaunchedEffect(spendCur) { barProg.animateTo(1f, tween(650)) }
                        var selWeek by remember(spendCur) { mutableStateOf<Int?>(null) }
                        Row(Modifier.fillMaxWidth().height(120.dp).testTag("stats-week-bars"), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                            weeks.forEachIndexed { i, (_, v) ->
                                Box(
                                    Modifier.weight(1f).padding(horizontal = 6.dp)
                                        .height((118 * (v.toFloat() / maxV).coerceIn(0.02f, 1f) * barProg.value).coerceAtLeast(2f).dp)
                                        .background(if (i == selWeek) (if (Theme.dark) Color(0xFFD2EBC0) else Color(0xFF3A4A2F)) else D.Green)
                                        .border(if (i == selWeek) 2.5.dp else 1.5.dp, D.Edge)
                                        .clickable { selWeek = if (selWeek == i) null else i },
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            weeks.forEach { (s, _) -> LtrText(Plans.dmy(s.toString()).substring(0, 5), D.OnVariant, 11.sp) }
                        }
                        val sw = selWeek?.let { weeks.getOrNull(it) }
                        if (sw != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Label(Stats.weekLabel(sw.first, now), D.OnSurface, 13.sp, FontWeight.SemiBold)
                                LtrText("-" + UiText.amount(sw.second, spendCur), D.Red, 13.sp, FontWeight.ExtraBold)
                            }
                        } else Label("المس أي عمود لعرض أسبوعه", D.OnVariant, 11.sp)
                    }
                }
                Card(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("أكبر 5 مصاريف", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                        val tops = Stats.topExpenses(data, spendCur, from, now, 5)
                        if (tops.isEmpty()) Label("لا توجد مصاريف في هذه الفترة.", D.OnVariant, 14.sp)
                        tops.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoundCat(t.cat, data, 36.dp)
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
                        if (ids.isEmpty()) Label("لا توجد حركات في هذه الفترة.", D.OnVariant, 14.sp)
                        ids.forEach { id ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RoundCat(id, data, 36.dp)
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
