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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/**
 * The person account screen, built from the approved Stitch screen "حساب طارق - دفتر الديون":
 * header, one balance card per currency, balance chart, entries by month, and the action bar.
 * Colors and sizes come from [D] (the home design tokens). The add buttons use the design's light green and light red.
 */
private val AddGreenBg: Color get() = if (Theme.dark) Color(0xFF2B3926) else Color(0xFFADEEC7)
private val AddGreenText: Color get() = if (Theme.dark) Color(0xFFC3E8AC) else Color(0xFF002112)
private val AddRedBg: Color get() = if (Theme.dark) Color(0xFF45282A) else Color(0xFFFFDAD6)
private val AddRedText: Color get() = if (Theme.dark) Color(0xFFFFB9AA) else Color(0xFF410002)
internal val Months = listOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")

/** "24/05/2024": day/month/year, Western digits. Falls back to the stored text for a bad date. */
internal fun arabicDate(iso: String): String {
    if (!Ledger.validDate(iso)) return iso
    val d = LocalDate.parse(iso)
    return "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
}

private fun arabicMonth(iso: String): String {
    if (!Ledger.validDate(iso)) return iso
    val d = LocalDate.parse(iso)
    return "%02d/%04d".format(d.monthValue, d.year)
}

@Composable
internal fun PersonView(
    data: LedgerData, person: Person,
    onBack: () -> Unit, onMenu: () -> Unit, onAdd: (String) -> Unit, onSettle: () -> Unit, onEdit: (String) -> Unit,
    onChange: (LedgerData) -> Unit, today: () -> LocalDate, onWhatsApp: () -> Unit, onStatement: () -> Unit,
) {
    val mine = data.entries.filter { it.p == person.id }
    val has = Cur.entries.filter { c -> mine.any { it.c == c } }
    var chartCur by remember { mutableStateOf<Cur?>(null) }
    var range by remember { mutableStateOf(ChartRange.MONTH) }
    var undoEntry by remember { mutableStateOf<Entry?>(null) }
    var linking by remember { mutableStateOf<Entry?>(null) }
    val shownCur = chartCur?.takeIf { it in has } ?: has.firstOrNull() ?: Cur.USD
    val list = mine.sortedWith(compareBy<Entry>({ it.d }, { it.id }).reversed())

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 1) Header: back arrow (start), name with initial (center), edit pencil (end)
            Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp)) {
                Box(Modifier.align(Alignment.CenterStart).size(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack), contentAlignment = Alignment.Center) { ArrowIcon() }
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(D.Container).border(1.dp, D.Outline, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Label(person.name.trim().take(1), D.OnSurface, 13.sp, FontWeight.SemiBold)
                    }
                    Label(person.name, D.OnSurface, 22.sp, FontWeight.Bold, Modifier.weight(1f, fill = false))
                }
                Box(Modifier.align(Alignment.CenterEnd).size(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) { PencilIcon(D.OnVariant) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (has.isEmpty()) {
                    Card { Label("لا توجد قيود لهذا الشخص بعد.", D.OnVariant, 15.sp) }
                } else {
                    // 2) one balance card per currency, never merged
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        has.forEach { c -> BalanceCard(c, mine.filter { it.c == c }, Modifier.weight(1f)) }
                        if (has.size == 1) Spacer(Modifier.weight(1f))
                    }
                    // 3) balance chart for this person
                    ChartCard(data, shownCur, person.id, range, { range = it }, today, onCur = { chartCur = it })
                    // 4) entries by month
                    EntriesCard(list, data.accounts, today, onEdit, onLink = { linking = it }) { e ->
                        onChange(data.copy(entries = data.entries.filterNot { it.id == e.id }))
                        undoEntry = e
                    }
                }
            }
            // 5) action bar
            Rule()
            Column(Modifier.fillMaxWidth().background(D.Surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionButton("\u2212", "سلّفت له", AddRedBg, D.Red, AddRedText, Modifier.weight(1f)) { onAdd(DebtKind.LEND) }
                    ActionButton("+", "سدّد لي", AddGreenBg, D.Green, AddGreenText, Modifier.weight(1f)) { onAdd(DebtKind.GOT) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionButton(null, "تسديد", D.Low, D.Outline, D.OnSurface, Modifier.weight(1f), icon = { PersonCheckIcon() }, onClick = onSettle)
                    ActionButton(null, "تذكير واتساب", D.Low, D.Outline, D.OnSurface, Modifier.weight(1.1f), icon = { WhatsAppIcon() }, onClick = onWhatsApp)
                    Box(Modifier.size(44.dp).hard(D.Low).clickable(onClick = onStatement), contentAlignment = Alignment.Center) { ShareIcon() }
                }
            }
        }
        linking?.let { e ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { linking = null },
                title = { androidx.compose.material3.Text("ربط القيد بحساب") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.material3.Text(
                            (if (e.s > 0) "سينقص" else "سيزيد") + " رصيد الحساب " + UiText.amount(e.a, e.c) + ". الرصيد الحالي للحساب سيتغيّر.",
                        )
                        data.accounts.forEach { a ->
                            androidx.compose.material3.TextButton(onClick = {
                                onChange(data.copy(entries = data.entries.map { if (it.id == e.id) it.copy(acc = a.id) else it }))
                                linking = null
                            }) { androidx.compose.material3.Text(a.name) }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { androidx.compose.material3.TextButton(onClick = { linking = null }) { androidx.compose.material3.Text("إلغاء") } },
            )
        }
        undoEntry?.let { e ->
            androidx.compose.runtime.LaunchedEffect(e) {
                kotlinx.coroutines.delay(6000)
                undoEntry = null
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 130.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(D.Cell).background(D.Ink).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label("تم حذف القيد", Theme.OnAccent, 15.sp, modifier = Modifier.weight(1f))
                    Text("تراجع", color = Theme.OnAccent, fontFamily = Display, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                        onChange(data.copy(entries = data.entries + e))
                        undoEntry = null
                    }.padding(6.dp))
                    Text("✕", color = if (Theme.dark) Color(0xFF6B6154) else Color(0xFFB9B2A6), fontSize = 15.sp, modifier = Modifier.clickable { undoEntry = null }.padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun BalanceCard(c: Cur, entries: List<Entry>, modifier: Modifier) {
    val owed = entries.filter { it.s > 0 }.sumOf { it.a }
    val owe = entries.filter { it.s < 0 }.sumOf { it.a }
    val net = owed - owe
    Column(modifier.hard(D.Low).padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Label(if (c == Cur.USD) "الدولار الأمريكي" else "الليرة اللبنانية", D.OnVariant, 12.sp, FontWeight.Medium)
            if (c == Cur.USD) Label("$", D.OnSurface, 18.sp, FontWeight.SemiBold) else Label("ل.ل", D.OnSurface, 14.sp, FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp)); Rule(); Spacer(Modifier.height(10.dp))
        val shown = signedAmount(net, c)
        val size = if (c == Cur.USD) (if (shown.length <= 8) 26.sp else if (shown.length <= 11) 20.sp else 16.sp) else (if (shown.length <= 12) 20.sp else if (shown.length <= 15) 17.sp else 14.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LtrText(shown, tone(net), size, FontWeight.Bold) }
        Spacer(Modifier.height(10.dp)); Rule(); Spacer(Modifier.height(8.dp))
        SideRow("لي", signedAmount(owed, c), if (owed == 0L) D.OnVariant else D.Green, c)
        Spacer(Modifier.height(4.dp))
        SideRow("عليّ", signedAmount(-owe, c), if (owe == 0L) D.OnVariant else D.Red, c)
    }
}

@Composable
private fun SideRow(label: String, value: String, color: Color, c: Cur) {
    val size = if (c == Cur.USD) (if (value.length <= 9) 13.sp else 11.sp) else (if (value.length <= 13) 12.sp else if (value.length <= 16) 10.sp else 9.sp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Label(label + ":", D.OnVariant, 11.sp, FontWeight.Medium)
        Spacer(Modifier.width(4.dp))
        LtrText(value, color, size, FontWeight.Medium)
    }
}

@Composable
private fun EntriesCard(list: List<Entry>, accounts: List<Account>, today: () -> LocalDate, onEdit: (String) -> Unit, onLink: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Label("سجل القيود", D.OnSurface, 18.sp, FontWeight.SemiBold)
            Label(UiText.count(list.size, "قيد واحد", "قيود"), D.OnVariant, 11.sp, FontWeight.Medium)
        }
        Rule()
        var lastMonth = ""
        list.forEach { e ->
            val month = e.d.take(7)
            if (month != lastMonth) {
                lastMonth = month
                Label(arabicMonth(e.d), D.OnVariant, 12.sp, FontWeight.Medium, Modifier.padding(top = 14.dp, bottom = 8.dp))
            }
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).hard(Theme.Raised)) {
                EntryRow(e, accounts, today, onEdit, onLink, onDelete)
            }
        }
    }
}

@Composable
private fun EntryRow(e: Entry, accounts: List<Account>, today: () -> LocalDate, onEdit: (String) -> Unit, onLink: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    val tint = if (e.s > 0) D.Green else D.Red
    val accName = accounts.firstOrNull { it.id == e.acc }?.name
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(e.n.ifEmpty { DebtKind.label(e.k) ?: if (e.s > 0) "لي عنده" else "له عندي" }, D.OnSurface, 15.sp, FontWeight.SemiBold)
            Label(arabicDate(e.d) + (if (e.tm.isNotEmpty()) " " + TimeFmt.show(e.tm) else "") + " · " + (accName ?: "بدون حساب"), D.OnVariant, 12.sp)
            if (accName == null && accounts.isNotEmpty()) {
                Box(Modifier.padding(top = 4.dp).clip(D.Cell).border(1.dp, D.Outline, D.Cell).clickable { onLink(e) }.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Label("ربط بحساب", D.OnSurface, 12.sp, FontWeight.SemiBold)
                }
            }
            if (e.due.isNotEmpty()) Label("الاستحقاق: " + arabicDate(e.due) + (if (e.dueTm.isNotEmpty()) " · " + TimeFmt.show(e.dueTm) else ""), if (e.due < today().toString()) D.Red else D.OnVariant, 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        LtrText(signedAmount(e.s * e.a, e.c), tint, if (e.c == Cur.USD) 18.sp else 15.sp, FontWeight.SemiBold)
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onEdit(e.id) }, contentAlignment = Alignment.Center) { PencilIcon(D.OnVariant, 16) }
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onDelete(e) }, contentAlignment = Alignment.Center) { TrashIcon() }
    }
}

@Composable
private fun ActionButton(mark: String?, text: String, bg: Color, border: Color, fg: Color, modifier: Modifier, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier.defaultMinSize(minHeight = 44.dp).clip(D.Cell).background(bg).border(1.dp, border, D.Cell).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (mark != null) { Label(mark, fg, 16.sp, FontWeight.Bold); Spacer(Modifier.width(8.dp)) }
        icon?.let { it(); Spacer(Modifier.width(6.dp)) }
        Label(text, fg, 14.sp, FontWeight.Medium)
    }
}

// ---------- icons, drawn so no icon library is needed ----------

@Composable
internal fun ArrowIcon() {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val c = D.OnSurface
        drawLine(c, Offset(4f * u, 12f * u), Offset(20f * u, 12f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(20f * u, 12f * u), Offset(13.5f * u, 5.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(20f * u, 12f * u), Offset(13.5f * u, 18.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
    }
}

@Composable
internal fun PencilIcon(color: Color = D.OnVariant, sizeDp: Int = 20) {
    Canvas(Modifier.size(sizeDp.dp)) {
        val u = size.width / 24f
        drawLine(color, Offset(5f * u, 19f * u), Offset(17f * u, 7f * u), strokeWidth = 3.4f * u, cap = StrokeCap.Butt)
        drawLine(color, Offset(17f * u, 7f * u), Offset(19.5f * u, 4.5f * u), strokeWidth = 3.4f * u, cap = StrokeCap.Round)
        drawLine(color, Offset(4f * u, 21f * u), Offset(11f * u, 21f * u), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
    }
}

@Composable
private fun TrashIcon() {
    Canvas(Modifier.size(16.dp)) {
        val u = size.width / 24f
        val c = D.OnVariant
        val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(c, Offset(4f * u, 6.5f * u), Offset(20f * u, 6.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(9f * u, 6.5f * u), Offset(9f * u, 3.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(15f * u, 6.5f * u), Offset(15f * u, 3.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(9f * u, 3.5f * u), Offset(15f * u, 3.5f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawRoundRect(c, topLeft = Offset(6f * u, 8.5f * u), size = androidx.compose.ui.geometry.Size(12f * u, 12f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * u), style = st)
    }
}

@Composable
private fun PersonCheckIcon() {
    Canvas(Modifier.size(18.dp)) {
        val u = size.width / 24f
        val c = D.OnSurface
        drawCircle(c, radius = 9f * u, center = Offset(12f * u, 12f * u), style = Stroke(width = 1.8f * u))
        drawLine(c, Offset(8f * u, 12.5f * u), Offset(10.8f * u, 15.3f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(10.8f * u, 15.3f * u), Offset(16f * u, 9f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    }
}

@Composable
private fun WhatsAppIcon() {
    Canvas(Modifier.size(18.dp)) {
        val u = size.width / 24f
        val g = D.Green
        drawCircle(g, radius = 9.2f * u, center = Offset(12f * u, 11.5f * u), style = Stroke(width = 2f * u))
        drawLine(g, Offset(3.5f * u, 21f * u), Offset(5.6f * u, 16f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawLine(g, Offset(3.5f * u, 21f * u), Offset(8.6f * u, 19.2f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawCircle(g, radius = 2.6f * u, center = Offset(12f * u, 11.5f * u))
    }
}

@Composable
private fun ShareIcon() {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val c = D.OnSurface
        drawLine(c, Offset(12f * u, 15f * u), Offset(12f * u, 3.5f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(12f * u, 3.5f * u), Offset(8f * u, 7.5f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(12f * u, 3.5f * u), Offset(16f * u, 7.5f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(6f * u, 11f * u), Offset(6f * u, 20f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(6f * u, 20f * u), Offset(18f * u, 20f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
        drawLine(c, Offset(18f * u, 20f * u), Offset(18f * u, 11f * u), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
    }
}
