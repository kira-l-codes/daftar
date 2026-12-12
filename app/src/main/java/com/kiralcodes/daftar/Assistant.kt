@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 1.28.0: the assistant's microphone. One clip, 16 kHz mono AAC in the app's own cache folder, never longer than
 * [AssistantAi.CAP_MS], thrown away on cancel.
 */
internal class ClipRecorder(private val context: Context) {
    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    val running: Boolean get() = rec != null

    fun start(): Boolean {
        if (rec != null) return true
        val out = File(context.cacheDir, "assistant-${System.currentTimeMillis()}.m4a")
        return try {
            @Suppress("DEPRECATION")
            val r = MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16000)
            r.setAudioChannels(1)
            r.setAudioEncodingBitRate(32000)
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            rec = r
            file = out
            startedAt = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            release()
            out.delete()
            false
        }
    }

    fun elapsedMs(): Long = if (rec == null) 0L else System.currentTimeMillis() - startedAt

    /** 0 to 1 from the recorder's own amplitude report. */
    fun level(): Float {
        val r = rec ?: return 0f
        return runCatching { (r.maxAmplitude / 32767f).coerceIn(0f, 1f) }.getOrDefault(0f)
    }

    /** Stops and hands back the clip: its bytes and its type. Null when nothing usable was recorded. */
    fun stop(): Pair<ByteArray, String>? {
        val r = rec ?: return null
        rec = null
        val out = file
        file = null
        return try {
            runCatching { r.stop() }
            r.release()
            val bytes = out?.takeIf { it.exists() }?.readBytes()
            out?.delete()
            if (bytes == null || bytes.isEmpty()) null else bytes to "audio/mp4"
        } catch (e: Exception) {
            release()
            null
        }
    }

    /** Throws the clip away without keeping anything. */
    fun cancel() {
        release()
        file?.delete()
        file = null
    }

    private fun release() {
        rec?.let { r -> runCatching { r.reset() }; runCatching { r.release() } }
        rec = null
        startedAt = 0L
    }
}

/**
 * 1.28.4: when a clip ends itself. 1.28.3 stopped on a flat second and a half of quiet, which cut Kira off in the
 * middle of a sentence: a breath, a pause to think, and the clip was gone. The rule is now a small state machine with
 * three guards, and it is a separate object so each guard can be tested without a microphone:
 *
 *  - a pause inside a sentence never ends the clip, because quiet alone is not enough: the clip must have heard
 *    [MIN_SPEECH_MS] of voice first, and a pause shorter than [SILENCE_MS] resets the quiet counter;
 *  - nothing ends in the first [START_GRACE_MS], which is quiet on every clip;
 *  - only [SILENCE_MS] of real quiet after real speech ends it.
 */
internal object AutoStop {
    /** Below this the microphone is hearing room, not a voice. */
    const val LEVEL = 0.06f

    /** How long the quiet must last before the clip ends itself. */
    const val SILENCE_MS = 2_500L

    /** How much voice the clip must have heard before quiet can end it. */
    const val MIN_SPEECH_MS = 1_200L

    /** The first second of any clip is quiet; nothing may end there. */
    const val START_GRACE_MS = 1_000L

    /** One step of the machine: the elapsed time, the voice so far, and the quiet so far. */
    data class State(val elapsedMs: Long = 0L, val speechMs: Long = 0L, val quietMs: Long = 0L)

    /** Feeds one tick of the microphone level; returns the new state and whether the clip should end. */
    fun step(s: State, level: Float, tickMs: Long = 80L): Pair<State, Boolean> {
        val elapsed = s.elapsedMs + tickMs
        val next = if (level >= LEVEL) State(elapsed, s.speechMs + tickMs, 0L)
        else State(elapsed, s.speechMs, s.quietMs + tickMs)
        val stop = next.elapsedMs >= START_GRACE_MS &&
            next.speechMs >= MIN_SPEECH_MS &&
            next.quietMs >= SILENCE_MS
        return next to stop
    }
}

/**
 * 1.28.4: the pill's own geometry, and the two placement numbers. It goes anywhere in the window now instead of
 * sliding along one edge: the remembered position is a fraction of the free space, so it survives a rotation or a
 * different screen, and it is pulled back inside when the window shrinks. At rest it is see-through enough to read
 * under it, and it comes back to full strength while it is being dragged.
 */
internal object Bubble {
    val pillWidth = 96.dp
    val pillHeight = 48.dp

    /** How far from the window edge it may sit. */
    val MARGIN = 12.dp

    /** Room kept under it for the bottom bar, so it never lands on the navigation. */
    val BOTTOM_KEEP = 88.dp

    /** At rest. */
    const val REST_ALPHA = 0.66f

    /** A remembered position is a fraction of the free space; anything outside is pulled back in. */
    fun place(f: Float): Float = f.coerceIn(0f, 1f)
}

/** "0:04" for the recording sheet. */
internal fun elapsedText(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(s / 60, s % 60)
}

/** 1.28.2: the wait, counting up, so a slow answer never looks frozen. "جارٍ فهم التسجيل… 12 ث" */
internal fun waitText(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "جارٍ فهم التسجيل… " + s + " ث"
}

/**
 * 1.28.0: the assistant, from the approved Stitch screens «المساعد - الفقاعة», «المساعد - يسجّل» and «المساعد - نتيجة».
 *
 * A labelled pill that follows the user on every screen, remembers the edge and the height he left it at, and opens a
 * sheet with one way in: record. The clip goes to Gemini, which answers with the transcript and the movement, and the
 * result is the same confirm card as the voice entry.
 */
@Composable
internal fun AssistantHost(
    data: LedgerData, onChange: (LedgerData) -> Unit, newId: () -> String,
    onSettings: () -> Unit, onOpenTx: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = Store.aiKey(context)
    val recorder = remember { ClipRecorder(context) }
    var open by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var level by remember { mutableFloatStateOf(0f) }
    var thinking by remember { mutableStateOf(false) }
    var thinkingMs by remember { mutableLongStateOf(0L) }
    var problem by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<VoiceDraft?>(null) }
    var drafts by remember { mutableStateOf<List<VoiceDraft>>(emptyList()) }
    var heard by remember { mutableStateOf("") }
    var denied by remember { mutableStateOf(false) }

    fun beginRecording() {
        problem = ""
        denied = false
        if (!AssistantAi.canRecord(key)) { problem = AssistantAi.NO_KEY; return }
        if (!recorder.start()) { problem = AssistantAi.OFFLINE; return }
        elapsed = 0L
        level = 0f
        recording = true
    }

    fun finishRecording() {
        val clip = recorder.stop()
        recording = false
        elapsed = 0L
        level = 0f
        if (clip == null) { problem = AssistantAi.UNCLEAR; return }
        if (clip.first.size < 2000) { problem = AssistantAi.UNCLEAR; return }
        val last = data.txs.lastOrNull()?.c ?: Cur.USD
        thinking = true
        scope.launch {
            val answer = withContext(Dispatchers.IO) {
                AssistantAi.ask(clip.first, clip.second, data.cats, key, java.time.LocalDate.now(), last, data.accounts)
            }
            thinking = false
            val all = answer.drafts
            when {
                // One movement stays the card it has always been.
                all.size == 1 -> { problem = ""; draft = all.first(); heard = answer.transcript }
                all.size > 1 -> { problem = ""; drafts = all; heard = answer.transcript }
                else -> problem = answer.problem
            }
        }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginRecording() else denied = true
    }

    // The clock and the level while a clip is being recorded, the hard stop at the cap, and 1.28.3's auto-stop:
    // a second and a half of quiet after the sentence ends the clip, so a movement is not two extra taps.
    LaunchedEffect(recording) {
        var state = AutoStop.State()
        while (recording) {
            elapsed = recorder.elapsedMs()
            level = recorder.level()
            val (next, stop) = AutoStop.step(state, level)
            state = next
            if (AssistantAi.capped(elapsed)) { finishRecording(); break }
            if (stop) { finishRecording(); break }
            delay(80)
        }
    }

    // The clock while the clip is on its way to Google: the model can take a minute, and a still sheet looks frozen.
    LaunchedEffect(thinking) {
        thinkingMs = 0L
        while (thinking) {
            delay(1000)
            thinkingMs += 1000L
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val density = LocalDensity.current
        // 1.28.4: the bubble is placed anywhere in the window, kept off the bottom bar and the screen edges.
        val pillW = Bubble.pillWidth
        val pillH = Bubble.pillHeight
        val maxX = (w - pillW - Bubble.MARGIN).coerceAtLeast(0.dp)
        val maxY = (h - pillH - Bubble.BOTTOM_KEEP).coerceAtLeast(0.dp)
        var fx by remember { mutableFloatStateOf(Bubble.place(Store.bubbleX(context))) }
        var fy by remember { mutableFloatStateOf(Bubble.place(Store.bubbleY(context))) }
        var dragging by remember { mutableStateOf(false) }

        if (!open && draft == null && drafts.isEmpty() && !thinking) {
            Box(
                Modifier
                    .offset(x = maxX * fx, y = maxY * fy)
                    .alpha(if (dragging) 1f else Bubble.REST_ALPHA)
                    .pointerInput(maxX, maxY) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                Store.setBubblePos(context, fx, fy)
                            },
                            onDragCancel = { dragging = false },
                        ) { change, drag ->
                            change.consume()
                            val dx = with(density) { drag.x.toDp() }
                            val dy = with(density) { drag.y.toDp() }
                            fx = (fx + if (maxX.value > 0f) dx.value / maxX.value else 0f).coerceIn(0f, 1f)
                            fy = (fy + if (maxY.value > 0f) dy.value / maxY.value else 0f).coerceIn(0f, 1f)
                        }
                    },
            ) {
                AssistantPill(onClick = {
                    // 1.30.1: start the warm-up on the tap, so the first clip does not pay for the handshake.
                    scope.launch { withContext(Dispatchers.IO) { AssistantAi.warm(key) } }
                    open = true
                })
            }
        }

        // 1.30.0: the bubble opens the conversation now, not the one-shot sheet.
        if (open && draft == null && drafts.isEmpty() && !thinking) {
            AssistantChatScreen(
                data = data, key = key, newId = newId,
                onClose = { open = false; problem = ""; denied = false },
                onChange = onChange,
                onSettings = { open = false; onSettings() },
            )
            return@BoxWithConstraints
        }

        if (false && open && draft == null && drafts.isEmpty() && !thinking) {
            AssistantSheet(
                data = data, key = key, recording = recording, elapsed = elapsed, level = level,
                problem = problem, denied = denied,
                onRecord = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) beginRecording() else askMic.launch(Manifest.permission.RECORD_AUDIO)
                },
                onStop = { finishRecording() },
                onCancelRecording = { recorder.cancel(); recording = false; elapsed = 0L; level = 0f },
                onClose = { open = false; problem = ""; denied = false },
                onSettings = { open = false; onSettings() },
                onChip = { id -> open = false; onOpenTx(id) },
            )
        }

        if (thinking) {
            Box(Modifier.fillMaxSize().testTag("assistant-thinking")) {
                Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)))
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Label(waitText(thinkingMs), D.OnSurface, 16.sp, FontWeight.Bold)
                    Label("التسجيل ينبعث إلى خدمة Google، وقد يستغرق حتى دقيقة.", D.OnVariant, 11.sp)
                }
            }
        }

        if (drafts.size > 1) {
            AssistantListCard(
                data = data, drafts = drafts, newId = newId, transcript = heard,
                onCancel = { drafts = emptyList(); open = false; problem = "" },
                onSave = { next -> onChange(next); drafts = emptyList(); open = false; problem = "" },
                onChangeData = onChange,
            )
        }

        val d = draft
        if (d != null) {
            VoiceConfirmCard(
                data = data, draft = d, newId = newId, fromAi = true,
                amountWarning = AssistantAi.amountLooksWrong(d.text, d.amount, d.cur),
                onCancel = { draft = null; open = false; problem = "" },
                onSave = { next -> onChange(next); draft = null; open = false; problem = "" },
                onChangeData = onChange,
            )
        }
    }
}

/** The labelled pill: a chat mark and the word «مساعد», in the app's own paper-cut style. */
@Composable
internal fun AssistantPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(48.dp).hard(D.RedFill, shadow = 3.dp, radius = 24.dp).clickable(onClick = onClick)
            .testTag("assistant-pill").padding(start = 18.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label("مساعد", Theme.OnAccent, 15.sp, FontWeight.ExtraBold)
        ChatGlyph(20.dp, Theme.OnAccent)
    }
}

/**
 * The sheet: title, the one line that says where the audio goes, the last three things said or saved, and one record
 * button. No text field and no keyboard, as approved.
 */
@Composable
internal fun AssistantSheet(
    data: LedgerData, key: String, recording: Boolean, elapsed: Long, level: Float, problem: String, denied: Boolean,
    onRecord: () -> Unit, onStop: () -> Unit, onCancelRecording: () -> Unit, onClose: () -> Unit,
    onSettings: () -> Unit, onChip: (String) -> Unit,
) {
    Box(Modifier.fillMaxSize().testTag("assistant-sheet")) {
        Box(Modifier.fillMaxSize().background(D.Surface.copy(alpha = 0.88f)).clickable { onClose() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(D.Surface).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
            Box(Modifier.padding(top = 10.dp).width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(D.Outline))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Label("المساعد", D.OnSurface, 20.sp, FontWeight.ExtraBold)
                    Label("الصوت ينبعث إلى خدمة Google ليفهم الجملة.", D.OnVariant, 12.sp, modifier = Modifier.testTag("assistant-google-line"))
                }
                val recent = data.txs.sortedByDescending { it.d }.take(3)
                if (recent.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Label("آخر ما قلته", D.OnVariant, 11.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            recent.reversed().forEach { t ->
                                Box(
                                    Modifier.hard(D.Low, shadow = 0.dp, radius = 10.dp, thick = 1.5.dp).clickable { onChip(t.id) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Label(
                                        (if (t.n.isNotBlank()) t.n else Cats.chipName(t.cat, data.cats)) + " · " +
                                            UiText.amount(t.a, t.c) + " · " + Plans.dmy(t.d),
                                        D.OnSurface, 11.sp, FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                when {
                    // No key: the assistant cannot work at all, so it says so and offers the way to the settings.
                    !AssistantAi.canRecord(key) -> {
                        Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(12.dp)) {
                            Text(AssistantAi.NO_KEY, color = D.Red, fontFamily = Display, fontSize = 13.sp, modifier = Modifier.testTag("assistant-no-key"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable { onClose() }.testTag("assistant-close"), contentAlignment = Alignment.Center) {
                                Label("إغلاق", D.OnSurface, 15.sp, FontWeight.Bold)
                            }
                            Box(Modifier.weight(1f).height(52.dp).hard(D.Ink).clickable { onSettings() }.testTag("assistant-settings"), contentAlignment = Alignment.Center) {
                                Label("الإعدادات", Theme.OnAccent, 15.sp, FontWeight.ExtraBold)
                            }
                        }
                    }
                    recording -> {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Label(elapsedText(elapsed), D.OnSurface, 30.sp, FontWeight.ExtraBold, modifier = Modifier.testTag("assistant-timer"))
                            LevelBars(level, Modifier.fillMaxWidth().height(44.dp).testTag("assistant-level"))
                            Label(if (elapsed >= AssistantAi.CAP_MS - 3000) "آخر ثوانٍ…" else "سجّل جملتك", D.OnVariant, 11.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f).height(52.dp).hard(D.Low).clickable { onCancelRecording() }.testTag("assistant-cancel"), contentAlignment = Alignment.Center) {
                                Label("إلغاء", D.OnSurface, 15.sp, FontWeight.Bold)
                            }
                            // 1.28.4: a labelled way out, so the clip can be ended by hand instead of waiting on silence.
                            Box(
                                Modifier.weight(1f).height(52.dp).hard(D.Ink).clickable { onStop() }.testTag("assistant-stop"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Label("خلّصت", Theme.OnAccent, 15.sp, FontWeight.ExtraBold)
                            }
                        }
                    }
                    else -> {
                        if (problem.isNotEmpty()) {
                            Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(12.dp)) {
                                Text(problem, color = D.Red, fontFamily = Display, fontSize = 13.sp, modifier = Modifier.testTag("assistant-problem"))
                            }
                        }
                        if (denied) {
                            Box(Modifier.fillMaxWidth().hard(D.Low, shadow = 0.dp).padding(12.dp)) {
                                Text(
                                    "المساعد يحتاج إذن الميكروفون ليسجّل. فيك تعطيه الإذن من إعدادات الهاتف.",
                                    color = D.Red, fontFamily = Display, fontSize = 13.sp, modifier = Modifier.testTag("assistant-denied"),
                                )
                            }
                        }
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier.size(76.dp).clip(CircleShape).background(D.RedFill).border(2.dp, D.Edge, CircleShape)
                                    .clickable { onRecord() }.testTag("assistant-record"),
                                contentAlignment = Alignment.Center,
                            ) { MicGlyph(30.dp, Color.White) }
                            Label("اضغط وسجّل حركتك", D.OnVariant, 12.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(52.dp).hard(D.Low).clickable { onClose() }.testTag("assistant-close"), contentAlignment = Alignment.Center) {
                            Label("إغلاق", D.OnSurface, 15.sp, FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** The flat red bars that follow the microphone, the same shape as the approved screen. */
@Composable
private fun LevelBars(level: Float, modifier: Modifier = Modifier) {
    val l = level.coerceIn(0f, 1f)
    Canvas(modifier) {
        val bars = 24
        val gap = size.width / (bars * 2.4f)
        val w = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val shape = 0.3f + 0.7f * kotlin.math.abs(kotlin.math.sin((i + 1) * 0.6f))
            val h = (size.height * (0.15f + 0.85f * l * shape)).coerceAtLeast(3f)
            drawRoundRect(
                color = if (l > 0.02f) D.Red.copy(alpha = 0.4f + 0.6f * l) else D.Outline,
                topLeft = Offset(i * (w + gap), (size.height - h) / 2f), size = Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w / 2f, w / 2f),
            )
        }
    }
}

/** The assistant's mark: a speech bubble with two lines in it, not a microphone. */
@Composable
internal fun ChatGlyph(size: androidx.compose.ui.unit.Dp = 20.dp, color: Color = Color.White) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val c = color
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(4f * u, 5f * u)
            lineTo(20f * u, 5f * u)
            lineTo(20f * u, 16f * u)
            lineTo(12f * u, 16f * u)
            lineTo(7f * u, 20f * u)
            lineTo(7f * u, 16f * u)
            lineTo(4f * u, 16f * u)
            close()
        }
        drawPath(path, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawLine(c, Offset(8f * u, 9.5f * u), Offset(16f * u, 9.5f * u), strokeWidth = 1.6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(c, Offset(8f * u, 12.5f * u), Offset(13f * u, 12.5f * u), strokeWidth = 1.6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}
