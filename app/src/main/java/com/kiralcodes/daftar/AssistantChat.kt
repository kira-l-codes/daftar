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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/**
 * 1.30.0: the assistant as a conversation, from the approved Stitch screens «المساعد - محادثة», «جواب من أرقامك»,
 * «تأكيد أمر», «ما بيعرف» and «انحفظت · تراجع».
 *
 * Two rules hold everything together. A figure in an answer is computed here from the ledger and the model only writes
 * the sentence around it, so no number is ever invented. And a clear sentence is written straight away with a real
 * fifteen-second undo, while anything ambiguous falls back to the confirm card or the list that already exist.
 */
@Composable
internal fun AssistantChatScreen(
    data: LedgerData, key: String, newId: () -> String,
    onClose: () -> Unit, onChange: (LedgerData) -> Unit, onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { ClipRecorder(context) }
    // 1.30.4: the phone's own recogniser first, so the clip never leaves the device.
    var speechBroken by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val speech = remember { DeviceSpeech(context) }
    var turns by remember { mutableStateOf(ChatLogic.fromJson(Store.chatLog(context))) }
    var typed by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var level by remember { mutableStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var busySince by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingDrafts by remember { mutableStateOf<List<VoiceDraft>>(emptyList()) }
    var pendingProblem by remember { mutableStateOf("") }
    var pendingBudget by remember { mutableStateOf<BudgetCommand.Parsed?>(null) }
    var heard by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val list = rememberLazyListState()

    fun save(turns2: List<ChatTurn>) {
        val trimmed = ChatLogic.trim(turns2)
        turns = trimmed
        Store.setChatLog(context, ChatLogic.toJson(trimmed))
    }

    fun add(turn: ChatTurn) = save(turns + turn)

    // 1.30.6: one line about his own month, said once a day, computed here with no network and no model.
    LaunchedEffect(Unit) {
        val today = LocalDate.now()
        val day = today.toString()
        if (Store.insightDay(context) == day) return@LaunchedEffect
        val line = Insight.line(data, today) ?: return@LaunchedEffect
        Store.setInsightDay(context, day)
        add(ChatTurn("assistant", line, System.currentTimeMillis(), "text"))
    }

    // 1.30.1: warm the connection and the model the moment the conversation opens, not on the first clip.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { AssistantAi.warm(key) } }

    // The undo window counts down on the screen, so «باقي 8 ثواني» is true rather than decorative.
    LaunchedEffect(turns) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    LaunchedEffect(turns.size) { runCatching { list.animateScrollToItem((turns.size - 1).coerceAtLeast(0)) } }

    fun writeAll(rows: List<VoiceDraft>): List<Tx> {
        val time = "%02d:%02d".format(LocalTime.now().hour, LocalTime.now().minute)
        return MovementRows.txs(rows, newId, time)
    }

    /** 1.30.5: a sentence the phone read on its own, written straight away with the same undo as any other save. */
    fun commitLocal(rows: List<VoiceDraft>, sentence: String) {
        heard = sentence
        val withAccounts = SaveGate.withDefaults(rows, data)
        when (val v = SaveGate.verdict(withAccounts, data)) {
            is SaveGate.Verdict.Save -> {
                val txs = writeAll(withAccounts)
                onChange(data.copy(txs = data.txs + txs))
                add(
                    ChatTurn(
                        "assistant", summary(withAccounts, data), System.currentTimeMillis(), "saved",
                        ids = txs.map { it.id }, undoMs = SaveGate.UNDO_MS,
                    ),
                )
            }
            is SaveGate.Verdict.Ask -> { pendingDrafts = withAccounts; pendingProblem = v.reason }
        }
    }

    /** 1.30.4: the sentence the phone wrote down, sent as text and nothing else. */
    fun handleText(sentence: String) {
        // 1.30.5: the phone answers the ordinary sentence itself, offline, with no waiting line at all.
        LocalSay.read(sentence, data, LocalDate.now())?.let { rows -> commitLocal(rows, sentence); return }
        busy = true
        busySince = System.currentTimeMillis()
        val last = data.txs.lastOrNull()?.c ?: Cur.USD
        scope.launch {
            val answer = withContext(Dispatchers.IO) {
                AssistantAi.askText(sentence, data.cats, key, LocalDate.now(), last, data.accounts)
            }
            busy = false
            val rows = answer.drafts
            if (rows.isEmpty()) {
                add(ChatTurn("assistant", answer.problem, System.currentTimeMillis(), "unknown"))
                return@launch
            }
            heard = if (answer.transcript.isNotBlank()) answer.transcript else sentence
            val withAccounts = SaveGate.withDefaults(rows, data)
            when (val v = SaveGate.verdict(withAccounts, data)) {
                is SaveGate.Verdict.Save -> {
                    val txs = writeAll(withAccounts)
                    val next = data.copy(txs = data.txs + txs)
                    onChange(next)
                    add(
                        ChatTurn(
                            "assistant", summary(withAccounts, data), System.currentTimeMillis(), "saved",
                            ids = txs.map { it.id }, undoMs = SaveGate.UNDO_MS,
                        ),
                    )
                }
                is SaveGate.Verdict.Ask -> { pendingDrafts = withAccounts; pendingProblem = v.reason }
            }
        }
    }

    fun handleClip(bytes: ByteArray, mime: String) {
        busy = true
        busySince = System.currentTimeMillis()
        val last = data.txs.lastOrNull()?.c ?: Cur.USD
        scope.launch {
            val answer = withContext(Dispatchers.IO) {
                AssistantAi.askFast(bytes, mime, data.cats, key, LocalDate.now(), last, data.accounts)
            }
            busy = false
            val rows = answer.drafts
            if (rows.isEmpty()) {
                add(ChatTurn("assistant", answer.problem, System.currentTimeMillis(), "unknown"))
                return@launch
            }
            heard = answer.transcript
            val withAccounts = SaveGate.withDefaults(rows, data)
            when (val v = SaveGate.verdict(withAccounts, data)) {
                is SaveGate.Verdict.Save -> {
                    val txs = writeAll(withAccounts)
                    val next = data.copy(txs = data.txs + txs)
                    onChange(next)
                    add(
                        ChatTurn(
                            "assistant", summary(withAccounts, data), System.currentTimeMillis(), "saved",
                            ids = txs.map { it.id }, undoMs = SaveGate.UNDO_MS,
                        ),
                    )
                }
                is SaveGate.Verdict.Ask -> {
                    // It asks instead of guessing: the card for one movement, the list for several.
                    pendingDrafts = withAccounts
                    pendingProblem = v.reason
                }
            }
        }
    }

    fun ask(question: String) {
        val q = question.trim()
        if (q.isEmpty()) return
        add(ChatTurn("user", q, System.currentTimeMillis()))
        val command = BudgetCommand.read(q, data, newId)
        if (command != null) { pendingBudget = command; return }
        // 1.30.5: a typed movement is read on the phone too, so typing it is just as instant as saying it.
        LocalSay.read(q, data, LocalDate.now())?.let { rows -> commitLocal(rows, q); return }
        val fact = Figures.read(q, data, LocalDate.now())
        if (fact == null) {
            add(ChatTurn("assistant", UNKNOWN, System.currentTimeMillis(), "unknown"))
            return
        }
        val what = if (fact.cat.isBlank()) "" else Cats.name(fact.cat, data.cats)
        val built = if (fact.count == 0) "ما في حركات $what ${fact.period}." else
            "صرفت " + UiText.amount(fact.total, fact.cur) + (if (fact.kind == TxKind.INCOME) " دخل" else "") +
                "$what ${fact.period}، في ${fact.count} حركات."
        add(ChatTurn("assistant", built, System.currentTimeMillis(), "text"))
        // The model is asked to phrase the same figure; if it is slow or fails, the built sentence stands.
        scope.launch {
            val phrased = withContext(Dispatchers.IO) {
                AssistantAi.phrase(q, fact.total, fact.cur, fact.count, what, fact.period, key)
            }
            if (!phrased.isNullOrBlank() && phrased != built) {
                save(turns.dropLast(1) + ChatTurn("assistant", phrased, System.currentTimeMillis(), "text"))
            }
        }
    }

    fun startRecording() {
        if (!AssistantAi.canRecord(key)) { add(ChatTurn("assistant", AssistantAi.NO_KEY, System.currentTimeMillis(), "unknown")); return }
        if (!recorder.start()) return
        elapsed = 0L
        recording = true
    }

    fun stopRecording() {
        val clip = recorder.stop()
        recording = false
        if (clip == null || clip.first.size < 2000) {
            add(ChatTurn("assistant", AssistantAi.UNCLEAR, System.currentTimeMillis(), "unknown"))
            return
        }
        handleClip(clip.first, clip.second)
    }

    // Set after the handlers exist, and again on every recomposition, so they always see the current ledger.
    speech.onText = { text -> listening = false; handleText(text) }
    speech.onFail = { listening = false; speechBroken = true; startRecording() }

    // A listening state that never answers must not leave the mic button stuck.
    LaunchedEffect(listening) {
        if (listening) { delay(12_000); if (listening) { speech.cancel(); listening = false; speechBroken = true } }
    }

    LaunchedEffect(recording) {
        var state = AutoStop.State()
        while (recording) {
            elapsed = recorder.elapsedMs()
            level = recorder.level()
            val (next, stop) = AutoStop.step(state, level)
            state = next
            if (AssistantAi.capped(elapsed) || stop) { stopRecording(); break }
            delay(80)
        }
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().imePadding().testTag("assistant-chat")) {
        Column(Modifier.fillMaxSize().background(D.Surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).hard(D.Low, shadow = 0.dp, radius = 20.dp).clickable { onClose() }.testTag("assistant-chat-close"), contentAlignment = Alignment.Center) {
                    Label("→", D.OnSurface, 18.sp, FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Label("المساعد", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                    Label("اسأل عن أرقامك، أو احكِ حركة", D.OnVariant, 11.sp)
                }
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), state = list,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(turns) { turn ->
                    if (turn.role == "user") UserTurn(turn) else AssistantTurn(turn, now, data) {
                        onChange(Undo.remove(data, turn.ids.toSet()))
                        save(turns.map { t -> if (t === turn) t.copy(kind = "undone", text = t.text + "\n" + UNDONE) else t })
                    }
                }
                if (busy) {
                    item {
                        // 1.30.1: the wait is visible from the first second, with the seconds counting.
                        Label("أفهم اللي قلته… " + ((now - busySince) / 1000L).coerceAtLeast(0L) + " ث", D.OnVariant, 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp).testTag("assistant-busy"))
                    }
                }
            }

            if (pendingDrafts.isNotEmpty()) {
                if (pendingDrafts.size == 1) {
                    VoiceConfirmCard(
                        data = data, draft = pendingDrafts.first(), newId = newId, fromAi = true,
                        aiProblem = pendingProblem,
                        amountWarning = AssistantAi.amountLooksWrong(
                            pendingDrafts.first().text, pendingDrafts.first().amount, pendingDrafts.first().cur,
                        ),
                        onCancel = { pendingDrafts = emptyList(); pendingProblem = "" },
                        onSave = { next -> onChange(next); pendingDrafts = emptyList(); pendingProblem = "" },
                        onChangeData = onChange,
                    )
                } else {
                    AssistantListCard(
                        data = data, drafts = pendingDrafts, newId = newId, transcript = heard,
                        onCancel = { pendingDrafts = emptyList(); pendingProblem = "" },
                        onSave = { next -> onChange(next); pendingDrafts = emptyList(); pendingProblem = "" },
                        onChangeData = onChange,
                    )
                }
            } else {
                val b = pendingBudget
                if (b != null) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { pendingBudget = null },
                        modifier = Modifier.testTag("assistant-budget-confirm"),
                        title = { Text("ميزانية جديدة") },
                        text = {
                            Text(
                                "الفئة: " + b.what + "\nالمبلغ: " + UiText.amount(b.budget.limit, b.budget.c) +
                                    (if (b.budget.c == Cur.USD) " $" else " ل.ل") +
                                    "\n\nما ينحفظ شي قبل ما تضغط تم.",
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                val next = data.copy(budgets = data.budgets + b.budget)
                                onChange(next)
                                pendingBudget = null
                                add(ChatTurn("assistant", "انحفظت ميزانية " + b.what + ".", System.currentTimeMillis(), "text"))
                            }) { Text("تم") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { pendingBudget = null }) { Text("إلغاء") }
                        },
                    )
                }
                Composer(
                    typed = typed, recording = recording || listening, elapsed = elapsed,
                    onType = { typed = it }, onSend = { ask(typed); typed = "" },
                    onMic = {
                        // The device recogniser when this phone has one, the clip recorder otherwise.
                        if (listening) {
                            speech.stop()
                        } else if (recording) {
                            stopRecording()
                        } else if (!speechBroken && DeviceSpeech.available(context)) {
                            listening = true
                            speech.start()
                        } else {
                            startRecording()
                        }
                    },
                )
            }
        }
    }
}

private const val UNKNOWN = "ما عندي شي عن هالموضوع بدفترك، فما رح أخمّن."
private const val UNDONE = "انتراجعت."

/** One line of what a saved turn wrote: the kind, the category or the two accounts, the amount, the day, the account. */
internal fun summary(rows: List<VoiceDraft>, data: LedgerData): String = rows.joinToString("\n") { d ->
    val what = if (d.isTransfer) {
        "تحويل · " + (data.accounts.firstOrNull { it.id == d.fromAcc }?.name ?: "؟") +
            " ← " + (data.accounts.firstOrNull { it.id == d.toAcc }?.name ?: "؟")
    } else {
        (if (d.kind == TxKind.INCOME) "دخل" else "مصروف") + " · " + Cats.name(d.cat, data.cats).ifBlank { "بلا فئة" }
    }
    val acc = if (d.isTransfer) "" else " · " + (data.accounts.firstOrNull { it.id == d.fromAcc }?.name ?: "")
    what + " · " + UiText.amount(d.amount, d.cur) + (if (d.cur == Cur.USD) " $" else " ل.ل") + " · " +
        Plans.dmy(d.date.toString()) + acc
}

@Composable
private fun UserTurn(turn: ChatTurn) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Box(Modifier.hard(D.Low, shadow = 2.dp, radius = 14.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Label(turn.text, D.OnSurface, 14.sp, FontWeight.Bold)
        }
        Label("من كلامك", D.OnVariant, 10.sp, modifier = Modifier.padding(top = 2.dp, end = 4.dp))
    }
}

@Composable
private fun AssistantTurn(turn: ChatTurn, now: Long, data: LedgerData, onUndo: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        when (turn.kind) {
            "saved" -> {
                val open = ChatLogic.undoOpen(turn, now)
                Box(Modifier.hard(D.Low, shadow = 2.dp, radius = 14.dp).padding(12.dp).testTag("assistant-saved")) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label("✓ انحفظت", D.Green, 15.sp, FontWeight.ExtraBold)
                            Spacer(Modifier.weight(1f))
                            if (open) {
                                Box(Modifier.hard(D.Surface, shadow = 0.dp, radius = 10.dp, thick = 1.5.dp)
                                    .clickable { onUndo() }.testTag("assistant-undo").padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Label("تراجع", D.OnSurface, 13.sp, FontWeight.Bold)
                                }
                            }
                        }
                        Label(turn.text, D.OnSurface, 13.sp, FontWeight.Bold)
                        Label(
                            if (open) "باقي " + ChatLogic.undoLeft(turn, now) + " ثواني للتراجع." else ChatLogic.TOO_LATE,
                            D.OnVariant, 11.sp,
                        )
                    }
                }
            }
            "unknown" -> {
                Label(turn.text, D.OnSurface, 14.sp)
                Label("بس فيني أساعدك: شوف مصاريفك هالشهر، أو سجّل حركة بصوتك.", D.OnVariant, 12.sp)
                Label("ما في أرقام إلا من دفترك.", D.OnVariant, 10.sp)
            }
            else -> Label(turn.text, D.OnSurface, 14.sp)
        }
    }
}

@Composable
private fun Composer(
    typed: String, recording: Boolean, elapsed: Long,
    onType: (String) -> Unit, onSend: () -> Unit, onMic: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            .hard(D.Low, shadow = 2.dp, radius = 16.dp).padding(horizontal = 8.dp, vertical = 6.dp)
            .navigationBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(if (recording) D.Ink else D.RedFill)
                .clickable { onMic() }.testTag("assistant-chat-mic"),
            contentAlignment = Alignment.Center,
        ) { MicGlyph(22.dp, Theme.OnAccent) }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(44.dp).hard(D.Surface, shadow = 0.dp, radius = 12.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (recording) {
                Label(elapsedText(elapsed), D.OnSurface, 15.sp, FontWeight.Bold)
            } else {
                TextBox(typed, onType, "اكتب أو احكي…", Modifier.fillMaxWidth().testTag("assistant-chat-input"), size = 15)
            }
        }
        Box(Modifier.size(40.dp).clickable { onSend() }.testTag("assistant-chat-send"), contentAlignment = Alignment.Center) {
            Label("←", D.OnSurface, 18.sp, FontWeight.Bold)
        }
    }
}
