@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * 1.26.0: the voice entry, from the approved Stitch screens «الحركات - زر الميكروفون», «الاستماع» and «تأكيد الحركة».
 *
 * The pill floats over the movements list and steps aside while the user reads down it. Pressing it opens the listening
 * sheet, which shows the sentence while the phone's own recogniser writes it. What came back is read on the device
 * ([Voice.parse]) and shown on the confirm card: the amount as the hero, the currency as a two-state toggle, and the
 * category, the day and the account as rows that each carry a pencil. Nothing is saved until the user presses «حفظ».
 */
@Composable
internal fun MicPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(52.dp).hard(D.RedFill, shadow = 3.dp, radius = 26.dp).clickable(onClick = onClick)
            .testTag("voice-pill").padding(start = 18.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label("إضافة بالصوت", Theme.OnAccent, 15.sp, FontWeight.ExtraBold)
        MicGlyph(20.dp, Theme.OnAccent)
    }
}

/**
 * The dictation sheet: the movements screen held still under a cream veil, with one field for the sentence and a hint
 * that points at the keyboard's own microphone. The phone's recogniser is not used any more (1.26.1): on Kira's phone
 * its Arabic is not installed, and he does not want a model in the app, so the keyboard he already types with does the
 * listening. Whatever lands in the field is read on the device by [Voice.parse] when he presses «متابعة».
 */
@Composable
internal fun VoiceDictationSheet(said: String, onSaid: (String) -> Unit, onCancel: () -> Unit, onDone: () -> Unit, aiOn: Boolean = false) {
    val focus = remember { FocusRequester() }
    // The field takes the focus as the sheet opens, so the keyboard is already up and its mic is one tap away.
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxSize().testTag("voice-dictate")) {
        // A flat cream veil, not a dark scrim and not a blur: the list stays readable behind the sheet.
        Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)).clickable { onCancel() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Box(Modifier.padding(top = 10.dp).width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(D.Outline))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(D.RedFill), contentAlignment = Alignment.Center) {
                        MicGlyph(22.dp, Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Label("إضافة بالصوت", D.OnSurface, 16.sp, FontWeight.Bold)
                        Label("اضغط المايك عالكيبورد واحكي", D.OnVariant, 12.sp, modifier = Modifier.testTag("voice-hint"))
                    }
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 96.dp).hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    TextBox(
                        said, { onSaid(it.take(200)) }, "مثال: صرفت عشرين دولار عالبنزين",
                        Modifier.fillMaxWidth().focusRequester(focus).testTag("voice-dictate-field"), singleLine = false, size = 17,
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(52.dp).hard(D.Low).clickable(onClick = onCancel).testTag("voice-dictate-cancel"),
                        contentAlignment = Alignment.Center,
                    ) { Label("إلغاء", D.OnSurface, 15.sp, FontWeight.Bold) }
                    Box(
                        Modifier.weight(1f).height(52.dp).hard(if (said.isBlank()) D.Low else D.Ink)
                            .clickable { if (said.isNotBlank()) onDone() }.testTag("voice-dictate-go"),
                        contentAlignment = Alignment.Center,
                    ) { Label("متابعة", if (said.isBlank()) D.OnVariant else Theme.OnAccent, 15.sp, FontWeight.ExtraBold) }
                }
                Label("يمكنك الكتابة بيدك أيضاً، أو تعديل ما كتبه الكيبورد.", D.OnVariant, 11.sp, modifier = Modifier.fillMaxWidth())
                if (aiOn) Label(
                    "الفهم بالذكاء الاصطناعي مفعّل: إذا لم يفهم دفتر الجملة على الجهاز، تُرسل الجملة وأسماء فئاتك إلى Google فقط.",
                    D.OnVariant, 11.sp, modifier = Modifier.fillMaxWidth().testTag("voice-ai-note"),
                )
            }
        }
    }
}

/**
 * The confirm card. Everything the parser understood is here as a field the user can change before it is saved: the
 * amount and the currency at the top, then the category, the day and the account, each with a pencil.
 */
@Composable
internal fun VoiceConfirmCard(
    data: LedgerData, draft: VoiceDraft, newId: () -> String, fromAi: Boolean = false, aiProblem: String = "",
    onCancel: () -> Unit, onSave: (LedgerData) -> Unit, onChangeData: (LedgerData) -> Unit,
) {
    var cur by remember { mutableStateOf(draft.cur) }
    var minor by remember { mutableStateOf(draft.amount) }
    var cat by remember { mutableStateOf(draft.cat) }
    var date by remember { mutableStateOf(draft.date) }
    var acc by remember {
        mutableStateOf(
            data.txs.lastOrNull()?.acc?.takeIf { id -> data.accounts.any { it.id == id } }
                ?: data.accounts.firstOrNull()?.id ?: "",
        )
    }
    var kind by remember { mutableStateOf(if (draft.kind == TxKind.INCOME) TxKind.INCOME else TxKind.EXPENSE) }
    var pickCat by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickAcc by remember { mutableStateOf(false) }
    var editAmount by remember { mutableStateOf(false) }
    var warn by remember { mutableStateOf<Pair<Tx, LedgerData>?>(null) }
    var error by remember { mutableStateOf("") }
    val accent = if (kind == TxKind.INCOME) D.Green else D.Red

    fun commit() {
        if (minor <= 0L) { error = "اكتب مبلغاً صحيحاً."; return }
        if (data.accounts.none { it.id == acc }) { error = "اختر حساباً (أو أضف واحداً)."; return }
        val now = LocalTime.now()
        val tx = Tx(
            newId(), kind, acc, "", cur, minor, cat, date.toString(), draft.note, "%02d:%02d".format(now.hour, now.minute),
        )
        val next = data.copy(txs = data.txs + tx)
        // The same rule as every other save: an account that would go below zero in this currency asks first.
        val after = Finance.balanceAfterSave(data, tx)
        if (after != null && after < 0L) { warn = tx to next; return }
        onSave(next)
    }

    if (pickCat) {
        CategoryPicker(
            data, kind, cat, newId,
            onPick = { cat = it; pickCat = false; error = "" },
            onBack = { pickCat = false },
            onChangeData = onChangeData,
        )
        return
    }

    Box(Modifier.fillMaxSize().testTag("voice-confirm")) {
        Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)).clickable { onCancel() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(D.Outline))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Label("تأكيد الحركة", D.OnSurface, 22.sp, FontWeight.ExtraBold)
                    Label(if (fromAi) "هذا ما فهمه الذكاء الاصطناعي من كلامك" else "هذا ما فهمته من كلامك", D.OnVariant, 12.sp)
                }
                if (aiProblem.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(aiProblem, color = D.Red, fontFamily = Display, fontSize = 12.sp, modifier = Modifier.testTag("voice-ai-problem"))
                    }
                }
                if (draft.text.isNotBlank()) {
                    Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(draft.text, color = D.OnSurface, fontFamily = Display, fontSize = 14.sp, modifier = Modifier.testTag("voice-heard"))
                    }
                }
                // The amount is the hero, with the currency beside it: the two things a wrong reading would spoil.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CurToggle(cur, Modifier.testTag("voice-cur")) { c ->
                        // The same number in the other currency: 20 dollars is 20 lira, which is what the user said.
                        if (c != cur) { minor = if (c == Cur.USD) minor * 100 else minor / 100; cur = c }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clip(D.Cell).clickable { editAmount = true }.testTag("voice-amount").padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LtrText(UiText.amount(minor, cur), accent, 40.sp, FontWeight.ExtraBold)
                        Label(if (cur == Cur.USD) "$" else "ل.ل", accent, 18.sp, FontWeight.Bold)
                    }
                }
                Rule()
                VoiceRow("الفئة", Cats.name(cat, data.cats), if (cat.isEmpty()) "other" else Cats.icon(cat, data.cats), "voice-row-cat") { pickCat = true }
                Rule()
                VoiceRow("التاريخ", Plans.dmy(date.toString()), "calendar", "voice-row-date") { pickDate = true }
                Rule()
                VoiceRow("الحساب", data.accounts.firstOrNull { it.id == acc }?.name ?: "اختر حساباً", "wallet", "voice-row-acc") { pickAcc = true }
                if (error.isNotEmpty()) Label(error, D.Red, 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.weight(1f).height(52.dp).hard(D.Low).clickable { onCancel() }.testTag("voice-edit"),
                        contentAlignment = Alignment.Center,
                    ) { Label("تعديل", D.OnSurface, 16.sp, FontWeight.ExtraBold) }
                    Box(
                        Modifier.weight(1f).height(52.dp).hard(D.Ink).clickable { commit() }.testTag("voice-save"),
                        contentAlignment = Alignment.Center,
                    ) { Label("حفظ", Theme.OnAccent, 16.sp, FontWeight.ExtraBold) }
                }
                Label("يمكنك تعديل أي حقل قبل الحفظ.", D.OnVariant, 11.sp, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (editAmount) {
        var text by remember { mutableStateOf(Calc.fromMinor(minor, cur)) }
        AlertDialog(
            onDismissRequest = { editAmount = false },
            title = { Text("المبلغ") },
            text = {
                Box(Modifier.fillMaxWidth().height(52.dp).hard(D.Low, shadow = 0.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    TextBox(text, { text = it.take(14) }, "0", Modifier.fillMaxWidth().testTag("voice-amount-field"), size = 20)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Calc.minor(text, cur)?.let { if (it > 0L) { minor = it; error = "" } }
                    editAmount = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { editAmount = false }) { Text("إلغاء") } },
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
    if (pickAcc) {
        AlertDialog(
            onDismissRequest = { pickAcc = false },
            title = { Text("الحساب") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    data.accounts.forEach { a ->
                        val b = Finance.balance(data, a.id, cur)
                        Text(
                            a.name + " · " + (if (b < 0) "-" else "") + UiText.amount(Math.abs(b), cur),
                            fontSize = 17.sp, fontWeight = if (a.id == acc) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable { acc = a.id; pickAcc = false; error = "" }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickAcc = false }) { Text("إغلاق") } },
        )
    }
    val pending = warn
    if (pending != null) {
        val (ptx, pnext) = pending
        val curBare = if (ptx.c == Cur.LBP) "ليرة" else "دولار"
        val curDef = if (ptx.c == Cur.LBP) "الليرة" else "الدولار"
        val otherDef = if (ptx.c == Cur.LBP) "الدولار" else "الليرة"
        val before = Finance.balance(data, ptx.acc, ptx.c)
        val after = Finance.balance(pnext, ptx.acc, ptx.c)
        val accName = data.accounts.firstOrNull { it.id == ptx.acc }?.name ?: ""
        AlertDialog(
            onDismissRequest = { warn = null },
            modifier = Modifier.testTag("voice-overdraw"),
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

/** One line of the confirm card: the label, the value, its icon, and the pencil that says it can be changed. */
@Composable
private fun VoiceRow(label: String, value: String, icon: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).testTag(tag).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PencilGlyph(18.dp, D.OnVariant)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Label(label, D.OnVariant, 11.sp)
            Label(value, D.OnSurface, 15.sp, FontWeight.Bold)
        }
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(D.Low).border(1.5.dp, D.Outline, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            CatIcon(icon, D.OnVariant, 18.dp)
        }
    }
}

@Composable
internal fun MicGlyph(size: androidx.compose.ui.unit.Dp = 22.dp, color: Color = Color.White) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val c = color
        // The capsule of the microphone, then the stand and its foot.
        drawRoundRect(
            c, topLeft = Offset(9f * u, 3f * u), size = Size(6f * u, 11f * u),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * u, 3f * u), style = Stroke(width = 1.9f * u),
        )
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(6f * u, 11f * u)
            cubicTo(6f * u, 15.5f * u, 8.7f * u, 17.5f * u, 12f * u, 17.5f * u)
            cubicTo(15.3f * u, 17.5f * u, 18f * u, 15.5f * u, 18f * u, 11f * u)
        }
        drawPath(path, c, style = Stroke(width = 1.9f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawLine(c, Offset(12f * u, 17.5f * u), Offset(12f * u, 21f * u), strokeWidth = 1.9f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(c, Offset(8.5f * u, 21f * u), Offset(15.5f * u, 21f * u), strokeWidth = 1.9f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
private fun PencilGlyph(size: androidx.compose.ui.unit.Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val c = color
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(4f * u, 20f * u); lineTo(5f * u, 15.5f * u); lineTo(16.5f * u, 4f * u)
            lineTo(20f * u, 7.5f * u); lineTo(8.5f * u, 19f * u); close()
        }
        drawPath(path, c, style = Stroke(width = 1.6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawLine(c, Offset(14.5f * u, 6f * u), Offset(18f * u, 9.5f * u), strokeWidth = 1.6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

/**
 * 1.26.1: everything the voice entry adds to the movements screen, in one place: the pill, the dictation sheet and the
 * confirm card. It sits over the list in a Box of its own, so the movements screen keeps its layout and only lends it the
 * list's scroll state.
 *
 * The app does not record anything: the sheet is a field, the keyboard's microphone writes into it, and the sentence is
 * read on the device. That is why nothing here asks for the microphone permission any more.
 */
@Composable
internal fun VoiceEntryOverlay(
    data: LedgerData, listState: LazyListState, newId: () -> String, onChange: (LedgerData) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dictating by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<VoiceDraft?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var fromAi by remember { mutableStateOf(false) }
    var aiProblem by remember { mutableStateOf("") }
    val key = Store.aiKey(context)

    val down = rememberScrollingDown(listState)
    val visible = MicRule.visible(
        scrollingDown = down,
        scrolled = listState.firstVisibleItemIndex * 200 + listState.firstVisibleItemScrollOffset,
    )

    fun readIt(text: String) {
        // The currency to fall back on is the last one the user saved with, as the quick entry does.
        val last = data.txs.lastOrNull()?.c ?: Cur.USD
        val local = Voice.parse(text, data.cats, data.txs, LocalDate.now(), last)
        fromAi = false
        // The cloud only ever sees a sentence the device could not read, and only when a key is set.
        if (key.isNotBlank() && (!local.ready || local.cat.isEmpty())) {
            thinking = true
            draft = null
            scope.launch {
                val answer = withContext(Dispatchers.IO) { VoiceAi.ask(text, data.cats, key, LocalDate.now(), last) }
                thinking = false
                val got = answer.draft
                if (got != null) { fromAi = true; aiProblem = ""; draft = got } else { aiProblem = answer.problem; draft = local }
            }
        } else {
            draft = local
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (!dictating && draft == null && !thinking && visible) {
            Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)) {
                MicPill(onClick = { said = ""; dictating = true })
            }
        }
        if (dictating) {
            VoiceDictationSheet(
                said = said, onSaid = { said = it }, aiOn = key.isNotBlank(),
                onCancel = { dictating = false; said = "" },
                onDone = {
                    val text = said.trim()
                    if (text.isNotEmpty()) { dictating = false; readIt(text) }
                },
            )
        }
        if (thinking) {
            Box(Modifier.fillMaxSize().testTag("voice-thinking")) {
                Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)))
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Label("جارٍ فهم الجملة…", D.OnSurface, 16.sp, FontWeight.Bold)
                    Label("تُرسل الجملة إلى Google لأن الفهم بالذكاء الاصطناعي مفعّل.", D.OnVariant, 11.sp)
                }
            }
        }
        val d = draft
        if (d != null) {
            VoiceConfirmCard(
                data = data, draft = d, newId = newId, fromAi = fromAi, aiProblem = aiProblem,
                onCancel = { draft = null; said = ""; fromAi = false; aiProblem = "" },
                onSave = { next -> onChange(next); draft = null; said = ""; fromAi = false },
                onChangeData = onChange,
            )
        }
    }
}

/** The direction of the list's gesture: true while the user is pulling it downwards. */
@Composable
private fun rememberScrollingDown(state: LazyListState): Boolean {
    var down by remember { mutableStateOf(false) }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }.collect { (i, o) ->
            val moved = (i - lastIndex) * 4000 + (o - lastOffset)
            if (moved != 0) down = moved > 0
            lastIndex = i
            lastOffset = o
        }
    }
    return down && state.isScrollInProgress
}
