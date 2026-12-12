package com.kiralcodes.daftar

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * 1.29.0: the assistant's answer when one recording held several movements, drawn from the approved Stitch screens
 * «المساعد - قائمة الحركات» and «المساعد - تعديل صف».
 *
 * The transcript of the whole clip sits in one card at the top. Under it, one card per movement, in the order it was
 * said: the kind, the category (or «من كاش إلى واش» for a transfer, which never carries a category), that movement's
 * own words, the amount, the day and the account, and a pencil that opens that row for editing on its own. «حفظ الكل»
 * writes them in one go.
 *
 * A single movement never reaches this screen: the host keeps showing the 1.28 card for it.
 */
/** 1.29.0: the rows of the list as the movements to save, kept out of the screen so it can be tested. */
internal object MovementRows {
    /** One [Tx] per row. A transfer carries the two accounts and no category; an expense or an income carries one. */
    fun txs(rows: List<VoiceDraft>, newId: () -> String, time: String): List<Tx> = rows.map { d ->
        if (d.isTransfer) {
            Tx(newId(), TxKind.TRANSFER, d.fromAcc, d.toAcc, d.cur, d.amount, "", d.date.toString(), d.note, time)
        } else {
            Tx(newId(), d.kind, d.fromAcc, "", d.cur, d.amount, d.cat, d.date.toString(), d.note, time)
        }
    }

    /** A row that cannot be saved as it stands: no amount, no account, or a transfer to the account it comes from. */
    fun broken(rows: List<VoiceDraft>): VoiceDraft? = rows.firstOrNull { d ->
        d.amount <= 0L || d.fromAcc.isBlank() || (d.isTransfer && (d.toAcc.isBlank() || d.fromAcc == d.toAcc))
    }
}

@Composable
internal fun AssistantListCard(
    data: LedgerData, drafts: List<VoiceDraft>, newId: () -> String, transcript: String,
    onCancel: () -> Unit, onSave: (LedgerData) -> Unit, onChangeData: (LedgerData) -> Unit,
) {
    val lastAcc = data.txs.lastOrNull()?.acc?.takeIf { id -> data.accounts.any { it.id == id } }
        ?: data.accounts.firstOrNull()?.id ?: ""
    val rows = remember {
        mutableStateListOf<VoiceDraft>().also { list ->
            drafts.forEach { d -> list.add(if (d.isTransfer) d else d.copy(fromAcc = d.fromAcc.ifBlank { lastAcc })) }
        }
    }
    var editing by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf("") }
    var warn by remember { mutableStateOf<LedgerData?>(null) }

    fun txsNow(rows: List<VoiceDraft>, time: String): List<Tx> = MovementRows.txs(rows, newId, time)

    fun commitAll() {
        if (rows.isEmpty()) { error = "لا توجد حركات."; return }
        val bad = MovementRows.broken(rows)
        if (bad != null) { error = "أكمل كل حركة قبل الحفظ."; return }
        val now = LocalTime.now()
        val next = data.copy(txs = data.txs + txsNow(rows, "%02d:%02d".format(now.hour, now.minute)))
        // The same rule as every other save: an account that would go below zero asks first.
        val after = txsNow(rows, "00:00").fold(data) { acc, tx -> acc.copy(txs = acc.txs + tx) }
        val negative = rows.any { d ->
            val c = if (d.isTransfer) d.fromAcc else d.fromAcc
            Finance.balance(after, c, d.cur) < 0L
        }
        if (negative) { warn = next; return }
        onSave(next)
    }

    val editingDraft = rows.getOrNull(editing)
    if (editingDraft != null) {
        AssistantRowEditor(
            data = data, draft = editingDraft, newId = newId, onChangeData = onChangeData,
            onDone = { fixed -> rows[editing] = fixed; editing = -1; error = "" },
            onCancel = { editing = -1 },
        )
        return
    }

    Box(Modifier.fillMaxSize().testTag("assistant-list")) {
        Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)).clickable { onCancel() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(D.Outline))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Label("المساعد", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                    Label("هذا ما فهمته من كلامك", D.OnVariant, 12.sp)
                }
                if (transcript.isNotBlank()) {
                    Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(transcript, color = D.OnVariant, fontFamily = Display, fontSize = 13.sp, modifier = Modifier.testTag("assistant-list-transcript"))
                    }
                }
                rows.forEachIndexed { i, d ->
                    MovementRow(data = data, draft = d, onEdit = { editing = i })
                    if (!d.isTransfer && AssistantAi.amountLooksWrong(d.text, d.amount, d.cur)) {
                        Label("تأكّد من المبلغ", D.Red, 11.sp, FontWeight.Bold, modifier = Modifier.testTag("assistant-row-warning-$i"))
                    }
                }
                if (error.isNotEmpty()) Label(error, D.Red, 13.sp, modifier = Modifier.testTag("assistant-list-error"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable { onCancel() }.testTag("assistant-list-cancel"), contentAlignment = Alignment.Center) {
                        Label("إلغاء", D.OnSurface, 16.sp, FontWeight.ExtraBold)
                    }
                    Box(Modifier.weight(1.6f).height(52.dp).hard(D.Ink).clickable { commitAll() }.testTag("assistant-list-save"), contentAlignment = Alignment.Center) {
                        Label("حفظ الكل", Theme.OnAccent, 16.sp, FontWeight.ExtraBold)
                    }
                }
                Label("تُحفظ الحركات " + rows.size + " معاً.", D.OnVariant, 11.sp, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    val pending = warn
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { warn = null },
            modifier = Modifier.testTag("assistant-list-overdraw"),
            title = { Text("الرصيد غير كافٍ") },
            text = { Text("حساب واحد على الأقل سيصبح رصيده تحت الصفر بعد هذه الحركات. لن يُخصم أي شيء من العملة الأخرى.") },
            confirmButton = { TextButton(onClick = { warn = null; onSave(pending) }) { Text("متابعة", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { warn = null }) { Text("رجوع") } },
        )
    }
}

/** One movement in the list: kind, what it was, its own words, and the amount with the day and the account. */
@Composable
private fun MovementRow(data: LedgerData, draft: VoiceDraft, onEdit: () -> Unit) {
    val accent = when (draft.kind) {
        TxKind.INCOME -> D.Green
        TxKind.TRANSFER -> D.OnSurface
        else -> D.Red
    }
    val kindText = when (draft.kind) {
        TxKind.INCOME -> "دخل"
        TxKind.TRANSFER -> "تحويل"
        TxKind.GOAL -> "هدف"
        else -> "مصروف"
    }
    val what = if (draft.isTransfer) {
        "من " + (data.accounts.firstOrNull { it.id == draft.fromAcc }?.name ?: "؟") +
            " إلى " + (data.accounts.firstOrNull { it.id == draft.toAcc }?.name ?: "؟")
    } else {
        Cats.name(draft.cat, data.cats).ifBlank { "بلا فئة" }
    }
    val accName = if (draft.isTransfer) "" else data.accounts.firstOrNull { it.id == draft.fromAcc }?.name ?: ""
    Row(
        Modifier.fillMaxWidth().hard(D.Cell, shadow = 0.dp, radius = 12.dp).clickable { onEdit() }
            .testTag("assistant-row").padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PencilGlyph()
        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.hard(D.Low, shadow = 0.dp, radius = 8.dp, thick = 1.5.dp).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Label(kindText, accent, 10.sp, FontWeight.Bold)
                }
                Label(what, D.OnSurface, 14.sp, FontWeight.Bold)
            }
            if (draft.text.isNotBlank()) Label(draft.text, D.OnVariant, 11.sp)
        }
        Column(horizontalAlignment = Alignment.Start) {
            Label(UiText.amount(draft.amount, draft.cur) + (if (draft.cur == Cur.USD) " $" else " ل.ل"), D.OnSurface, 16.sp, FontWeight.ExtraBold)
            Label(Plans.dmy(draft.date.toString()) + (if (accName.isNotBlank()) " · $accName" else ""), D.OnVariant, 11.sp)
        }
    }
}

/** One movement, opened on its own: the kind, the amount, the category or the two accounts, and the day. */
@Composable
private fun AssistantRowEditor(
    data: LedgerData, draft: VoiceDraft, newId: () -> String, onChangeData: (LedgerData) -> Unit,
    onDone: (VoiceDraft) -> Unit, onCancel: () -> Unit,
) {
    var d by remember { mutableStateOf(draft) }
    var pickCat by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickFrom by remember { mutableStateOf(false) }
    var pickTo by remember { mutableStateOf(false) }
    var editAmount by remember { mutableStateOf(false) }

    if (pickCat) {
        CategoryPicker(
            data, d.kind, d.cat, newId,
            onPick = { d = d.copy(cat = it); pickCat = false },
            onBack = { pickCat = false }, onChangeData = onChangeData,
        )
        return
    }
    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = d.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 2000..2100,
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { d = d.copy(date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    pickDate = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
    if (pickFrom || pickTo) {
        val transfer = pickTo
        AlertDialog(
            onDismissRequest = { pickFrom = false; pickTo = false },
            title = { Text(if (transfer) "إلى" else "من") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    data.accounts.forEach { a ->
                        Text(
                            a.name, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable {
                                d = if (transfer) d.copy(toAcc = a.id) else d.copy(fromAcc = a.id)
                                pickFrom = false; pickTo = false
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickFrom = false; pickTo = false }) { Text("إغلاق") } },
        )
    }
    if (editAmount) {
        var text by remember { mutableStateOf(Calc.fromMinor(d.amount, d.cur)) }
        AlertDialog(
            onDismissRequest = { editAmount = false },
            title = { Text("المبلغ") },
            text = {
                Box(Modifier.fillMaxWidth().height(52.dp).hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    TextBox(text, { text = it.take(14) }, "0", Modifier.fillMaxWidth().testTag("assistant-row-amount-field"), size = 20)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Calc.minor(text, d.cur)?.let { if (it > 0L) d = d.copy(amount = it) }
                    editAmount = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { editAmount = false }) { Text("إلغاء") } },
        )
    }

    Box(Modifier.fillMaxSize().testTag("assistant-row-editor")) {
        Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)).clickable { onCancel() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Label("تعديل الحركة", D.OnSurface, 18.sp, FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TxKind.EXPENSE to "مصروف", TxKind.INCOME to "دخل", TxKind.TRANSFER to "تحويل").forEach { (k, name) ->
                    val on = d.kind == k
                    Box(
                        Modifier.weight(1f).height(40.dp)
                            .hard(if (on) D.Ink else D.Low, shadow = 0.dp, radius = 10.dp)
                            .clickable {
                                d = if (k == TxKind.TRANSFER) {
                                    d.copy(kind = k, cat = "", fromAcc = d.fromAcc, toAcc = d.toAcc)
                                } else {
                                    d.copy(kind = k, toAcc = "")
                                }
                            }
                            .testTag("assistant-kind-" + k.id),
                        contentAlignment = Alignment.Center,
                    ) { Label(name, if (on) Theme.OnAccent else D.OnSurface, 13.sp, FontWeight.Bold) }
                }
            }
            Row(Modifier.fillMaxWidth().clip(D.Cell).clickable { editAmount = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Label(UiText.amount(d.amount, d.cur), D.OnSurface, 26.sp, FontWeight.ExtraBold)
                Label(if (d.cur == Cur.USD) " $" else " ل.ل", D.OnSurface, 15.sp, FontWeight.Bold)
            }
            if (d.isTransfer) {
                VoiceFieldRow("من", data.accounts.firstOrNull { it.id == d.fromAcc }?.name ?: "اختر حساباً", "assistant-from") { pickFrom = true }
                VoiceFieldRow("إلى", data.accounts.firstOrNull { it.id == d.toAcc }?.name ?: "اختر حساباً", "assistant-to") { pickTo = true }
            } else {
                VoiceFieldRow("الفئة", Cats.name(d.cat, data.cats).ifBlank { "بلا فئة" }, "assistant-cat") { pickCat = true }
                VoiceFieldRow("الحساب", data.accounts.firstOrNull { it.id == d.fromAcc }?.name ?: "اختر حساباً", "assistant-acc") { pickFrom = true }
            }
            VoiceFieldRow("التاريخ", Plans.dmy(d.date.toString()), "assistant-date") { pickDate = true }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(50.dp).hard(D.Low).clickable { onCancel() }.testTag("assistant-row-editor-cancel"), contentAlignment = Alignment.Center) {
                    Label("إلغاء التعديل", D.OnSurface, 14.sp, FontWeight.Bold)
                }
                Box(Modifier.weight(1f).height(50.dp).hard(D.Ink).clickable { onDone(d) }.testTag("assistant-row-editor-done"), contentAlignment = Alignment.Center) {
                    Label("تم", Theme.OnAccent, 15.sp, FontWeight.ExtraBold)
                }
            }
        }
    }
}

/** One editable line inside the row editor. */
@Composable
private fun VoiceFieldRow(label: String, value: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().hard(D.Cell, shadow = 0.dp, radius = 10.dp).clickable(onClick = onClick)
            .testTag(tag).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(label, D.OnVariant, 12.sp)
        Spacer(Modifier.weight(1f))
        Label(value, D.OnSurface, 15.sp, FontWeight.Bold)
    }
}

/** The small pencil that says a row can be changed. */
@Composable
private fun PencilGlyph() {
    Text("✎", color = D.OnVariant, fontSize = 14.sp, fontFamily = Display)
}
