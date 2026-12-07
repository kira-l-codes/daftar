@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kiralcodes.daftar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
private fun Glyph(size: Dp = 24.dp, color: Color = D.OnSurface, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(u: Float, c: Color, w: Float) -> Unit) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        draw(u, color, 1.8f * u)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.line(c: Color, w: Float, u: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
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
            else -> { drawCircle(c, 1.6f * u, Offset(5f * u, 12f * u)); drawCircle(c, 1.6f * u, Offset(12f * u, 12f * u)); drawCircle(c, 1.6f * u, Offset(19f * u, 12f * u)) }
        }
    }
}

@Composable
private fun CheckIcon() = Glyph { u, c, w -> line(c, w * 1.2f, u, 4f, 12.5f, 9.5f, 18f); line(c, w * 1.2f, u, 9.5f, 18f, 20f, 6.5f) }

@Composable
private fun CloseIcon() = Glyph { u, c, w -> line(c, w * 1.2f, u, 5f, 5f, 19f, 19f); line(c, w * 1.2f, u, 19f, 5f, 5f, 19f) }

@Composable
private fun ChevronIcon(down: Boolean) = Glyph(20.dp, D.OnVariant) { u, c, w ->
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
private fun CalendarIcon() = Glyph(18.dp, D.OnVariant) { u, c, w ->
    drawRoundRect(c, Offset(3.5f * u, 5f * u), Size(17f * u, 15f * u), CornerRadius(1.5f * u), style = Stroke(width = w))
    line(c, w, u, 3.5f, 10f, 20.5f, 10f); line(c, w, u, 8f, 3f, 8f, 7f); line(c, w, u, 16f, 3f, 16f, 7f)
}

@Composable
private fun TrashGlyph() = Glyph(22.dp, D.Red) { u, c, w ->
    line(c, w, u, 4f, 7f, 20f, 7f); line(c, w, u, 9f, 7f, 9f, 4f); line(c, w, u, 15f, 7f, 15f, 4f); line(c, w, u, 9f, 4f, 15f, 4f)
    drawRoundRect(c, Offset(6f * u, 7f * u), Size(12f * u, 13.5f * u), CornerRadius(1.5f * u), style = Stroke(width = w))
}

@Composable
private fun SearchIcon() = Glyph(22.dp, D.OnSurface) { u, c, w ->
    drawCircle(c, 6f * u, Offset(10.5f * u, 10.5f * u), style = Stroke(width = w)); line(c, w, u, 15f, 15f, 20f, 20f)
}

@Composable
private fun IconBox(onClick: () -> Unit, tag: String = "", content: @Composable () -> Unit) {
    Box((if (tag.isEmpty()) Modifier else Modifier.testTag(tag)).size(44.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

// ---------- rows ----------

private fun amountText(t: Tx): String = when (t.kind) {
    TxKind.EXPENSE -> "-" + UiText.amount(t.a, t.c)
    TxKind.INCOME -> "+" + UiText.amount(t.a, t.c)
    TxKind.TRANSFER -> UiText.amount(t.a, t.c)
}

private fun amountColor(t: Tx): Color = when (t.kind) {
    TxKind.EXPENSE -> D.Red
    TxKind.INCOME -> D.Green
    TxKind.TRANSFER -> D.OnSurface
}

@Composable
internal fun TxRow(t: Tx, data: LedgerData, today: LocalDate, onClick: () -> Unit) {
    val accName = data.accounts.firstOrNull { it.id == t.acc }?.name ?: "؟"
    val title = if (t.kind == TxKind.TRANSFER) "تحويل" else Cats.name(t.cat, data.cats)
    val icon = if (t.kind == TxKind.TRANSFER) "transfer" else Cats.icon(t.cat, data.cats)
    val where = if (t.kind == TxKind.TRANSFER) accName + " ← " + (data.accounts.firstOrNull { it.id == t.to }?.name ?: "؟") else accName
    val sub = where + " · " + Finance.dayText(t.d, today) + (if (t.n.isNotEmpty()) " · " + t.n else "")
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(D.Cell).background(D.Container).border(1.dp, D.Outline, D.Cell), contentAlignment = Alignment.Center) { CatIcon(icon) }
        Column(Modifier.weight(1f)) {
            Label(title, D.OnSurface, 17.sp)
            Label(sub, D.OnVariant, 12.sp)
        }
        LtrText(amountText(t), amountColor(t), 18.sp, FontWeight.SemiBold)
    }
}

// ---------- new home ----------

@Composable
internal fun FinanceHome(
    data: LedgerData, today: () -> LocalDate,
    onAccount: (String?) -> Unit, onTx: (String) -> Unit, onAllTx: () -> Unit, onDebts: () -> Unit,
    onAdd: (TxKind) -> Unit, onMenu: () -> Unit, onReports: () -> Unit,
    banner: ReleaseInfo?, onUpdate: () -> Unit, onLater: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, initialSheet: Boolean = false,
) {
    var sc by remember { mutableStateOf(Cur.USD) }
    var sheet by remember { mutableStateOf(initialSheet) }
    val now = today()
    val monthKey = now.toString().substring(0, 7)
    val (income, expense) = Finance.monthTotals(data.txs, monthKey, sc)
    val recent = Finance.recent(data.txs, 4)
    val monthLabel = Finance.monthName(now)

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onReports), contentAlignment = Alignment.Center) { BookIcon() }
                Text("دفتر", color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                Spacer(Modifier.weight(1f))
                Label(monthLabel + " " + now.year, D.OnVariant, 13.sp)
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { GearIcon() }
            }
            Rule()
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (banner != null) item { UpdateBanner(banner, onUpdate, onLater) }
                backupWarning(lastBackupMs, backupRemind, data.entries.isNotEmpty() || data.txs.isNotEmpty(), today)?.let { text -> item { Label(text, D.Red, 12.sp) } }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label("حساباتي", D.OnVariant, 15.sp, FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            data.accounts.forEach { a -> AccountCard(a, data) { onAccount(a.id) } }
                            AddAccountCard { onAccount(null) }
                        }
                    }
                }
                item {
                    Card(padding = 16.dp) {
                        Column {
                            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Label("ملخص " + monthLabel, D.OnVariant, 14.sp, modifier = Modifier.weight(1f))
                                CurToggle(sc) { sc = it }
                            }
                            Rule()
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp).defaultMinSize(minHeight = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Label("دخل", D.OnVariant, 13.sp)
                                    LtrText("+" + UiText.amount(income, sc), D.Green, 22.sp, FontWeight.SemiBold, Modifier.padding(top = 4.dp))
                                }
                                Box(Modifier.width(1.dp).height(44.dp).background(D.Outline))
                                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                    Label("مصروف", D.OnVariant, 13.sp)
                                    LtrText("-" + UiText.amount(expense, sc), D.Red, 22.sp, FontWeight.SemiBold, Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Label("آخر الحركات", D.OnVariant, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                            if (data.txs.isNotEmpty()) Label("كل الحركات", D.Green, 13.sp, FontWeight.SemiBold, Modifier.clickable(onClick = onAllTx).padding(vertical = 6.dp))
                        }
                        Box(Modifier.fillMaxWidth().clip(D.Cell).background(Color.White).border(1.dp, D.Outline, D.Cell)) {
                            if (recent.isEmpty()) {
                                Label(if (data.accounts.isEmpty()) "أضف حساباً (كاش، Whish، بنك) وبعدها سجّل أول مصروف." else "ما في حركات بعد. اضغط + لتسجيل أول مصروف.", D.OnVariant, 14.sp, modifier = Modifier.padding(16.dp))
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
                item { DebtsCard(data, onDebts) }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Box(Modifier.testTag("add-record").size(56.dp).clip(D.Cell).background(D.Ink).clickable { sheet = true }, contentAlignment = Alignment.Center) {
                Glyph(28.dp, Color.White) { u, c, w -> line(c, w * 1.2f, u, 12f, 4f, 12f, 20f); line(c, w * 1.2f, u, 4f, 12f, 20f, 12f) }
            }
        }
        if (sheet) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { sheet = false })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding()) {
                Rule()
                Label("إضافة", D.OnVariant, 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp))
                SheetRow("مصروف", D.Red, "bills") { sheet = false; onAdd(TxKind.EXPENSE) }
                Rule()
                SheetRow("دخل", D.Green, "money") { sheet = false; onAdd(TxKind.INCOME) }
                Rule()
                SheetRow("تحويل بين الحسابات", D.OnSurface, "transfer") { sheet = false; onAdd(TxKind.TRANSFER) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SheetRow(text: String, color: Color, icon: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(D.Cell).background(D.Container).border(1.dp, D.Outline, D.Cell), contentAlignment = Alignment.Center) { CatIcon(icon, color) }
        Label(text, color, 18.sp, FontWeight.SemiBold)
    }
}

@Composable
private fun AccountCard(a: Account, data: LedgerData, onClick: () -> Unit) {
    val lines = Cur.entries.mapNotNull { c -> Finance.balance(data, a.id, c).let { b -> if (b != 0L) c to b else null } }.ifEmpty { listOf(Cur.USD to 0L) }
    Column(
        Modifier.width(80.dp).height(96.dp).clip(D.Cell).background(Color.White).border(1.dp, D.Outline, D.Cell).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Label(a.name, D.OnSurface, 13.sp, FontWeight.Medium)
        Column {
            lines.forEachIndexed { i, (c, b) ->
                LtrText((if (b < 0) "-" else "") + UiText.amount(Math.abs(b), c), if (b < 0) D.Red else D.Ink, if (i == 0) 15.sp else 10.sp, if (i == 0) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun AddAccountCard(onClick: () -> Unit) {
    Box(
        Modifier.width(80.dp).height(96.dp).clip(D.Cell).clickable(onClick = onClick).drawBehind {
            drawRoundRect(D.OnVariant, cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        },
        contentAlignment = Alignment.Center,
    ) { Label("+ حساب", D.OnVariant, 13.sp) }
}

@Composable
private fun DebtsCard(data: LedgerData, onClick: () -> Unit) {
    val shown = Cur.entries.map { it to Ledger.totals(data.entries, it) }.filter { it.second.owed > 0 || it.second.owe > 0 }
    Box(Modifier.fillMaxWidth().clip(D.Cell).background(Color.White).border(1.dp, D.Outline, D.Cell).clickable(onClick = onClick).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("الديون", D.OnSurface, 15.sp, FontWeight.SemiBold)
                if (shown.isEmpty()) Label("ما في ديون مفتوحة", D.OnVariant, 14.sp)
                shown.forEach { (c, t) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label("لي " + UiText.amount(t.owed, c), D.Green, 17.sp, FontWeight.SemiBold)
                        Box(Modifier.width(1.dp).height(16.dp).background(D.Outline))
                        Label("عليّ " + UiText.amount(t.owe, c), D.Red, 17.sp, FontWeight.SemiBold)
                    }
                }
            }
            ChevronIcon(down = false)
        }
    }
}

// ---------- all movements ----------

@Composable
internal fun TxListScreen(data: LedgerData, today: () -> LocalDate, onBack: () -> Unit, onTx: (String) -> Unit) {
    val list = Finance.newestFirst(data.txs)
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBox(onBack) { ArrowIcon() }
            Text("الحركات", color = D.OnSurface, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
        Rule()
        if (list.isEmpty()) {
            Label("ما في حركات بعد.", D.OnVariant, 15.sp, modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                item {
                    Box(Modifier.fillMaxWidth().clip(D.Cell).background(Color.White).border(1.dp, D.Outline, D.Cell)) {
                        Column { list.forEachIndexed { i, t -> if (i > 0) Rule(); TxRow(t, data, today()) { onTx(t.id) } } }
                    }
                }
            }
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
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = "اكتب اسم الحساب."; return }
        if (data.accounts.any { it.id != existing?.id && it.name.trim().equals(n, ignoreCase = true) }) { error = "في حساب بنفس الاسم."; return }
        val ou = if (usd.isBlank()) 0L else Ledger.parseAmount(usd, Cur.USD) ?: run { error = "الرصيد بالدولار مش مفهوم."; return }
        val ol = if (lbp.isBlank()) 0L else Ledger.parseAmount(lbp, Cur.LBP) ?: run { error = "الرصيد بالليرة مش مفهوم."; return }
        val acc = Account(existing?.id ?: newId(), n.take(40), ou, ol)
        onSave(data.copy(accounts = if (existing == null) data.accounts + acc else data.accounts.map { if (it.id == acc.id) acc else it }))
    }

    Column(Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar(if (existing != null) "تعديل الحساب" else "حساب جديد", onBack)
        Labeled("اسم الحساب") { Boxed { TextBox(name, { name = it.take(40) }, "كاش، Whish، حساب البنك...", Modifier.fillMaxWidth().padding(vertical = 14.dp)) } }
        Labeled("الرصيد الحالي بالدولار (اختياري)") {
            Boxed { TextBox(usd, { usd = Ledger.cleanTyping(it, Cur.USD) }, "0", Modifier.fillMaxWidth().padding(vertical = 14.dp), keyboard = KeyboardType.Decimal, transform = ThousandsTransform) }
        }
        Labeled("الرصيد الحالي بالليرة (اختياري)") {
            Boxed { TextBox(lbp, { lbp = Ledger.cleanTyping(it, Cur.LBP) }, "0", Modifier.fillMaxWidth().padding(vertical = 14.dp), keyboard = KeyboardType.Decimal, transform = ThousandsTransform) }
        }
        Text("الرصيد بيتغيّر لحاله مع كل مصروف ودخل وتحويل. الدولار والليرة بيضلوا منفصلين.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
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
            text = { Text(if (n == 0) "ما في حركات على هالحساب." else "رح تنحذف معه " + UiText.count(n, "حركة وحدة", "حركات") + " (التحويلات منه وإليه كمان). الديون ما بتتأثر.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(Finance.deleteAccount(data, existing.id)) }) { Text("حذف", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

// ---------- add record: expense / income / transfer ----------

@Composable
private fun PickBox(label: String, modifier: Modifier, icon: String? = null, onClick: () -> Unit) {
    Row(
        modifier.height(48.dp).clip(D.Cell).background(D.Low).border(1.dp, D.Outline, D.Cell).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) CatIcon(icon, D.OnVariant, 20.dp)
        Label(label, D.OnSurface, 15.sp, modifier = Modifier.weight(1f))
        ChevronIcon(down = true)
    }
}

@Composable
private fun SmallChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(D.Cell).background(if (on) D.Ink else D.Low).border(1.dp, if (on) D.Ink else D.Outline, D.Cell).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, if (on) Color.White else D.OnSurface, 13.sp) }
}

@Composable
private fun Key(k: String, modifier: Modifier, onPress: () -> Unit) {
    val op = k == "÷" || k == "×" || k == "-" || k == "+"
    Box(
        modifier.height(49.dp).clip(D.Cell).background(if (op) D.Container else Color.White).border(1.dp, D.Outline, D.Cell).clickable(onClick = onPress),
        contentAlignment = Alignment.Center,
    ) {
        if (k == "⌫") BackspaceIcon() else Text(k, color = D.OnSurface, fontFamily = Display, fontSize = if (op) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun TxEditor(
    data: LedgerData, txId: String?, kind0: TxKind, lastCur: Cur?, onLastCur: (Cur) -> Unit, startInCategories: Boolean = false,
    today: () -> LocalDate, newId: () -> String,
    onClose: () -> Unit, onSave: (LedgerData) -> Unit, onChangeData: (LedgerData) -> Unit, onNewAccount: () -> Unit,
) {
    val existing = data.txs.firstOrNull { it.id == txId }
    val accounts = data.accounts
    var kind by remember { mutableStateOf(existing?.kind ?: kind0) }
    var expr by remember { mutableStateOf(existing?.let { Calc.fromMinor(it.a, it.c) } ?: "") }
    var cur by remember { mutableStateOf(existing?.c ?: lastCur ?: Cur.USD) }
    var acc by remember { mutableStateOf(existing?.acc ?: data.txs.lastOrNull()?.acc?.takeIf { id -> accounts.any { it.id == id } } ?: accounts.firstOrNull()?.id ?: "") }
    var to by remember { mutableStateOf(existing?.to?.takeIf { it.isNotEmpty() } ?: accounts.firstOrNull { it.id != acc }?.id ?: "") }
    var cat by remember { mutableStateOf(existing?.cat ?: "") }
    var date by remember { mutableStateOf(existing?.let { LocalDate.parse(it.d) } ?: today()) }
    var note by remember { mutableStateOf(existing?.n ?: "") }
    var error by remember { mutableStateOf("") }
    var pickAcc by remember { mutableStateOf(0) }
    var pickCat by remember { mutableStateOf(startInCategories) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    BackHandler(enabled = pickCat) { pickCat = false }
    if (pickCat) {
        CategoryPicker(data, if (kind == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE, cat, newId, onPick = { cat = it; pickCat = false }, onBack = { pickCat = false }, onChangeData = onChangeData)
        return
    }

    val accent = when (kind) { TxKind.EXPENSE -> D.Red; TxKind.INCOME -> D.Green; TxKind.TRANSFER -> D.Ink }

    fun commit() {
        val minor = Calc.minor(expr, cur)
        when {
            minor == null -> { error = "اكتب مبلغاً صحيحاً."; return }
            accounts.none { it.id == acc } -> { error = "اختر حساباً (أو أضف واحداً)."; return }
            kind == TxKind.TRANSFER && accounts.none { it.id == to } -> { error = "التحويل بدو حسابين."; return }
            kind == TxKind.TRANSFER && to == acc -> { error = "اختر حسابين مختلفين."; return }
        }
        val tx = Tx(
            existing?.id ?: newId(), kind, acc, if (kind == TxKind.TRANSFER) to else "", cur, minor!!,
            if (kind == TxKind.TRANSFER) "" else cat, date.toString(), note.trim(),
        )
        onLastCur(cur)
        onSave(data.copy(txs = if (existing == null) data.txs + tx else data.txs.map { if (it.id == tx.id) tx else it }))
    }

    fun ok() {
        if (Calc.hasOperator(expr)) {
            val m = Calc.minor(expr, cur)
            if (m == null) error = "اكتب مبلغاً صحيحاً." else { expr = Calc.fromMinor(m, cur); error = "" }
        } else commit()
    }

    fun accLabel(id: String): String = accounts.firstOrNull { it.id == id }?.let { a ->
        val b = Finance.balance(data, a.id, cur)
        a.name + " · " + (if (b < 0) "-" else "") + UiText.amount(Math.abs(b), cur)
    } ?: "اختر حساباً"

    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconBox(onClose) { CloseIcon() }
            if (existing != null) IconBox({ confirmDelete = true }) { TrashGlyph() }
            IconBox({ ok() }, tag = "save-record") { CheckIcon() }
        }
        Rule()
        Row(Modifier.fillMaxWidth().padding(16.dp).clip(D.Cell).background(D.Low).border(1.dp, D.Outline, D.Cell).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(TxKind.INCOME to "دخل", TxKind.EXPENSE to "مصروف", TxKind.TRANSFER to "تحويل").forEach { (k, label) ->
                val on = k == kind
                val color = if (!on) D.OnVariant else when (k) { TxKind.EXPENSE -> D.Red; TxKind.INCOME -> D.Green; TxKind.TRANSFER -> D.Ink }
                Box(
                    Modifier.weight(1f).height(40.dp).clip(D.Cell).then(if (on) Modifier.background(D.Surface).border(1.dp, D.Outline, D.Cell) else Modifier)
                        .clickable {
                            if ((k == TxKind.INCOME) != (kind == TxKind.INCOME)) cat = ""
                            kind = k; error = ""
                        },
                    contentAlignment = Alignment.Center,
                ) { Label(label, color, 15.sp, FontWeight.SemiBold) }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val shown = Calc.display(expr)
            LtrText(shown, accent, if (shown.length > 16) 30.sp else if (shown.length > 10) 40.sp else 56.sp, FontWeight.Bold)
            if (Calc.hasOperator(expr)) {
                Calc.minor(expr, cur)?.let { LtrText("= " + UiText.amount(it, cur), D.OnVariant, 15.sp, modifier = Modifier.padding(top = 2.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            CurToggle(cur) { cur = it }
        }
        Rule()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Finance.mostUsed(data.txs, inKind, data.cats, 4).forEach { id -> SmallChip(Cats.chipName(id, data.cats), cat == id) { cat = id } }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    TextBox(note, { note = it.take(200) }, "ملاحظة (اختياري)", Modifier.fillMaxWidth().padding(vertical = 10.dp), size = 15)
                    Rule()
                }
                Row(
                    Modifier.height(44.dp).clip(D.Cell).background(D.Low).border(1.dp, D.Outline, D.Cell).clickable { pickDate = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CalendarIcon()
                    Label(Finance.dayText(date.toString(), today()), D.OnSurface, 13.sp)
                }
            }
            if (error.isNotEmpty()) Label(error, D.Red, 14.sp)
        }
        Rule()
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.fillMaxWidth().background(D.Low).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"), listOf("1", "2", "3", "-"), listOf(".", "0", "⌫", "+")).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { k -> Key(k, Modifier.weight(1f)) { expr = Calc.press(expr, k); error = "" } }
                    }
                }
            }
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
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف هالحركة؟") },
            text = { Text("بيرجع رصيد الحساب كأنها ما صارت.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(data.copy(txs = data.txs.filterNot { it.id == existing.id })) }) { Text("حذف", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

// ---------- category picker ----------

@Composable
private fun CategoryPicker(
    data: LedgerData, kind: TxKind, selected: String, newId: () -> String,
    onPick: (String) -> Unit, onBack: () -> Unit, onChangeData: (LedgerData) -> Unit,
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
                                    Modifier.weight(1f).height(48.dp).clip(D.Cell).background(D.Low).border(1.dp, if (id == selected) D.Ink else D.Outline, D.Cell).clickable { onPick(id) }.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(D.Container), contentAlignment = Alignment.Center) { CatIcon(Cats.icon(id, data.cats), D.OnVariant, 18.dp) }
                                    Label(Cats.chipName(id, data.cats), D.OnSurface, 13.sp)
                                }
                            }
                        }
                    }
                    Rule()
                    Label("كل الفئات", D.OnVariant, 13.sp, modifier = Modifier.padding(16.dp))
                    Rule()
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
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(D.Container), contentAlignment = Alignment.Center) { CatIcon(g.icon, D.OnVariant) }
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
                Box(Modifier.fillMaxWidth().clickable { adding = true }.padding(20.dp), contentAlignment = Alignment.Center) { Label("+ فئة جديدة", D.OnSurface, 15.sp, FontWeight.Bold) }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var parent by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("فئة جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextBox(name, { name = it.take(40) }, "اسم الفئة", Modifier.fillMaxWidth().padding(vertical = 8.dp))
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
                        val c = Category(newId(), n, parent, kind == TxKind.INCOME)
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
