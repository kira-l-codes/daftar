@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Ledger-book look: cream paper, dark ink, thin ruled lines, green for "owed to me", brick red for "I owe". */
val Display: FontFamily = FontFamily.Serif

object Palette {
    val Bg = Color(0xFFFBF8F2)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF1F1C18)
    val Muted = Color(0xFF7A7367)
    val Line = Color(0xFFE3DCCB)
    val Chip = Color(0xFFEFE9DC)
    val Green = Color(0xFF246345)
    val GreenSoft = Color(0xFFE3EEE6)
    val Red = Color(0xFF9E382B)
    val RedSoft = Color(0xFFF4E1DD)
}

sealed interface Route {
    data object Home : Route
    data class PersonPage(val id: String) : Route
    data class Editor(val personId: String?, val entryId: String?, val dir: Int = 0, val settle: Boolean = false) : Route
    data object Menu : Route
    data object Reports : Route
    data object Updates : Route
}

object UiText {
    fun amount(minor: Long, cur: Cur): String = if (cur == Cur.USD) "$" + Ledger.formatAmount(minor, cur) else Ledger.formatAmount(minor, cur) + " " + cur.symbol
    /** Net with an explicit sign, pinned left-to-right so the minus cannot hop to the wrong side in an RTL line. */
    fun signed(net: Long, cur: Cur): String = "\u200E" + (if (net < 0) "-" else if (net > 0) "+" else "") + amount(Math.abs(net), cur) + "\u200E"
    fun side(balance: Long): String = if (balance > 0) "لي" else if (balance < 0) "له" else "مسدّد"
    fun sideLong(balance: Long): String = if (balance > 0) "لي عنده" else if (balance < 0) "له عندي" else "مسدّد"
    fun color(balance: Long): Color = if (balance > 0) Palette.Green else if (balance < 0) Palette.Red else Palette.Muted
    fun count(n: Int, one: String, many: String): String = if (n == 1) one else "$n $many"
}

@Composable
fun DaftarScreen(
    data: LedgerData,
    onChange: (LedgerData) -> Unit,
    today: () -> LocalDate = { LocalDate.now() },
    newId: () -> String = { "x" + System.currentTimeMillis().toString(36) + (1000..9999).random() },
    updates: UpdateUiState = UpdateUiState(),
    updateAuto: Boolean = true,
    onUpdateAuto: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onCancelUpdate: () -> Unit = {},
    opens: Int = 0,
    currentVersion: String = BuildConfig.VERSION_NAME,
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    onExport: () -> Unit = {},
    onShare: (String) -> Unit = {},
    restorePreview: LedgerData? = null,
    onRestoreConfirm: () -> Unit = {},
    onRestoreCancel: () -> Unit = {},
    initialRoute: Route = Route.Home,
    initialCur: Cur? = null,
    initialSort: SortBy = SortBy.DATE,
    initialQuery: String = "",
    lastBackupMs: Long = 0L,
    backupRemind: Boolean = true,
    onBackupRemind: (Boolean) -> Unit = {},
    lastCur: Cur? = null,
    onLastCur: (Cur) -> Unit = {},
    lockOn: Boolean = false,
    bioOn: Boolean = false,
    bioAvailable: Boolean = false,
    onSetLock: (String) -> Unit = {},
    onClearLock: (String) -> Boolean = { false },
    onBioOn: (Boolean) -> Unit = {},
    onStatementPdf: (String) -> Unit = {},
    onWhatsApp: (String) -> Unit = {},
) {
    var route by remember { mutableStateOf(initialRoute) }
    var cur by remember { mutableStateOf(initialCur) }
    var sort by remember { mutableStateOf(initialSort) }
    var query by remember { mutableStateOf(initialQuery) }
    var dismissedOpen by remember { mutableStateOf(-1) }

    fun back() {
        route = when (val r = route) {
            is Route.Editor -> if (r.personId != null) Route.PersonPage(r.personId) else Route.Home
            Route.Reports, Route.Updates -> Route.Menu
            else -> Route.Home
        }
    }
    BackHandler(enabled = route != Route.Home) { back() }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = lightColorScheme(primary = Palette.Ink, onPrimary = Color.White, surface = Color.White, surfaceContainerHigh = Color.White)) {
            Box(Modifier.fillMaxSize().background(Palette.Bg)) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "route",
                ) { r ->
                    when (r) {
                        Route.Home -> HomeScreen(
                            data = data, cur = cur, sort = sort, query = query,
                            onCur = { cur = it }, onSort = { sort = it }, onQuery = { query = it },
                            onOpen = { route = Route.PersonPage(it) },
                            onAdd = { route = Route.Editor(null, null, 1) },
                            onQuickAdd = { pid -> route = Route.Editor(pid, null, 1) },
                            onMenu = { route = Route.Menu },
                            banner = if (updates.phase == UpdatePhase.AVAILABLE && updates.info != null && dismissedOpen != opens) updates.info else null,
                            onUpdate = { route = Route.Updates },
                            onLater = { dismissedOpen = opens },
                            lastBackupMs = lastBackupMs, backupRemind = backupRemind, today = today,
                        )
                        is Route.PersonPage -> PersonScreen(
                            data = data, personId = r.id,
                            onBack = { route = Route.Home },
                            onAdd = { dir -> route = Route.Editor(r.id, null, dir) },
                            onSettle = { route = Route.Editor(r.id, null, 0, settle = true) },
                            onEdit = { id -> route = Route.Editor(r.id, id, 0) },
                            onChange = onChange, newId = newId, today = today, onShare = onShare,
                            onWhatsApp = { onWhatsApp(r.id) }, onStatementPdf = { onStatementPdf(r.id) },
                        )
                        is Route.Editor -> EditorScreen(
                            data = data, personId = r.personId, entryId = r.entryId, presetDir = r.dir, presetCur = cur,
                            settle = r.settle, lastCur = lastCur, onLastCur = onLastCur,
                            today = today, newId = newId, onBack = { back() },
                            onSave = { next, pid ->
                                onChange(next)
                                route = Route.PersonPage(pid)
                            },
                        )
                        Route.Menu -> MenuScreen(
                            data = data, version = currentVersion, hasUpdate = updates.phase == UpdatePhase.AVAILABLE,
                            onBack = { route = Route.Home },
                            onReports = { route = Route.Reports }, onBackup = onBackup, onRestore = onRestore, onExport = onExport,
                            onUpdates = { route = Route.Updates },
                            lastBackupMs = lastBackupMs, backupRemind = backupRemind, onBackupRemind = onBackupRemind,
                            lockOn = lockOn, bioOn = bioOn, bioAvailable = bioAvailable,
                            onSetLock = onSetLock, onClearLock = onClearLock, onBioOn = onBioOn,
                            onStatementPdf = onStatementPdf, today = today,
                        )
                        Route.Reports -> ReportsScreen(data = data, onBack = { route = Route.Menu }, onOpen = { route = Route.PersonPage(it) })
                        Route.Updates -> UpdatesScreen(
                            state = updates, auto = updateAuto, currentVersion = currentVersion, onAuto = onUpdateAuto,
                            onCheck = onCheckUpdate, onInstall = onInstallUpdate, onCancel = onCancelUpdate, onBack = { route = Route.Menu },
                        )
                    }
                }
                if (restorePreview != null) {
                    AlertDialog(
                        onDismissRequest = onRestoreCancel,
                        title = { Text("استرجاع نسخة احتياطية؟") },
                        text = {
                            Text(
                                "في النسخة " + UiText.count(restorePreview.people.size, "شخص واحد", "أشخاص") + " و" + UiText.count(restorePreview.entries.size, "قيد واحد", "قيود") +
                                    ". رح تنستبدل بياناتك الحالية فيها. إذا بدك تحتفظ بالحالية، احفظ نسخة احتياطية أول.",
                            )
                        },
                        confirmButton = { TextButton(onClick = onRestoreConfirm) { Text("استرجاع") } },
                        dismissButton = { TextButton(onClick = onRestoreCancel) { Text("إلغاء") } },
                    )
                }
            }
        }
    }
}

// ---------- shared pieces ----------

@Composable
private fun Hairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
}

@Composable
private fun Paper(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Card).border(1.dp, Palette.Line, RoundedCornerShape(14.dp))) { content() }
}

@Composable
private fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val shape = RoundedCornerShape(12.dp)
    val base = modifier.height(48.dp).clip(shape)
    val styled = if (filled) base.background(Palette.Ink) else base.background(Palette.Chip)
    Box(styled.clickable(onClick = onClick).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (filled) Color.White else Palette.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Segment(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(Palette.Chip).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(8.dp)).background(if (on) Palette.Ink else Color.Transparent).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) Color.White else Palette.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Palette.Ink else Palette.Chip).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Color.White else Palette.Ink, fontSize = 14.sp) }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("\u2192  رجوع", color = Palette.Ink, fontSize = 16.sp, modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onBack).padding(vertical = 10.dp, horizontal = 4.dp))
        }
        Text(title, color = Palette.Ink, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
    }
}

/** Shows thousands commas while the stored text stays plain; the cursor maps through the commas. */
object ThousandsTransform : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val raw = text.text
        val shown = Ledger.groupTyping(raw)
        val dot = raw.indexOf('.').let { if (it < 0) raw.length else it }
        val toShown = IntArray(raw.length + 1)
        var j = 0
        for (i in raw.indices) {
            if (i in 1 until dot && (dot - i) % 3 == 0) j++
            toShown[i] = j
            j++
        }
        toShown[raw.length] = j
        val mapping = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = toShown[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int): Int = shown.take(offset.coerceIn(0, shown.length)).count { it != ',' }
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(shown), mapping)
    }
}

@Composable
private fun TextBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, size: Int = 17, transform: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = singleLine, visualTransformation = transform,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        textStyle = TextStyle(color = Palette.Ink, fontSize = size.sp, textAlign = TextAlign.Start),
        cursorBrush = SolidColor(Palette.Ink),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = Palette.Muted, fontSize = size.sp)
                inner()
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(label, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp, start = 2.dp))
        content()
    }
}

@Composable
private fun Boxed(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Card).border(1.dp, Palette.Line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) { content() }
}

// ---------- home ----------

@Composable
private fun HomeScreen(
    data: LedgerData, cur: Cur?, sort: SortBy, query: String,
    onCur: (Cur?) -> Unit, onSort: (SortBy) -> Unit, onQuery: (String) -> Unit,
    onOpen: (String) -> Unit, onAdd: () -> Unit, onQuickAdd: (String) -> Unit, onMenu: () -> Unit,
    banner: ReleaseInfo?, onUpdate: () -> Unit, onLater: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, today: () -> LocalDate,
) {
    val ids = Ledger.order(data.people, data.entries, query, cur, sort)
    val byId = data.people.associateBy { it.id }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("دفتر", color = Palette.Ink, fontFamily = Display, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onMenu), contentAlignment = Alignment.Center) {
                        Text("\u2261", color = Palette.Ink, fontSize = 28.sp)
                    }
                }
            }
            if (banner != null) item { UpdateBanner(banner, onUpdate, onLater) }
            item { TotalsCard(data) }
            item {
                Spacer(Modifier.height(10.dp))
                BackupLine(lastBackupMs, backupRemind, data.entries.isNotEmpty(), today)
                Spacer(Modifier.height(14.dp))
                Segment(listOf("الكل", "$", "ل.ل"), when (cur) { null -> 0; Cur.USD -> 1; Cur.LBP -> 2 }, { onCur(when (it) { 1 -> Cur.USD; 2 -> Cur.LBP; else -> null }) })
                Spacer(Modifier.height(12.dp))
                Boxed { TextBox(query, onQuery, "بحث بالاسم أو المبلغ أو التاريخ", Modifier.fillMaxWidth(), size = 16) }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ترتيب", color = Palette.Muted, fontSize = 14.sp)
                    Chip("التاريخ", sort == SortBy.DATE) { onSort(SortBy.DATE) }
                    Chip("الرصيد", sort == SortBy.BALANCE) { onSort(SortBy.BALANCE) }
                    Chip("الاسم", sort == SortBy.NAME) { onSort(SortBy.NAME) }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (ids.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (data.people.isEmpty()) "الدفتر فاضي" else "ما في نتائج", color = Palette.Ink, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (data.people.isEmpty()) "اضغط «قيد جديد» لتسجل أول مبلغ." else "جرّب كلمة تانية أو غيّر فلتر العملة.",
                            color = Palette.Muted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            } else {
                item {
                    Paper {
                        Column {
                            ids.forEachIndexed { i, id ->
                                val p = byId[id] ?: return@forEachIndexed
                                if (i > 0) Hairline()
                                PersonRow(p, data.entries, cur, onClick = { onOpen(id) })
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val recentIds = Ledger.recentPeople(data.people, data.entries, 3)
            if (recentIds.isNotEmpty()) {
                Row(
                    Modifier.clip(RoundedCornerShape(24.dp)).background(Palette.Card).border(1.dp, Palette.Line, RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("إضافة سريعة:", color = Palette.Muted, fontSize = 12.sp)
                    recentIds.forEach { rid ->
                        val p = data.people.firstOrNull { it.id == rid } ?: return@forEach
                        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Palette.Chip).clickable { onQuickAdd(rid) }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(p.name, color = Palette.Ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            InkButton("+  قيد جديد", onAdd, Modifier.height(54.dp))
        }
    }
}

@Composable
private fun BackupLine(lastBackupMs: Long, remind: Boolean, hasEntries: Boolean, today: () -> LocalDate) {
    if (!remind) return
    val days = if (lastBackupMs <= 0L) -1 else ((today().toEpochDay() - Instant.ofEpochMilli(lastBackupMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).toInt()).coerceAtLeast(0)
    val stale = hasEntries && (days < 0 || days > 7)
    val text = if (days < 0) "ما في نسخة احتياطية بعد" else "آخر نسخة احتياطية: " + Ledger.backupAgeText(days)
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("☁", color = if (stale) Palette.Red else Palette.Muted, fontSize = 13.sp)
        Text(text, color = if (stale) Palette.Red else Palette.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun TotalsCard(data: LedgerData) {
    Paper {
        Column(Modifier.padding(16.dp)) {
            Cur.entries.forEachIndexed { i, c ->
                if (i > 0) { Spacer(Modifier.height(12.dp)); Hairline(); Spacer(Modifier.height(12.dp)) }
                val t = Ledger.totals(data.entries, c)
                Text(c.label + " (" + c.symbol + ")", color = Palette.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    TotalCell("لي", UiText.amount(t.owed, c), Palette.Green, Modifier.weight(1f))
                    TotalCell("عليّ", UiText.amount(t.owe, c), Palette.Red, Modifier.weight(1f))
                    TotalCell("الصافي", UiText.signed(t.net, c), UiText.color(t.net), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TotalCell(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Palette.Muted, fontSize = 12.sp)
        Text(value, color = color, fontFamily = Display, fontSize = if (value.length <= 9) 19.sp else if (value.length <= 11) 15.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PersonRow(p: Person, entries: List<Entry>, cur: Cur?, onClick: () -> Unit) {
    val mine = entries.filter { it.p == p.id }
    val shown = Cur.entries.filter { c -> (cur == null || cur == c) && mine.any { it.c == c } }
    val last = mine.filter { cur == null || it.c == cur }.maxOfOrNull { it.d }
    val settled = mine.isNotEmpty() && Cur.entries.all { Ledger.balance(entries, p.id, it) == 0L }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(Palette.Chip), contentAlignment = Alignment.Center) {
            Text(p.name.trim().take(1), color = Palette.Ink, fontFamily = Display, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, color = if (settled) Palette.Muted else Palette.Ink, fontFamily = Display, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (settled) "خالص الحساب" else if (last == null) "ما في قيود" else last + " \u00B7 " + UiText.count(mine.size, "قيد واحد", "قيود"), color = Palette.Muted, fontSize = 13.sp)
        }
        if (settled) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Palette.GreenSoft).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("مسدّد ✓", color = Palette.Green, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Column(horizontalAlignment = Alignment.End) {
                shown.forEach { c ->
                    val b = Ledger.balance(entries, p.id, c)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(UiText.side(b), color = Palette.Muted, fontSize = 11.sp)
                        if (b != 0L) Text(UiText.amount(Math.abs(b), c), color = UiText.color(b), fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ---------- person ----------

@Composable
private fun PersonScreen(
    data: LedgerData, personId: String, onBack: () -> Unit, onAdd: (Int) -> Unit, onSettle: () -> Unit, onEdit: (String) -> Unit,
    onChange: (LedgerData) -> Unit, newId: () -> String, today: () -> LocalDate, onShare: (String) -> Unit,
    onWhatsApp: () -> Unit, onStatementPdf: () -> Unit,
) {
    val person = data.people.firstOrNull { it.id == personId }
    if (person == null) { onBack(); return }
    var filter by remember { mutableStateOf<Cur?>(null) }
    var undoEntry by remember { mutableStateOf<Entry?>(null) }
    var deletePerson by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf<Cur?>(null) }
    var choosingClose by remember { mutableStateOf(false) }
    var choosingStatement by remember { mutableStateOf(false) }
    val mine = data.entries.filter { it.p == personId }
    val has = Cur.entries.filter { c -> mine.any { it.c == c } }
    val list = mine.filter { filter == null || it.c == filter }.sortedWith(compareBy<Entry>({ it.d }, { it.id }).reversed())

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("\u2192  رجوع", color = Palette.Ink, fontSize = 16.sp, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 44.dp).clickable(onClick = onBack).padding(vertical = 10.dp, horizontal = 4.dp))
            Text("تعديل الاسم", color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.clickable { renaming = true }.padding(10.dp))
            Text("حذف", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.clickable { deletePerson = true }.padding(10.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)) {
            Text(person.name, color = Palette.Ink, fontFamily = Display, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            if (mine.isNotEmpty() && Cur.entries.all { Ledger.balance(data.entries, personId, it) == 0L }) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Palette.GreenSoft).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("مسدّد ✓", color = Palette.Green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (has.isEmpty()) {
            Paper { Text("ما في قيود لهالشخص بعد.", color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(16.dp)) }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                has.forEach { c ->
                    val b = Ledger.balance(data.entries, personId, c)
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (b > 0) Palette.GreenSoft else if (b < 0) Palette.RedSoft else Palette.Chip).padding(14.dp)) {
                        Column {
                            Text(c.label + " (" + c.symbol + ")", color = Palette.Muted, fontSize = 12.sp)
                            val shown = if (b == 0L) "0" else UiText.amount(Math.abs(b), c)
                            Text(shown, color = UiText.color(b), fontFamily = Display, fontSize = if (shown.length <= 8) 24.sp else if (shown.length <= 10) 20.sp else if (shown.length <= 13) 16.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text(UiText.sideLong(b), color = UiText.color(b), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton("لي عنده +", { onAdd(1) }, Modifier.weight(1f))
            InkButton("له عندي +", { onAdd(-1) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InkButton("تسديد", onSettle, Modifier.weight(1f), filled = false)
            InkButton("تذكير واتساب", onWhatsApp, Modifier.weight(1f), filled = false)
            InkButton("كشف حساب", { choosingStatement = true }, Modifier.weight(1f), filled = false)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton("إغلاق الحساب", { if (has.size > 1) choosingClose = true else if (has.size == 1) closing = has[0] }, Modifier.weight(1f), filled = false)
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("العمليات", color = Palette.Ink, fontFamily = Display, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (has.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("الكل", filter == null) { filter = null }
                    Chip("$", filter == Cur.USD) { filter = Cur.USD }
                    Chip("ل.ل", filter == Cur.LBP) { filter = Cur.LBP }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (list.isNotEmpty()) {
            Paper {
                Column {
                    list.forEachIndexed { i, e ->
                        if (i > 0) Hairline()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(UiText.amount(e.a, e.c), color = if (e.s > 0) Palette.Green else Palette.Red, fontFamily = Display, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text((if (e.s > 0) "لي عنده" else "له عندي") + " \u00B7 " + e.d, color = Palette.Muted, fontSize = 13.sp)
                                if (e.due.isNotEmpty()) Text("الاستحقاق: " + e.due, color = if (e.due < today().toString()) Palette.Red else Palette.Muted, fontSize = 13.sp)
                                if (e.n.isNotEmpty()) Text(e.n, color = Palette.Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                            Text("تعديل", color = Palette.Ink, fontSize = 14.sp, modifier = Modifier.clickable { onEdit(e.id) }.padding(10.dp))
                            Text("حذف", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.clickable {
                                onChange(data.copy(entries = data.entries.filterNot { it.id == e.id }))
                                undoEntry = e
                            }.padding(10.dp))
                        }
                    }
                }
            }
        }
    }

    undoEntry?.let { e ->
        androidx.compose.runtime.LaunchedEffect(e) {
            kotlinx.coroutines.delay(6000)
            undoEntry = null
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(18.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.Ink).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("تم حذف القيد", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text("تراجع", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                    onChange(data.copy(entries = data.entries + e))
                    undoEntry = null
                }.padding(6.dp))
                Text("✕", color = Color(0xFFB9B2A6), fontSize = 15.sp, modifier = Modifier.clickable { undoEntry = null }.padding(6.dp))
            }
        }
    }
    }
    if (choosingStatement) {
        AlertDialog(
            onDismissRequest = { choosingStatement = false },
            title = { Text("كشف حساب " + person.name) },
            text = { Text("الكشف برصيد متحرك بعد كل قيد.") },
            confirmButton = { TextButton(onClick = { choosingStatement = false; onStatementPdf() }) { Text("ملف PDF") } },
            dismissButton = { TextButton(onClick = { choosingStatement = false; onShare(Ledger.statement(person, data.entries, today().toString())) }) { Text("نص للمشاركة") } },
        )
    }
    if (deletePerson) {
        AlertDialog(
            onDismissRequest = { deletePerson = false },
            title = { Text("حذف " + person.name + "؟") },
            text = { Text("رح تنحذف كل قيوده (" + UiText.count(mine.size, "قيد واحد", "قيود") + "). ما بتقدر ترجّعها إلا من نسخة احتياطية.") },
            confirmButton = {
                TextButton(onClick = {
                    onChange(LedgerData(data.people.filterNot { it.id == personId }, data.entries.filterNot { it.p == personId }))
                    deletePerson = false
                    onBack()
                }) { Text("حذف", color = Palette.Red) }
            },
            dismissButton = { TextButton(onClick = { deletePerson = false }) { Text("إلغاء") } },
        )
    }
    if (renaming) {
        var text by remember { mutableStateOf(person.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("تعديل الاسم") },
            text = { Boxed { TextBox(text, { text = it.take(60) }, "الاسم", Modifier.fillMaxWidth()) } },
            confirmButton = {
                TextButton(onClick = {
                    val t = text.trim()
                    val clash = data.people.any { it.id != personId && it.name.trim().equals(t, ignoreCase = true) }
                    if (t.isNotEmpty() && !clash) {
                        onChange(data.copy(people = data.people.map { if (it.id == personId) it.copy(name = t) else it }))
                        renaming = false
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("إلغاء") } },
        )
    }
    if (choosingClose) {
        AlertDialog(
            onDismissRequest = { choosingClose = false },
            title = { Text("إغلاق حساب أي عملة؟") },
            text = { Text("الإغلاق بيتم لكل عملة لحالها.") },
            confirmButton = { TextButton(onClick = { choosingClose = false; closing = Cur.USD }) { Text("الدولار ($)") } },
            dismissButton = { TextButton(onClick = { choosingClose = false; closing = Cur.LBP }) { Text("الليرة (ل.ل)") } },
        )
    }
    closing?.let { c ->
        val b = Ledger.balance(data.entries, personId, c)
        AlertDialog(
            onDismissRequest = { closing = null },
            title = { Text("إغلاق حساب " + c.label) },
            text = {
                Text(
                    if (b == 0L) "الرصيد صفر. رح تنحذف كل قيود " + c.label + " لهالشخص."
                    else "كل قيود " + c.label + " رح تتجمع بقيد واحد برصيد " + UiText.amount(Math.abs(b), c) + " (" + UiText.sideLong(b) + ").",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onChange(data.copy(entries = Ledger.closeBalance(data.entries, personId, c, today().toString(), newId())))
                    closing = null
                }) { Text("إغلاق", color = Palette.Red) }
            },
            dismissButton = { TextButton(onClick = { closing = null }) { Text("إلغاء") } },
        )
    }
}

// ---------- editor ----------

@Composable
private fun EditorScreen(
    data: LedgerData, personId: String?, entryId: String?, presetDir: Int, presetCur: Cur?,
    settle: Boolean, lastCur: Cur?, onLastCur: (Cur) -> Unit,
    today: () -> LocalDate, newId: () -> String, onBack: () -> Unit, onSave: (LedgerData, String) -> Unit,
) {
    val existing = data.entries.firstOrNull { it.id == entryId }
    val fixedPerson = data.people.firstOrNull { it.id == personId }
    // A quick settle prefills from the person's biggest open balance: the opposite direction and the full amount.
    val settleInit = if (settle && existing == null) fixedPerson?.let { p ->
        Cur.entries.map { it to Ledger.balance(data.entries, p.id, it) }.filter { it.second != 0L }.maxByOrNull { Math.abs(it.second) }
    } else null
    var name by remember { mutableStateOf(fixedPerson?.name ?: "") }
    var amount by remember { mutableStateOf(existing?.let { Ledger.formatAmount(it.a, it.c).replace(",", "") } ?: settleInit?.let { Ledger.formatAmount(Math.abs(it.second), it.first).replace(",", "") } ?: "") }
    var cur by remember { mutableStateOf(existing?.c ?: settleInit?.first ?: presetCur ?: lastCur ?: Cur.USD) }
    var dir by remember { mutableStateOf(existing?.s ?: settleInit?.let { if (it.second > 0) -1 else 1 } ?: if (presetDir != 0) presetDir else 1) }
    var date by remember { mutableStateOf(existing?.let { LocalDate.parse(it.d) } ?: today()) }
    var due by remember { mutableStateOf<LocalDate?>(existing?.takeIf { it.due.isNotEmpty() }?.let { LocalDate.parse(it.due) }) }
    var note by remember { mutableStateOf(existing?.n ?: "") }
    var error by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var pickingDue by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(settle && existing == null) }
    val amountFocus = remember { androidx.compose.ui.focus.FocusRequester() }

    fun applySettle(pid: String) {
        val best = Cur.entries.map { it to Ledger.balance(data.entries, pid, it) }.filter { it.second != 0L }.maxByOrNull { Math.abs(it.second) } ?: return
        cur = best.first
        dir = if (best.second > 0) -1 else 1
        amount = Ledger.formatAmount(Math.abs(best.second), best.first).replace(",", "")
    }

    fun save() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) { error = "اكتب اسم الشخص"; return }
        val minor = Ledger.parseAmount(amount, cur)
        if (minor == null) { error = if (cur == Cur.LBP) "اكتب مبلغ صحيح بالليرة (أرقام بدون فواصل عشرية)" else "اكتب مبلغ صحيح (حتى خانتين بعد الفاصلة)"; return }
        if (dir == 0) { error = "اختر: لي عنده أو له عندي"; return }
        val iso = date.toString()
        if (!Ledger.validDate(iso)) { error = "التاريخ مش صحيح"; return }
        var people = data.people
        val pid: String
        if (fixedPerson != null) {
            pid = fixedPerson.id
        } else {
            val found = people.firstOrNull { it.name.trim().equals(trimmed, ignoreCase = true) }
            if (found != null) pid = found.id else { pid = newId(); people = people + Person(pid, trimmed.take(60)) }
        }
        val entry = Entry(existing?.id ?: newId(), pid, cur, minor, dir, iso, note.trim().take(200), due?.toString() ?: "")
        val entries = if (existing != null) data.entries.map { if (it.id == existing.id) entry else it } else data.entries + entry
        if (existing == null) onLastCur(cur)
        onSave(LedgerData(people, entries), pid)
    }

    if (existing == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { amountFocus.requestFocus() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TopBar(if (existing != null) "تعديل القيد" else "قيد معاملة جديدة", onBack) }
            if (existing == null) {
                Text(
                    if (settling) "قيد عادي" else "تسديد سريع ⚡",
                    color = if (settling) Palette.Ink else Palette.Green, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { settling = !settling }.padding(8.dp),
                )
            }
        }
        if (settling) {
            Text("التسديد بيعبّي الاتجاه والمبلغ من رصيد الشخص، وبتقدر تعدّلهم.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
        }
        Labeled("طبيعة المعاملة المالية") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DirOption("لي عنده ↗", "مستحق لك بذمته", dir == 1, Palette.Green, Palette.GreenSoft, Modifier.weight(1f)) { dir = 1 }
                DirOption("له عندي ↙", "مستحق عليك له", dir == -1, Palette.Red, Palette.RedSoft, Modifier.weight(1f)) { dir = -1 }
            }
        }
        Labeled("المبلغ المطلوب قيده") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Boxed { TextBox(amount, { amount = Ledger.cleanTyping(it, cur) }, "0", Modifier.fillMaxWidth().focusRequester(amountFocus), keyboard = KeyboardType.Decimal, size = 22, transform = ThousandsTransform) } }
                Segment(listOf("$", "ل.ل"), if (cur == Cur.USD) 0 else 1, { cur = if (it == 0) Cur.USD else Cur.LBP; amount = Ledger.cleanTyping(amount, cur) }, Modifier.width(130.dp))
            }
        }
        Labeled("الطرف المقابل (الاسم أو الحساب)") {
            if (fixedPerson != null) {
                Boxed { Text(fixedPerson.name, color = Palette.Ink, fontFamily = Display, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            } else {
                Boxed { TextBox(name, { name = it.take(60) }, "اكتب اسم الشخص أو الجهة...", Modifier.fillMaxWidth()) }
                val recent = Ledger.recentPeople(data.people, data.entries, 4)
                if (recent.isNotEmpty() && existing == null) {
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { rid ->
                            val p = data.people.firstOrNull { it.id == rid } ?: return@forEach
                            Chip(p.name, name.trim().equals(p.name, ignoreCase = true)) {
                                name = p.name
                                if (settling) applySettle(rid)
                            }
                        }
                    }
                }
                val q = name.trim().lowercase()
                val sugg = if (q.isEmpty()) emptyList() else data.people.filter { it.name.lowercase().contains(q) && !it.name.trim().equals(name.trim(), ignoreCase = true) && it.id !in recent }.take(3)
                if (sugg.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sugg.forEach { s -> Chip(s.name, false) { name = s.name } }
                    }
                }
            }
        }
        Labeled("التاريخ") {
            Boxed { Text(date.toString(), color = Palette.Ink, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable { picking = true }.padding(vertical = 14.dp)) }
        }
        Labeled("تاريخ الاستحقاق (اختياري)") {
            Boxed {
                Row(Modifier.fillMaxWidth().clickable { pickingDue = true }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(due?.toString() ?: "اختر تاريخ الاستحقاق...", color = if (due != null) Palette.Ink else Palette.Muted, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (due != null) Text("مسح", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.clickable { due = null }.padding(6.dp))
                }
            }
        }
        Labeled("البيان (اختياري)") {
            Boxed { TextBox(note, { note = it.take(200) }, "أدخل تفاصيل إضافية...", Modifier.fillMaxWidth().padding(vertical = 14.dp), singleLine = false) }
        }
        if (error.isNotEmpty()) Text(error, color = Palette.Red, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp))
        InkButton("حفظ القيد", { save() }, Modifier.fillMaxWidth())
    }

    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2100)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    picking = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
    if (pickingDue) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (due ?: today()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 2000..2100)
        DatePickerDialog(
            onDismissRequest = { pickingDue = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { due = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickingDue = false
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { pickingDue = false }) { Text("إلغاء") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun DirOption(title: String, sub: String, on: Boolean, color: Color, soft: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (on) soft else Palette.Card).border(if (on) 2.dp else 1.dp, if (on) color else Palette.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, color = if (on) color else Palette.Ink, fontFamily = Display, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(sub, color = Palette.Muted, fontSize = 13.sp)
    }
}

// ---------- menu, reports, updates ----------

@Composable
private fun MenuRow(title: String, sub: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Ink, fontSize = 17.sp)
            if (sub != null) Text(sub, color = Palette.Muted, fontSize = 13.sp)
        }
        Text("\u2190", color = Palette.Muted, fontSize = 18.sp)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, color = Palette.Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
private fun ToggleRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Ink, fontSize = 17.sp)
            if (sub != null) Text(sub, color = Palette.Muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Green, checkedThumbColor = Color.White))
    }
}

@Composable
private fun MenuScreen(
    data: LedgerData, version: String, hasUpdate: Boolean, onBack: () -> Unit,
    onReports: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit, onExport: () -> Unit, onUpdates: () -> Unit,
    lastBackupMs: Long, backupRemind: Boolean, onBackupRemind: (Boolean) -> Unit,
    lockOn: Boolean, bioOn: Boolean, bioAvailable: Boolean,
    onSetLock: (String) -> Unit, onClearLock: (String) -> Boolean, onBioOn: (Boolean) -> Unit,
    onStatementPdf: (String) -> Unit, today: () -> LocalDate,
) {
    var settingUp by remember { mutableStateOf(false) }
    var disabling by remember { mutableStateOf(false) }
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var choosingPdf by remember { mutableStateOf(false) }
    val backupDays = if (lastBackupMs <= 0L) -1 else ((today().toEpochDay() - Instant.ofEpochMilli(lastBackupMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).toInt()).coerceAtLeast(0)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar("الإعدادات", onBack)
        SectionHeader("الأمان")
        Paper {
            Column {
                ToggleRow("قفل التطبيق", "رمز PIN أو بصمة الإصبع", lockOn) { want ->
                    pin1 = ""; pin2 = ""; pinError = ""
                    if (want) settingUp = true else disabling = true
                }
                if (lockOn && bioAvailable) {
                    Hairline()
                    ToggleRow("بصمة الإصبع", "فتح التطبيق بالبصمة بدل الرمز", bioOn, onBioOn)
                }
            }
        }
        SectionHeader("النسخ الاحتياطي")
        Paper {
            Column {
                MenuRow("حفظ نسخة احتياطية", if (backupDays < 0) "ما في نسخة بعد" else "آخر نسخة: " + Ledger.backupAgeText(backupDays), onBackup); Hairline()
                ToggleRow("تذكير بالنسخ", "سطر على الصفحة الرئيسية بحال طالت المدة", backupRemind, onBackupRemind); Hairline()
                MenuRow("استرجاع نسخة", "استرجاع البيانات من ملف سابق", onRestore)
            }
        }
        SectionHeader("التقارير")
        Paper {
            Column {
                MenuRow("كشوفات الحسابات", "الإجماليات وأكبر الأرصدة", onReports); Hairline()
                MenuRow("تصدير كشف حساب PDF", "كشف برصيد متحرك لكل شخص", { choosingPdf = true }); Hairline()
                MenuRow("تصدير القيود (CSV)", "ملف جدول لكل القيود", onExport)
            }
        }
        SectionHeader("التطبيق")
        Paper {
            Column {
                MenuRow("تحديث التطبيق", if (hasUpdate) "في نسخة جديدة" else "الإصدار $version", onUpdates)
            }
        }
        Text(
            "بياناتك محفوظة على تلفونك بس. " + UiText.count(data.people.size, "شخص واحد", "أشخاص") + " و" + UiText.count(data.entries.size, "قيد واحد", "قيود") + ".",
            color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp),
        )
    }

    if (settingUp) {
        AlertDialog(
            onDismissRequest = { settingUp = false },
            title = { Text("قفل التطبيق") },
            text = {
                Column {
                    Text("اختار رمز PIN من 4 لـ 8 أرقام. إذا نسيته، ما في طريقة ترجّع البيانات غير بمسح التطبيق.", color = Palette.Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    Boxed { TextBox(pin1, { pin1 = it.filter { ch -> ch in '0'..'9' }.take(8) }, "الرمز", Modifier.fillMaxWidth(), keyboard = KeyboardType.NumberPassword, transform = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                    Spacer(Modifier.height(10.dp))
                    Boxed { TextBox(pin2, { pin2 = it.filter { ch -> ch in '0'..'9' }.take(8) }, "تأكيد الرمز", Modifier.fillMaxWidth(), keyboard = KeyboardType.NumberPassword, transform = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                    if (pinError.isNotEmpty()) Text(pinError, color = Palette.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        !LockLogic.validPin(pin1) -> pinError = "الرمز لازم يكون من 4 لـ 8 أرقام"
                        pin1 != pin2 -> pinError = "الرمزين مش متطابقين"
                        else -> { onSetLock(pin1); settingUp = false }
                    }
                }) { Text("تفعيل") }
            },
            dismissButton = { TextButton(onClick = { settingUp = false }) { Text("إلغاء") } },
        )
    }
    if (disabling) {
        AlertDialog(
            onDismissRequest = { disabling = false },
            title = { Text("إيقاف قفل التطبيق") },
            text = {
                Column {
                    Boxed { TextBox(pin1, { pin1 = it.filter { ch -> ch in '0'..'9' }.take(8) }, "الرمز الحالي", Modifier.fillMaxWidth(), keyboard = KeyboardType.NumberPassword, transform = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                    if (pinError.isNotEmpty()) Text(pinError, color = Palette.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onClearLock(pin1)) disabling = false else pinError = "الرمز غلط"
                }) { Text("إيقاف") }
            },
            dismissButton = { TextButton(onClick = { disabling = false }) { Text("إلغاء") } },
        )
    }
    if (choosingPdf) {
        val withEntries = data.people.filter { p -> data.entries.any { it.p == p.id } }
        AlertDialog(
            onDismissRequest = { choosingPdf = false },
            title = { Text("كشف حساب PDF لمين؟") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (withEntries.isEmpty()) Text("ما في أشخاص عندهم قيود بعد.", color = Palette.Muted, fontSize = 15.sp)
                    withEntries.forEach { p ->
                        Text(p.name, color = Palette.Ink, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable { choosingPdf = false; onStatementPdf(p.id) }.padding(vertical = 10.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingPdf = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun ReportsScreen(data: LedgerData, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val names = data.people.associate { it.id to it.name }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar("التقارير", onBack)
        Cur.entries.forEach { c ->
            val t = Ledger.totals(data.entries, c)
            val owedList = data.people.map { it to Ledger.balance(data.entries, it.id, c) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(5)
            val oweList = data.people.map { it to Ledger.balance(data.entries, it.id, c) }.filter { it.second < 0 }.sortedBy { it.second }.take(5)
            Text(c.label + " (" + c.symbol + ")", color = Palette.Ink, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
            Paper {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        TotalCell("لي", UiText.amount(t.owed, c), Palette.Green, Modifier.weight(1f))
                        TotalCell("عليّ", UiText.amount(t.owe, c), Palette.Red, Modifier.weight(1f))
                        TotalCell("الصافي", UiText.signed(t.net, c), UiText.color(t.net), Modifier.weight(1f))
                    }
                    if (owedList.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Text("أكثر ناس لي عندهم", color = Palette.Muted, fontSize = 13.sp); RankList(owedList, c, onOpen) }
                    if (oweList.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Text("أكثر ناس لهم عندي", color = Palette.Muted, fontSize = 13.sp); RankList(oweList, c, onOpen) }
                    if (owedList.isEmpty() && oweList.isEmpty()) { Spacer(Modifier.height(10.dp)); Text("ما في أرصدة مفتوحة.", color = Palette.Muted, fontSize = 14.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Text(UiText.count(names.size, "شخص واحد", "أشخاص") + " و" + UiText.count(data.entries.size, "قيد واحد", "قيود") + " بالدفتر.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun RankList(rows: List<Pair<Person, Long>>, c: Cur, onOpen: (String) -> Unit) {
    rows.forEach { (p, b) ->
        Row(Modifier.fillMaxWidth().clickable { onOpen(p.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, color = Palette.Ink, fontFamily = Display, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(UiText.amount(Math.abs(b), c), color = UiText.color(b), fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun UpdateBanner(info: ReleaseInfo, onUpdate: () -> Unit, onLater: () -> Unit) {
    val line = UpdateLogic.notesLines(info.notes).firstOrNull()
    Column(Modifier.padding(bottom = 12.dp)) {
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(UpdateStrings.available(info.version), color = Palette.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (line != null) Text(line, color = Palette.Muted, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkButton(UpdateStrings.update, onUpdate)
                    Text(UpdateStrings.later, color = Palette.Ink, fontSize = 16.sp, modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onLater).padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun UpdatesScreen(
    state: UpdateUiState, auto: Boolean, currentVersion: String, onAuto: (Boolean) -> Unit,
    onCheck: () -> Unit, onInstall: () -> Unit, onCancel: () -> Unit, onBack: () -> Unit,
) {
    val info = state.info
    val showCard = info != null && (state.phase == UpdatePhase.AVAILABLE || state.phase == UpdatePhase.DOWNLOADING ||
        state.phase == UpdatePhase.NEEDS_PERMISSION || state.phase == UpdatePhase.ERROR)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        TopBar(UpdateStrings.title, onBack)
        if (showCard && info != null) {
            Paper {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(UpdateStrings.versionTitle(info.version), color = Palette.Ink, fontFamily = Display, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(UpdateStrings.updateAvailable, color = Palette.Green, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    UpdateLogic.notesLines(info.notes).forEach { line ->
                        Text("\u2022  $line", color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    if (state.phase == UpdatePhase.DOWNLOADING) {
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Chip)) {
                            Box(Modifier.fillMaxWidth(UpdateLogic.fraction(state.done, state.total)).height(6.dp).background(Palette.Ink))
                        }
                        Text(UpdateStrings.downloading(state.done, state.total), color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
                        Text(UpdateStrings.cancel, color = Palette.Ink, fontSize = 16.sp, modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onCancel).padding(top = 10.dp, bottom = 4.dp))
                    } else {
                        if (state.phase == UpdatePhase.NEEDS_PERMISSION) {
                            Text(UpdateStrings.allowNote, color = Palette.Ink, fontSize = 15.sp, modifier = Modifier.padding(bottom = 12.dp))
                        }
                        InkButton(UpdateStrings.install, onInstall, Modifier.fillMaxWidth())
                    }
                }
            }
            Text(UpdateStrings.confirmNote, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp, bottom = 8.dp))
            Spacer(Modifier.height(12.dp))
        }
        Paper {
            Column {
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(UpdateStrings.currentVersion, color = Palette.Ink, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Text(currentVersion, color = Palette.Muted, fontSize = 16.sp)
                }
                Hairline()
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(UpdateStrings.auto, color = Palette.Ink, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = auto, onCheckedChange = onAuto,
                        colors = SwitchDefaults.colors(checkedTrackColor = Palette.Green, checkedThumbColor = Color.White),
                    )
                }
                Hairline()
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).clickable(onClick = onCheck).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(UpdateStrings.checkNow, color = Palette.Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        if (state.phase == UpdatePhase.CHECKING) UpdateStrings.checking else UpdateLogic.lastCheckedText(state.lastCheckedMs, LocalDateTime.now()),
                        color = Palette.Muted, fontSize = 15.sp,
                    )
                }
            }
        }
        if (state.phase == UpdatePhase.UP_TO_DATE) {
            Text(UpdateStrings.upToDate, color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp, top = 12.dp, end = 6.dp))
        }
        if (state.phase == UpdatePhase.ERROR && state.message.isNotEmpty()) {
            Text(state.message, color = Palette.Red, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp, top = 12.dp, end = 6.dp))
        }
        Text(UpdateStrings.footer, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp))
    }
}

// ---------- app lock ----------

/** The PIN gate shown instead of the app when the lock is on. Pure UI: the activity owns the check. */
@Composable
fun LockScreen(onUnlock: (String) -> Boolean, onFingerprint: (() -> Unit)?) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = lightColorScheme(primary = Palette.Ink, onPrimary = Color.White, surface = Color.White, surfaceContainerHigh = Color.White)) {
            Box(Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.padding(36.dp).verticalScroll(rememberScrollState()).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("دفتر", color = Palette.Ink, fontFamily = Display, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                    Text("التطبيق مقفول", color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 26.dp))
                    Boxed { TextBox(pin, { pin = it.filter { ch -> ch in '0'..'9' }.take(8); wrong = false }, "رمز PIN", Modifier.fillMaxWidth(), keyboard = KeyboardType.NumberPassword, size = 20, transform = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                    if (wrong) Text("الرمز غلط", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(16.dp))
                    InkButton("فتح", { if (!onUnlock(pin)) { wrong = true; pin = "" } }, Modifier.fillMaxWidth())
                    if (onFingerprint != null) {
                        Text("فتح بالبصمة", color = Palette.Ink, fontSize = 15.sp, modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onFingerprint).padding(top = 12.dp, bottom = 6.dp, start = 16.dp, end = 16.dp))
                    }
                }
            }
        }
    }
}
