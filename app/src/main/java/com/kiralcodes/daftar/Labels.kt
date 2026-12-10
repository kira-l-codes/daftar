@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/**
 * 1.24.0: a tag (وسم) is a short label a movement can carry, like عيد or سفر. It is not a category:
 * a movement keeps its category, and a tag cuts across categories and accounts.
 * [col] indexes [TagColors]; nothing else about a tag is stored.
 */
data class Tag(val id: String, val name: String, val col: Int = 0)

/** The six paper colours a tag can take: a saturated ink for the strip and the text, a pale tint for the fill, in both looks. */
object TagColors {
    const val COUNT = 6

    fun ink(i: Int): Color {
        val k = ((i % COUNT) + COUNT) % COUNT
        return if (Theme.dark) when (k) {
            0 -> Color(0xFFE5B85C); 1 -> Color(0xFFE58A76); 2 -> Color(0xFF9CBF86)
            3 -> Color(0xFF7DA3D1); 4 -> Color(0xFFC79BC2); else -> Color(0xFFD9A075)
        } else when (k) {
            0 -> Color(0xFF8A6410); 1 -> Color(0xFFA23C2B); 2 -> Color(0xFF4D6540)
            3 -> Color(0xFF264B73); 4 -> Color(0xFF7A4A74); else -> Color(0xFF9A5B2E)
        }
    }

    fun fill(i: Int): Color {
        val k = ((i % COUNT) + COUNT) % COUNT
        return if (Theme.dark) when (k) {
            0 -> Color(0xFF3A3020); 1 -> Color(0xFF3B2420); 2 -> Color(0xFF263122)
            3 -> Color(0xFF22303F); 4 -> Color(0xFF352733); else -> Color(0xFF3A2C22)
        } else when (k) {
            0 -> Color(0xFFF8E9C8); 1 -> Color(0xFFF3DFD8); 2 -> Color(0xFFE4EBDC)
            3 -> Color(0xFFDDE8F3); 4 -> Color(0xFFEFE0EE); else -> Color(0xFFF6E4D4)
        }
    }
}

/** The rules of tags, with no Android in them: same shape as the rest of the logic files. */
object Tags {
    const val MAX_NAME = 20

    /** Trimmed, single spaces, at most [MAX_NAME] letters. What is shown is what is stored. */
    fun clean(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)

    fun byId(data: LedgerData, id: String): Tag? = data.labels.firstOrNull { it.id == id }

    /** The tags a movement carries, in stored order, skipping ids that are gone. */
    fun of(data: LedgerData, ids: List<String>): List<Tag> = ids.mapNotNull { byId(data, it) }

    fun used(data: LedgerData, id: String): Int = data.txs.count { id in it.labels }

    /** Tags by how many movements carry them, most used first, then by name. */
    fun byUse(data: LedgerData): List<Tag> {
        val counts = HashMap<String, Int>()
        data.txs.forEach { t -> t.labels.forEach { id -> counts[id] = (counts[id] ?: 0) + 1 } }
        return data.labels.sortedWith(compareByDescending<Tag> { counts[it.id] ?: 0 }.thenBy { it.name })
    }

    /** What this tag's movements cost in the month of [monthKey] ("2026-12"), per currency. Transfers, debts and goal money are neither income nor expense. */
    fun monthSpend(data: LedgerData, id: String, monthKey: String): Map<Cur, Long> {
        val out = HashMap<Cur, Long>()
        data.txs.forEach { t ->
            if (id in t.labels && t.kind == TxKind.EXPENSE && t.d.startsWith(monthKey)) out[t.c] = (out[t.c] ?: 0L) + t.a
        }
        return out
    }

    /** "12 حركة · هذا الشهر -$340" / "لا حركات" for the tag card. */
    fun subtitle(data: LedgerData, id: String, monthKey: String): String {
        val n = used(data, id)
        if (n == 0) return "لا حركات"
        val spend = monthSpend(data, id, monthKey)
        val usd = spend[Cur.USD] ?: 0L
        val lbp = spend[Cur.LBP] ?: 0L
        val head = UiText.count(n, "حركة واحدة", "حركات")
        return when {
            usd > 0L && lbp > 0L -> head + " · هذا الشهر -" + UiText.amount(usd, Cur.USD) + " و-" + UiText.amount(lbp, Cur.LBP)
            usd > 0L -> head + " · هذا الشهر -" + UiText.amount(usd, Cur.USD)
            lbp > 0L -> head + " · هذا الشهر -" + UiText.amount(lbp, Cur.LBP)
            else -> head
        }
    }

    /** Adds a tag unless the name is empty or already taken (any case). Returns the data and the new tag, or the data unchanged and null. */
    fun add(data: LedgerData, rawName: String, col: Int, newId: () -> String): Pair<LedgerData, Tag?> {
        val name = clean(rawName)
        if (name.isEmpty()) return data to null
        if (data.labels.any { it.name.equals(name, ignoreCase = true) }) return data to null
        val tag = Tag(newId(), name, ((col % TagColors.COUNT) + TagColors.COUNT) % TagColors.COUNT)
        return data.copy(labels = data.labels + tag) to tag
    }

    fun rename(data: LedgerData, id: String, rawName: String): LedgerData {
        val name = clean(rawName)
        if (name.isEmpty()) return data
        if (data.labels.any { it.id != id && it.name.equals(name, ignoreCase = true) }) return data
        return data.copy(labels = data.labels.map { if (it.id == id) it.copy(name = name) else it })
    }

    fun recolor(data: LedgerData, id: String, col: Int): LedgerData {
        val k = ((col % TagColors.COUNT) + TagColors.COUNT) % TagColors.COUNT
        return data.copy(labels = data.labels.map { if (it.id == id) it.copy(col = k) else it })
    }

    /** Deleting a tag takes it off every movement and deletes no movement. */
    fun delete(data: LedgerData, id: String): LedgerData = data.copy(
        labels = data.labels.filterNot { it.id == id },
        txs = data.txs.map { t -> if (id in t.labels) t.copy(labels = t.labels - id) else t },
    )

    /** A stored id that points at a tag that is gone is dropped; called when the file is read and before it is written. */
    fun cleanTxs(data: LedgerData): List<Tx> {
        val ids = data.labels.map { it.id }.toSet()
        return data.txs.map { t -> if (t.labels.all { it in ids }) t else t.copy(labels = t.labels.filter { it in ids }) }
    }
}

// ---------- the tag itself, drawn as a paper index tab ----------

/** A tag tab: pale fill, ink border, a saturated strip on the leading edge. [on] is an applied tag, off is a suggestion. */
@Composable
internal fun TagTab(
    tag: Tag, on: Boolean = true, small: Boolean = false,
    onClick: (() -> Unit)? = null, onRemove: (() -> Unit)? = null, modifier: Modifier = Modifier,
) {
    val h = if (small) 24.dp else 30.dp
    val shape = RoundedCornerShape(if (small) 6.dp else 8.dp)
    val bw = if (small) 1.5.dp else 2.dp
    val strip = if (small) 4.dp else 5.dp
    Row(
        modifier.height(h).clip(shape)
            .background(if (on) TagColors.fill(tag.col) else Theme.Raised)
            .border(bw, if (on) D.Edge else D.Outline, shape)
            .drawBehind {
                val w = strip.toPx(); val b = bw.toPx()
                drawRect(TagColors.ink(tag.col), topLeft = Offset(size.width - w - b, b), size = Size(w, size.height - 2 * b))
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = strip + 5.dp, end = if (onRemove != null) 4.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            tag.name, color = if (on) TagColors.ink(tag.col) else D.OnVariant, fontFamily = Display,
            fontSize = if (small) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
        if (onRemove != null) {
            Box(Modifier.size(18.dp).clip(CircleShape).clickable(onClick = onRemove).testTag("tag-remove-" + tag.id), contentAlignment = Alignment.Center) {
                Text("\u00D7", color = TagColors.ink(tag.col), fontFamily = Display, fontSize = if (small) 12.sp else 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The dashed "add a tag" tab. */
@Composable
internal fun AddTagTab(open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.height(30.dp).clip(RoundedCornerShape(8.dp))
            .drawBehind { drawRoundRect(D.Edge, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))) }
            .clickable(onClick = onClick).testTag("tag-add-open").padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (open) "\u00D7" else "+ وسم", color = D.OnVariant, fontFamily = Display, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}

/** Six colour dots; the chosen one carries a ring and a tick. */
@Composable
internal fun TagDots(selected: Int, size: Dp = 28.dp, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until TagColors.COUNT) {
            Box(
                Modifier.size(size).clip(CircleShape).background(TagColors.ink(i))
                    .then(if (i == selected) Modifier.border(3.dp, D.Edge, CircleShape) else Modifier)
                    .clickable { onPick(i) }.testTag("tag-col-$i"),
                contentAlignment = Alignment.Center,
            ) { if (i == selected) CheckIcon() }
        }
    }
}

/**
 * The tag row a movement form carries: the applied tags with an x, a dashed "+ وسم" that opens a strip of
 * the other tags and a field to make a new one in place. Shared by the full form and the quick entry.
 */
@Composable
internal fun TagRow(
    data: LedgerData, chosen: List<String>, onToggle: (String) -> Unit, onCreate: (String, Int) -> Unit,
    modifier: Modifier = Modifier, label: String = "الوسوم",
) {
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var col by remember { mutableStateOf(0) }
    val applied = Tags.of(data, chosen)
    val others = Tags.byUse(data).filter { it.id !in chosen }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) { Label(label, D.OnVariant, 12.sp) }
            applied.forEach { t -> TagTab(t, on = true, onRemove = { onToggle(t.id) }) }
            AddTagTab(open, onClick = { open = !open })
        }
        if (open) {
            Column(Modifier.fillMaxWidth().hard(D.Low).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (others.isEmpty()) {
                    Label("لا توجد وسوم أخرى.", D.OnVariant, 12.sp)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        others.forEach { t -> TagTab(t, on = false, small = true, onClick = { onToggle(t.id) }) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(40.dp).hard(Theme.Raised).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                        TextBox(name, { name = it.take(Tags.MAX_NAME) }, "وسم جديد", Modifier.fillMaxWidth().testTag("tag-new-name"), size = 14)
                    }
                    Box(
                        Modifier.height(40.dp).width(56.dp).hard(if (name.isBlank()) D.Container else D.Ink)
                            .clickable { if (name.isNotBlank()) { onCreate(name, col); name = "" } }.testTag("tag-new-save"),
                        contentAlignment = Alignment.Center,
                    ) { Label("إضافة", if (name.isBlank()) D.OnVariant else Theme.OnAccent, 12.sp, FontWeight.Bold) }
                }
                TagDots(col, size = 26.dp) { col = it }
            }
        }
    }
}

// ---------- the tags screen ----------

/** "الوسوم": every tag with its count and this month's cost, a tag made or changed in place, and a tap to open its movements. */
@Composable
internal fun LabelsScreen(
    data: LedgerData, today: () -> LocalDate, newId: () -> String,
    onBack: () -> Unit, onChange: (LedgerData) -> Unit, onOpen: (String) -> Unit,
) {
    val monthKey = today().toString().substring(0, 7)
    // null: no card open. "": a new tag. Otherwise the id being edited.
    var editing by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var col by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Tag?>(null) }
    val tags = Tags.byUse(data)

    fun startNew() { editing = ""; name = ""; col = data.labels.size % TagColors.COUNT; error = "" }
    fun startEdit(t: Tag) { editing = t.id; name = t.name; col = t.col; error = "" }

    fun save() {
        val id = editing ?: return
        val clean = Tags.clean(name)
        if (clean.isEmpty()) { error = "اكتب اسم الوسم."; return }
        if (data.labels.any { it.id != id && it.name.equals(clean, ignoreCase = true) }) { error = "هذا الوسم موجود."; return }
        val next = if (id.isEmpty()) Tags.add(data, clean, col, newId).first else Tags.recolor(Tags.rename(data, id, clean), id, col)
        onChange(next)
        editing = null; name = ""; error = ""
    }

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("الوسوم", onBack) { IconBox({ startNew() }, tag = "tag-add") { PlusGlyph(D.OnSurface, 24.dp) } }
            if (data.labels.isEmpty() && editing == null) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(24.dp))
                    Box(Modifier.size(96.dp).hard(Theme.Raised), contentAlignment = Alignment.Center) { TagTab(Tag("t", "وسم", 0)) }
                    Label("لا توجد وسوم بعد", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                    Text(
                        "الوسم يجمع حركات من كل الفئات والحسابات: عيد، سفر، بيت. افتح أي حركة وأضف إليها وسماً.",
                        color = D.OnVariant, fontFamily = Display, fontSize = 13.sp,
                    )
                    InkButton("وسم جديد", { startNew() }, Modifier.fillMaxWidth().testTag("tag-empty-add"))
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Label("الوسم يجمع حركات من كل الفئات والحسابات.", D.OnVariant, 12.sp) }
                    if (editing != null) {
                        item {
                            Column(Modifier.fillMaxWidth().hard(D.Low).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Label(if (editing == "") "وسم جديد" else "تعديل الوسم", D.OnVariant, 13.sp, FontWeight.Bold)
                                Box(Modifier.fillMaxWidth().height(46.dp).hard(Theme.Raised).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                    TextBox(name, { name = it.take(Tags.MAX_NAME); error = "" }, "اسم الوسم", Modifier.fillMaxWidth().testTag("tag-name"), size = 16)
                                }
                                TagDots(col) { col = it }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    InkButton("حفظ", { save() }, Modifier.weight(1f).testTag("tag-save"))
                                    if (editing == "") {
                                        InkButton("إلغاء", { editing = null; error = "" }, Modifier.weight(1f), filled = false)
                                    } else {
                                        InkButton("حذف", { confirm = Tags.byId(data, editing ?: "") }, Modifier.weight(1f), filled = false)
                                    }
                                }
                                if (error.isNotEmpty()) Label(error, D.Red, 13.sp)
                            }
                        }
                    }
                    items(tags) { t ->
                        Box(
                            Modifier.fillMaxWidth().hard(D.Low)
                                .drawBehind {
                                    drawRect(
                                        TagColors.ink(t.col), topLeft = Offset(size.width - 12.dp.toPx() - 2.dp.toPx(), 2.dp.toPx()),
                                        size = Size(12.dp.toPx(), size.height - 4.dp.toPx()),
                                    )
                                }
                                .clickable { onOpen(t.id) }.testTag("tag-card-" + t.id)
                                // The colour strip sits on the leading edge, so the text starts clear of it.
                                .padding(start = 24.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Label(t.name, D.OnSurface, 17.sp, FontWeight.Bold)
                                    // Two currencies make this line long, so it wraps instead of running into the card's edge.
                                    Text(
                                        Tags.subtitle(data, t.id, monthKey), color = D.OnVariant, fontFamily = Display,
                                        fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconBox({ startEdit(t) }, tag = "tag-edit-" + t.id) { PencilIcon() }
                            }
                        }
                    }
                    item {
                        Box(
                            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp))
                                .drawBehind { drawRoundRect(D.Edge, cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))) }
                                .clickable { startNew() }.testTag("tag-add-card"),
                            contentAlignment = Alignment.Center,
                        ) { Label("+ وسم جديد", D.OnSurface, 15.sp, FontWeight.Bold) }
                    }
                }
            }
        }
        val c = confirm
        if (c != null) {
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text("حذف الوسم «" + c.name + "»؟") },
                text = {
                    Text(
                        if (Tags.used(data, c.id) == 0) "لا حركة تحمل هذا الوسم." else
                            "سيُنزع الوسم من " + UiText.count(Tags.used(data, c.id), "حركة واحدة", "حركات") + ". الحركات نفسها لا تُحذف، ووسومها الأخرى تبقى.",
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        onChange(Tags.delete(data, c.id)); confirm = null; editing = null; name = ""; error = ""
                    }) { Text("حذف") }
                },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء") } },
            )
        }
    }
}
