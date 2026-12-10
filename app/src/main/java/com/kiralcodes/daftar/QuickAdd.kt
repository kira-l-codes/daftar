@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.kiralcodes.daftar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * 1.22.0: the quick entry, from the approved Stitch screen "إضافة سريعة".
 *
 * The amount comes first and the app's own calculator keypad is always open under it, so a movement is: amount,
 * maybe a category chip, save. Every other field is optional. The category starts empty ("بدون فئة") and the movements
 * list offers one tap to classify it later; the note suggests the category a movement with the same word had before;
 * the account and the date keep the app's usual defaults.
 *
 * Nothing new is stored: a quick entry is an ordinary movement with an empty category, so old backups and older
 * versions of Daftar read it exactly as before.
 */
@Composable
internal fun QuickAddScreen(
    data: LedgerData, kind0: TxKind, accPreset: String = "", lastCur: Cur?, onLastCur: (Cur) -> Unit,
    today: () -> LocalDate, newId: () -> String,
    onClose: () -> Unit, onSave: (LedgerData) -> Unit, onChangeData: (LedgerData) -> Unit,
    onNewAccount: () -> Unit, onDetails: () -> Unit,
) {
    val accounts = data.accounts
    var kind by remember { mutableStateOf(if (kind0 == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE) }
    var expr by remember { mutableStateOf("") }
    var cur by remember { mutableStateOf(lastCur ?: Cur.USD) }
    var cat by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var labels by remember { mutableStateOf(emptyList<String>()) }
    var date by remember { mutableStateOf(today()) }
    var acc by remember {
        mutableStateOf(
            accPreset.takeIf { id -> accounts.any { it.id == id } }
                ?: data.txs.lastOrNull()?.acc?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull()?.id ?: "",
        )
    }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var pickAcc by remember { mutableStateOf(false) }
    var pickCat by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var warn by remember { mutableStateOf<Pair<Tx, LedgerData>?>(null) }
    val accent = if (kind == TxKind.INCOME) D.Green else D.Red
    val inKind = if (kind == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE
    val chips = Finance.mostUsed(data.txs, inKind, data.cats, 4)
    val suggestion = if (cat.isEmpty()) Finance.suggestCat(data.txs, inKind, note, data.cats) else null

    androidx.activity.compose.BackHandler(enabled = pickCat) { pickCat = false }
    if (pickCat) {
        CategoryPicker(
            data, inKind, cat, newId,
            onPick = { cat = it; pickCat = false; error = "" },
            onBack = { pickCat = false },
            onChangeData = onChangeData,
        )
        return
    }

    fun commit() {
        val minor = Calc.minor(expr, cur)
        when {
            minor == null -> { error = "اكتب مبلغاً صحيحاً."; return }
            accounts.none { it.id == acc } -> { error = "اختر حساباً (أو أضف واحداً)."; return }
        }
        val now = LocalTime.now()
        val tx = Tx(
            newId(), kind, acc, "", cur, minor!!, cat, date.toString(), note.trim(), "%02d:%02d".format(now.hour, now.minute),
            labels = labels,
        )
        onLastCur(cur)
        val next = data.copy(txs = data.txs + tx)
        // Same rule as the full editor: a save that takes the account below zero in this currency asks first.
        val after = Finance.balanceAfterSave(data, tx)
        if (after != null && after < 0L) { warn = tx to next; return }
        onSave(next)
    }

    val dayLabel = Finance.dayText(date.toString(), today()).let { d ->
        if (d == Plans.dmy(date.toString())) d else d + " · " + Plans.dmy(date.toString())
    }

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(58.dp), contentAlignment = Alignment.CenterStart) { IconBox(onClose, tag = "quick-close") { CloseXGlyph() } }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("إضافة سريعة", color = D.OnSurface, fontFamily = Display, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
                Box(Modifier.width(70.dp), contentAlignment = Alignment.CenterEnd) {
                    // The full editor stays one tap away: it is the only place for a transfer, a chosen time or a linked income.
                    Box(Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).clickable { onDetails() }.testTag("quick-details").padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Label("تفاصيل", D.OnVariant, 13.sp, FontWeight.Bold)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(TxKind.EXPENSE to "مصروف", TxKind.INCOME to "دخل").forEach { (k, label) ->
                        val on = k == kind
                        val fill = if (k == TxKind.INCOME) D.Green else D.Red
                        Box(
                            Modifier.weight(1f).height(42.dp).clip(D.Cell).then(if (on) Modifier.background(fill) else Modifier)
                                .clickable { if (k != kind) { kind = k; cat = "" }; error = "" }.testTag("quick-kind-" + k.id),
                            contentAlignment = Alignment.Center,
                        ) { Label(label, if (on) Theme.OnAccent else fill, 15.sp, FontWeight.SemiBold) }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(146.dp).hard(accent.copy(alpha = 0.16f).compositeOver(D.Surface)).testTag("amount-panel"),
                    contentAlignment = Alignment.Center,
                ) {
                    val shown = Calc.display(expr)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        val big = if (shown.length > 16) 30 else if (shown.length > 10) 40 else 48
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LtrText(shown, accent, big.sp, FontWeight.Bold)
                            // The currency sits beside the amount, as the approved screen draws it.
                            Label(if (cur == Cur.USD) "$" else "ل.ل", accent, (big * 0.45f).sp, FontWeight.Bold)
                        }
                        if (Calc.hasOperator(expr)) {
                            Calc.minor(expr, cur)?.let { LtrText("= " + UiText.amount(it, cur), D.OnVariant, 14.sp, modifier = Modifier.padding(top = 2.dp)) }
                        }
                        Spacer(Modifier.height(10.dp))
                        CurToggle(cur, Modifier.testTag("cur-toggle")) { cur = it }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    chips.forEach { id ->
                        QuickChip(Cats.chipName(id, data.cats), Cats.icon(id, data.cats), cat == id, Modifier.weight(1f)) {
                            cat = if (cat == id) "" else id
                            error = ""
                        }
                    }
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, D.Edge, RoundedCornerShape(10.dp))
                            .clickable { creating = !creating }.testTag("quick-new-cat"),
                        contentAlignment = Alignment.Center,
                    ) { PlusGlyph(D.OnSurface, 16.dp) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.height(32.dp).hard(D.Low, shadow = 0.dp, radius = 8.dp, thick = 1.5.dp).clickable { pickCat = true }.testTag("quick-all-cats").padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Label("+ إضافة", D.OnSurface, 12.sp, FontWeight.Bold) }
                    Spacer(Modifier.weight(1f))
                    if (suggestion != null) {
                        Label(
                            "فئة مقترحة: " + Cats.chipName(suggestion, data.cats), D.OnVariant, 12.sp,
                            modifier = Modifier.testTag("quick-suggest").clickable { cat = suggestion; error = "" },
                        )
                    } else if (cat.isEmpty()) {
                        Label("بدون فئة · تُصنَّف لاحقاً", D.OnVariant, 12.sp, modifier = Modifier.testTag("quick-unclassified"))
                    } else {
                        Label("الفئة: " + Cats.name(cat, data.cats), D.OnVariant, 12.sp, modifier = Modifier.testTag("quick-cat"))
                    }
                }
                // 1.24.0: quick add keeps one row of tags, and only once the user actually has some.
                if (data.labels.isNotEmpty()) TagRow(
                    data, labels,
                    onToggle = { id -> labels = if (id in labels) labels - id else labels + id },
                    onCreate = { name, col ->
                        val (next, tag) = Tags.add(data, name, col, newId)
                        if (tag != null) { onChangeData(next); labels = labels + tag.id }
                    },
                )
                Row(Modifier.fillMaxWidth().height(48.dp).hard(D.Low).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteGlyph()
                    TextBox(note, { note = it.take(200) }, "ملاحظة (اختياري)", Modifier.weight(1f).testTag("quick-note"), size = 15)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).height(44.dp).hard(D.Low).clickable { pickDate = true }.testTag("quick-date").padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CalendarIcon()
                        Label(dayLabel, D.OnSurface, 13.sp, FontWeight.Bold)
                    }
                    Row(
                        Modifier.height(44.dp).hard(D.Low).clickable { pickAcc = true }.testTag("quick-acc").padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CatIcon("wallet", D.OnVariant, 16.dp)
                        Label(accounts.firstOrNull { it.id == acc }?.name ?: "اختر حساباً", D.OnSurface, 13.sp, FontWeight.Bold)
                    }
                }
                if (error.isNotEmpty()) Label(error, D.Red, 13.sp)
                Spacer(Modifier.height(2.dp))
            }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(56.dp).hard(accent).clickable { commit() }.testTag("save-record"),
                contentAlignment = Alignment.Center,
            ) { Label("حفظ", Theme.OnAccent, 18.sp, FontWeight.ExtraBold) }
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            if (creating) {
                InlineCatCard(
                    income = kind == TxKind.INCOME, newId = newId,
                    onCancel = { creating = false },
                    onCreate = { c ->
                        onChangeData(data.copy(cats = data.cats + c))
                        cat = c.id
                        creating = false
                        error = ""
                    },
                )
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(Modifier.fillMaxWidth().background(D.Low).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // The app's own keypad (1.19.2): digits with + - × ÷ and no "=" key; the save button works out an open sum.
                        listOf(listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"), listOf("1", "2", "3", "-"), listOf(".", "0", "⌫", "+")).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { k -> QuickKey(k, Modifier.weight(1f), accent) { expr = Calc.press(expr, k); error = "" } }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickAcc) {
        AlertDialog(
            onDismissRequest = { pickAcc = false },
            title = { Text("الحساب") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    accounts.forEach { a ->
                        val b = Finance.balance(data, a.id, cur)
                        Text(
                            a.name + " · " + (if (b < 0) "-" else "") + UiText.amount(Math.abs(b), cur),
                            fontSize = 17.sp, fontWeight = if (a.id == acc) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable { acc = a.id; pickAcc = false; error = "" }.padding(vertical = 12.dp),
                        )
                    }
                    Text(
                        "+ حساب جديد", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable { pickAcc = false; onNewAccount() }.padding(vertical = 12.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { pickAcc = false }) { Text("إغلاق") } },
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
    val pending = warn
    if (pending != null) {
        val (ptx, pnext) = pending
        val curBare = if (ptx.c == Cur.LBP) "ليرة" else "دولار"
        val curDef = if (ptx.c == Cur.LBP) "الليرة" else "الدولار"
        val otherDef = if (ptx.c == Cur.LBP) "الدولار" else "الليرة"
        val before = Finance.balance(data, ptx.acc, ptx.c)
        val after = Finance.balance(pnext, ptx.acc, ptx.c)
        val accName = accounts.firstOrNull { it.id == ptx.acc }?.name ?: ""
        AlertDialog(
            onDismissRequest = { warn = null },
            modifier = Modifier.testTag("overdraw-warn"),
            title = { Text(if (before <= 0L) "لا يوجد $curBare في هذا الحساب" else "الرصيد غير كافٍ") },
            text = {
                Text(
                    (if (before <= 0L) "حساب «$accName» لا يحتوي $curBare." else "حساب «$accName» يحتوي " + UiText.amount(before, ptx.c) + " فقط.") +
                        " إذا أكملت، سيصبح رصيد $curDef فيه " + UiText.signed(after, ptx.c) + ". لن يُخصم أي شيء من $otherDef.",
                )
            },
            confirmButton = { TextButton(onClick = { warn = null; onSave(pnext) }) { Text("متابعة", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { warn = null; cur = if (ptx.c == Cur.LBP) Cur.USD else Cur.LBP }) { Text("غيّر العملة") } },
        )
    }
}

/** One chip of the most-used row: the icon, the short name, and the ink fill when it is the chosen category. */
@Composable
private fun QuickChip(text: String, icon: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(40.dp).hard(if (on) D.Ink else D.Low, shadow = 0.dp, radius = 10.dp, thick = 2.dp).clickable(onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        CatIcon(icon, if (on) Theme.OnAccent else D.OnVariant, 14.dp)
        Spacer(Modifier.width(4.dp))
        Label(text, if (on) Theme.OnAccent else D.OnSurface, 12.sp, FontWeight.Bold, Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun QuickKey(k: String, modifier: Modifier, tint: Color, onPress: () -> Unit) {
    val op = k == "÷" || k == "×" || k == "-" || k == "+"
    Box(
        modifier.height(50.dp).hard(if (op) tint.copy(alpha = 0.22f).compositeOver(D.Container) else Theme.Raised).clickable(onClick = onPress),
        contentAlignment = Alignment.Center,
    ) {
        if (k == "⌫") BackspaceGlyph() else Text(k, color = D.OnSurface, fontFamily = Display, fontSize = if (op) 20.sp else 22.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CloseXGlyph() = Glyph(22.dp, D.OnSurface) { u, c, w -> line(c, w * 1.2f, u, 6f, 6f, 18f, 18f); line(c, w * 1.2f, u, 18f, 6f, 6f, 18f) }

@Composable
private fun NoteGlyph() = Glyph(18.dp, D.OnVariant) { u, c, w ->
    line(c, w, u, 4f, 6f, 20f, 6f); line(c, w, u, 4f, 12f, 14f, 12f); line(c, w, u, 4f, 18f, 11f, 18f)
}

@Composable
private fun BackspaceGlyph() = Glyph(24.dp, D.OnSurface) { u, c, w ->
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(9f * u, 5f * u); lineTo(21f * u, 5f * u); lineTo(21f * u, 19f * u); lineTo(9f * u, 19f * u); lineTo(3f * u, 12f * u); close()
    }
    drawPath(p, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    line(c, w, u, 11.5f, 9.5f, 16.5f, 14.5f); line(c, w, u, 16.5f, 9.5f, 11.5f, 14.5f)
}

/**
 * 1.22.0: making a category without leaving the screen it was needed on. It takes the keypad's place at the bottom
 * (approved screen "إضافة سريعة - إنشاء فئة"), so the amount stays visible above it.
 */
@Composable
internal fun InlineCatCard(income: Boolean, newId: () -> String, onCancel: () -> Unit, onCreate: (Category) -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("other") }
    var col by remember { mutableStateOf(0) }
    val n = name.trim()
    val fill = if (income) D.Green else D.Red
    Column(
        Modifier.fillMaxWidth().background(D.Surface).padding(horizontal = 16.dp, vertical = 12.dp).testTag("newcat-card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Label("اسم الفئة", D.OnVariant, 12.sp, FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(46.dp).hard(Theme.Raised, shadow = 0.dp, radius = 10.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            TextBox(name, { name = it.take(40) }, "اسم الفئة", Modifier.fillMaxWidth().testTag("newcat-name"), size = 16)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CatColors.forEachIndexed { i, c ->
                val on = i == col
                Box(
                    Modifier.size(if (on) 30.dp else 26.dp).clip(CircleShape).background(c)
                        .border(if (on) 3.dp else 1.5.dp, D.Edge, CircleShape).clickable { col = i }.testTag("newcat-col-$i"),
                )
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickIcons.forEach { (k, _) ->
                val on = k == icon
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(if (on) D.Ink else Theme.Raised)
                        .border(2.dp, D.Edge, RoundedCornerShape(10.dp)).clickable { icon = k }.testTag("newcat-icon-$k"),
                    contentAlignment = Alignment.Center,
                ) { CatIcon(k, if (on) Theme.OnAccent else D.OnVariant, 20.dp) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.height(48.dp).hard(D.Low, shadow = 0.dp, radius = 10.dp, thick = 1.5.dp).clickable { onCancel() }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Label("إلغاء", D.OnSurface, 14.sp, FontWeight.Bold) }
            Box(
                Modifier.weight(1f).height(48.dp).hard(if (n.isEmpty()) D.Low else fill, shadow = 2.dp)
                    .clickable { if (n.isNotEmpty()) onCreate(Category(newId(), n, "", income, icon, col)) }.testTag("newcat-create"),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    if (n.isEmpty()) "إنشاء فئة" else "إنشاء فئة «" + n + "»",
                    if (n.isEmpty()) D.OnVariant else Theme.OnAccent, 15.sp, FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * 1.22.0: one tap puts a movement saved with no category into one. Opened from the "صنّف" button on an unclassified
 * row of the movements list (approved screen "صنّف الحركة").
 */
@Composable
internal fun ClassifySheet(
    data: LedgerData, tx: Tx, newId: () -> String,
    onPick: (String) -> Unit, onCreate: (Category) -> Unit, onClose: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    val income = tx.kind == TxKind.INCOME
    val kind = if (income) TxKind.INCOME else TxKind.EXPENSE
    val chips = Finance.mostUsed(data.txs, kind, data.cats, 6)
    val accent = if (income) D.Green else D.Red
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { onClose() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding().testTag("classify-sheet")) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Label("صنّف الحركة", D.OnSurface, 18.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                    LtrText((if (income) "+" else "-") + UiText.amount(tx.a, tx.c), accent, 18.sp, FontWeight.ExtraBold)
                }
                if (creating) {
                    InlineCatCard(income = income, newId = newId, onCancel = { creating = false }, onCreate = { c -> onCreate(c); creating = false })
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        chips.forEach { id ->
                            SmallChip(Cats.chipName(id, data.cats), false, Cats.icon(id, data.cats)) { onPick(id) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).border(1.5.dp, D.Edge, RoundedCornerShape(10.dp))
                                .clickable { creating = true }.testTag("classify-new-cat").padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Label("+ فئة جديدة", D.OnSurface, 12.sp, FontWeight.Bold) }
                    }
                    Label("تُصنَّف بضغطة واحدة", D.OnVariant, 11.sp, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
