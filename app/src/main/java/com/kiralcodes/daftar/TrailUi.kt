package com.kiralcodes.daftar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of the money trail. Spent is the app's red, moved is the amber of the design, what is left is the app's green. */
private val Amber = Color(0xFFF2BD5B)
private val AmberText: Color get() = if (Theme.dark) Color(0xFFF2BD5B) else Color(0xFF6B4A00)
private val GreenSoft: Color get() = if (Theme.dark) Color(0xFF2B3926) else Color(0xFFD4E7C5)
private val RedSoft: Color get() = if (Theme.dark) Color(0xFF3A2420) else Color(0xFFF7D6CF)
private val AmberSoft: Color get() = if (Theme.dark) Color(0xFF3A3020) else Color(0xFFFCE3B0)

private fun cur(t: TrailIncome) = t.income.c

@Composable
private fun TrailLegend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color).border(1.5.dp, D.Edge, RoundedCornerShape(3.dp)))
        Label(text, D.OnSurface, 13.sp, FontWeight.SemiBold)
    }
}

/** One bar for one income: spent, moved and what is left, all out of the income's own amount. */
@Composable
private fun SplitBar(t: TrailIncome) {
    val total = t.income.a.coerceAtLeast(1L).toFloat()
    Row(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(10.dp)).background(D.Track).border(2.dp, D.Edge, RoundedCornerShape(10.dp))) {
        if (t.spentTotal > 0) Box(Modifier.weight(t.spentTotal / total).fillMaxHeight().background(D.RedFill))
        if (t.movedTotal > 0) Box(Modifier.weight(t.movedTotal / total).fillMaxHeight().background(Amber).drawBehind { drawLine(D.Edge, Offset(0f, 0f), Offset(0f, size.height), 3f); drawLine(D.Edge, Offset(size.width, 0f), Offset(size.width, size.height), 3f) })
        if (t.remaining > 0) Box(Modifier.weight(t.remaining / total).fillMaxHeight().background(D.GreenFill))
    }
}

/** The screen "مسار الدخل": every income with a bar of where it went. */
@Composable
internal fun TrailScreen(data: LedgerData, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val all = remember(data) { Trail.compute(data).reversed() } // oldest first, like the design
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("مسار الدخل", onBack)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (all.isEmpty()) {
                    Column(Modifier.fillMaxWidth().testTag("trail-empty").hard(D.Low).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Label("ما في دخل بعد", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                        Text2("سجّل دخلاً وبعدها بتشوف وين راح كل قرش منه.")
                    }
                }
                val both = all.any { it.income.c == Cur.USD } && all.any { it.income.c == Cur.LBP }
                listOf(Cur.USD, Cur.LBP).forEach { c ->
                    val rows = all.filter { it.income.c == c }
                    if (rows.isEmpty()) return@forEach
                    if (both) Label(if (c == Cur.USD) "الدولار" else "الليرة", D.OnVariant, 14.sp, FontWeight.Bold)
                    rows.forEach { t -> TrailCard(t, data) { onOpen(t.income.id) } }
                }
            }
        }
    }
}

@Composable
private fun Text2(text: String) {
    androidx.compose.material3.Text(text, color = D.OnVariant, fontFamily = Display, fontSize = 14.sp)
}

@Composable
private fun TrailCard(t: TrailIncome, data: LedgerData, onClick: () -> Unit) {
    val c = cur(t)
    Column(Modifier.fillMaxWidth().testTag("trail-" + t.income.id).hard(D.Low).clickable(onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label(incomeTitle(t.income, data), D.OnSurface, 19.sp, FontWeight.ExtraBold)
                Label(Plans.dmy(t.income.d), D.OnVariant, 14.sp, FontWeight.SemiBold)
            }
            Box(Modifier.hard(GreenSoft, shadow = 0.dp, radius = 10.dp).padding(horizontal = 12.dp, vertical = 6.dp)) {
                LtrText("+" + UiText.amount(t.income.a, c), D.Green, 18.sp, FontWeight.ExtraBold)
            }
        }
        SplitBar(t)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TrailLegend(D.RedFill, "مصاريف " + UiText.amount(t.spentTotal, c))
            TrailLegend(Amber, "تحويلات " + UiText.amount(t.movedTotal, c))
            TrailLegend(D.GreenFill, "متبقٍ " + UiText.amount(t.remaining, c))
            LtrText(t.remainingPercent.toString() + "%", D.Green, 16.sp, FontWeight.ExtraBold, Modifier.testTag("trail-pct-" + t.income.id))
        }
    }
}

/** The name of an income in the trail: its note, else its category, else its account. */
internal fun incomeTitle(t: Tx, data: LedgerData): String =
    t.n.ifBlank { if (t.cat.isNotEmpty()) Cats.name(t.cat, data.cats) else "دخل" }

@Composable
private fun TrailNode(dot: Color, last: Boolean, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.weight(1f)) { content() }
        Box(Modifier.width(26.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!last) Box(Modifier.padding(top = 30.dp).width(2.dp).fillMaxHeight().background(D.Edge))
            Box(Modifier.padding(top = 22.dp).size(16.dp).clip(CircleShape).background(dot).border(2.dp, D.Edge, CircleShape))
        }
    }
}

/** The screen "تفاصيل مسار الدخل": the income, then what was spent, what was moved and what is left. */
@Composable
internal fun TrailDetail(data: LedgerData, incomeId: String, onBack: () -> Unit, onOpenTx: (String) -> Unit) {
    val t = remember(data, incomeId) { Trail.compute(data).firstOrNull { it.income.id == incomeId } }
    var openSpent by remember { mutableStateOf(true) }
    var openMoved by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("تفاصيل مسار الدخل", onBack)
            if (t == null) {
                Column(Modifier.padding(16.dp)) { Text2("هذا الدخل ما عاد موجود.") }
                return@Column
            }
            val c = cur(t)
            val groups = t.spent.groupBy { Cats.name(it.tx.cat, data.cats) }.map { (name, parts) -> Triple(name, parts.sumOf { it.amount }, parts) }.sortedByDescending { it.second }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(end = 26.dp).testTag("trail-income").hard(Theme.Raised).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Label(incomeTitle(t.income, data), D.OnSurface, 18.sp, FontWeight.ExtraBold)
                        Label(Plans.dmy(t.income.d), D.OnVariant, 14.sp, FontWeight.SemiBold)
                    }
                    LtrText("+" + UiText.amount(t.income.a, c), D.Green, 26.sp, FontWeight.ExtraBold)
                }
                TrailNode(D.RedFill, last = false) {
                    Column(Modifier.fillMaxWidth().testTag("trail-spent").hard(Theme.Raised)) {
                        Row(Modifier.fillMaxWidth().clickable { openSpent = !openSpent }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(RedSoft).border(2.dp, D.Edge, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { CatIcon("bills", D.Red, 22.dp) }
                            Label("مصاريف", D.OnSurface, 18.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            LtrText(UiText.amount(t.spentTotal, c), D.Red, 18.sp, FontWeight.ExtraBold)
                            Box(Modifier.graphicsLayer(rotationZ = if (openSpent) 180f else 0f)) { ChevronIcon(down = true) }
                        }
                        if (openSpent) {
                            Rule()
                            Column(Modifier.background(D.Low)) {
                                groups.forEachIndexed { i, (name, sum, _) ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(D.RedFill))
                                        Label(name, D.OnSurface, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                        LtrText(UiText.amount(sum, c), D.Red, 15.sp, FontWeight.ExtraBold)
                                    }
                                    if (i < groups.lastIndex) Rule()
                                }
                                if (groups.isEmpty()) Box(Modifier.padding(16.dp)) { Text2("ما في مصاريف من هذا الدخل.") }
                            }
                        }
                    }
                }
                TrailNode(Amber, last = false) {
                    Column(Modifier.fillMaxWidth().testTag("trail-moved").hard(Theme.Raised)) {
                        Row(Modifier.fillMaxWidth().clickable { openMoved = !openMoved }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(AmberSoft).border(2.dp, D.Edge, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { CatIcon("transfer", AmberText, 22.dp) }
                            Label("تحويلات", D.OnSurface, 18.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                            LtrText(UiText.amount(t.movedTotal, c), AmberText, 18.sp, FontWeight.ExtraBold)
                            Box(Modifier.graphicsLayer(rotationZ = if (openMoved) 180f else 0f)) { ChevronIcon(down = true) }
                        }
                        if (openMoved) {
                            Rule()
                            Column(Modifier.background(D.Low)) {
                                t.moved.forEachIndexed { i, p ->
                                    Row(Modifier.fillMaxWidth().clickable { onOpenTx(p.tx.id) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Label(Trail.label(p.tx, data), D.OnSurface, 15.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                        LtrText(UiText.amount(p.amount, c), AmberText, 15.sp, FontWeight.ExtraBold)
                                    }
                                    if (i < t.moved.lastIndex) Rule()
                                }
                                if (t.moved.isEmpty()) Box(Modifier.padding(16.dp)) { Text2("ما في تحويلات من هذا الدخل.") }
                            }
                        }
                    }
                }
                TrailNode(D.GreenFill, last = true) {
                    Row(Modifier.fillMaxWidth().testTag("trail-left").hard(D.GreenFill).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Label("المتبقي", Color.White, 20.sp, FontWeight.ExtraBold)
                            Label("الرصيد الصافي المتاح", Color(0xFFE3EBDD), 13.sp)
                        }
                        LtrText(UiText.amount(t.remaining, c), Color.White, 28.sp, FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/** The sheet "ربط بدخل": automatic (oldest first) or one chosen income. [picked] is the income id, empty for automatic. */
@Composable
internal fun LinkSheet(data: LedgerData, choices: List<TrailIncome>, picked: String, onDone: (String) -> Unit, onClose: () -> Unit) {
    var sel by remember { mutableStateOf(if (choices.any { it.income.id == picked }) picked else "") }
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClick = onClose), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.testTag("link-sheet").fillMaxWidth().clickable(enabled = false) {}.hard(Theme.Raised, shadow = 0.dp, radius = 18.dp).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("ربط بدخل", D.OnSurface, 22.sp, FontWeight.ExtraBold, Modifier.weight(1f))
                IconBox(onClose, tag = "link-close") { Label("✕", D.OnSurface, 18.sp, FontWeight.Bold) }
            }
            LinkOption("link-auto", "تلقائي: الأقدم أولاً", "المصروف بينخصم من أقدم دخل فيه متبقٍ", sel.isEmpty(), true) { sel = "" }
            if (choices.isNotEmpty()) Label("أو اختر دخلاً محدداً:", D.OnVariant, 14.sp)
            Column(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                choices.sortedBy { it.income.d }.forEach { t ->
                    LinkOption("link-" + t.income.id, incomeTitle(t.income, data) + " – متبقٍ " + UiText.amount(t.remaining, t.income.c), "", sel == t.income.id, false) { sel = t.income.id }
                }
            }
            Box(Modifier.testTag("link-confirm").fillMaxWidth().height(52.dp).hard(D.Ink, shadow = 0.dp).clickable { onDone(sel) }, contentAlignment = Alignment.Center) {
                Label("تأكيد", Theme.OnAccent, 18.sp, FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun LinkOption(tag: String, title: String, sub: String, on: Boolean, auto: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.testTag(tag).fillMaxWidth().hard(if (on) GreenSoft else D.Low, shadow = 0.dp).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(D.Low).border(2.dp, D.Edge, CircleShape), contentAlignment = Alignment.Center) {
            if (on) Box(Modifier.size(12.dp).clip(CircleShape).background(D.Ink))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(title, D.OnSurface, if (auto) 17.sp else 16.sp, FontWeight.ExtraBold)
            if (sub.isNotEmpty()) Label(sub, D.OnVariant, 13.sp)
        }
    }
}
