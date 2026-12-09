@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- colours ----------

/** The 12 colours a category can be given (1.17.0). White icons sit on all of them, in light and in dark. */
internal val CatColors: List<Color> = listOf(
    Color(0xFFA0442E), Color(0xFFB5594C), Color(0xFF9A5A3A), Color(0xFF8B6508), Color(0xFFC08A2E), Color(0xFF4D6540),
    Color(0xFF3F5A34), Color(0xFF2F5D62), Color(0xFF3E5C7A), Color(0xFF3A3F73), Color(0xFF6B4E7A), Color(0xFF5A5148),
)

/** The colour index picked for a node, or null when the automatic colour applies. */
internal fun catTintOf(col: Int): Color? = CatColors.getOrNull(col)

/**
 * The colour of a category's round icon: the one the user picked, else (for a sub-category without its own icon choice) its group's colour,
 * else null, which means "the automatic colour of the icon".
 */
internal fun catTint(id: String, custom: List<Category>): Color? {
    val i = Cats.info(id, custom) ?: return null
    catTintOf(i.col)?.let { return it }
    if (i.parent.isNotEmpty()) {
        val ownIcon = !i.builtin && custom.firstOrNull { it.id == i.id }?.ic.orEmpty().isNotEmpty()
        if (!ownIcon) {
            val p = Cats.info(i.parent, custom) ?: return null
            return catTintOf(p.col) ?: catColor(p.icon)
        }
    }
    return null
}

// ---------- the icon library ----------

/**
 * The icons a category, account or goal can use. The first ones are the small hand-drawn set the app always had (kept, so old choices look the same);
 * the rest are single-path vector icons from the Material Design Icons set (Apache-2.0, see docs/ICONS-MDI-LICENSE.txt), read from `icons.tsv`.
 */
internal object IconLib {
    class Def(val key: String, val group: String, val label: String, val d: String?)

    val groups = listOf("طعام", "تسوّق", "بيت", "مواصلات", "سفر", "صحة", "رياضة", "ترفيه", "تعليم", "مال", "حيوانات", "متفرقات")

    private val groupColors: Map<String, Color> = mapOf(
        "طعام" to Color(0xFFA0442E), "تسوّق" to Color(0xFF8B6508), "بيت" to Color(0xFF4D6540), "مواصلات" to Color(0xFF6B4E7A),
        "سفر" to Color(0xFF2F5D62), "صحة" to Color(0xFF9A3F3F), "رياضة" to Color(0xFF3F5A34), "ترفيه" to Color(0xFF9A5A3A),
        "تعليم" to Color(0xFF3E5C7A), "مال" to Color(0xFF4D6540), "حيوانات" to Color(0xFF6E4B34), "متفرقات" to Color(0xFF5A5148),
    )

    private fun legacy(key: String, group: String, label: String) = Def(key, group, label, null)

    /** The hand-drawn icons, with the Arabic names the old picker used. */
    private val drawn: List<Def> = listOf(
        legacy("food", "طعام", "أكل"), legacy("coffee", "طعام", "قهوة"), legacy("shop", "تسوّق", "تسوق"), legacy("gift", "تسوّق", "هدية"),
        legacy("home", "بيت", "بيت"), legacy("tool", "بيت", "صيانة"), legacy("net", "بيت", "انترنت"), legacy("car", "مواصلات", "سيارة"),
        legacy("transport", "مواصلات", "مواصلات"), legacy("plane", "سفر", "سفر"), legacy("health", "صحة", "صحة"), legacy("heart", "صحة", "قلب"),
        legacy("gym", "رياضة", "رياضة"), legacy("game", "ترفيه", "ألعاب"), legacy("fun", "ترفيه", "ترفيه"), legacy("edu", "تعليم", "تعليم"),
        legacy("money", "مال", "ادخار"), legacy("wallet", "مال", "محفظة"), legacy("fees", "مال", "بنك"), legacy("bills", "مال", "فواتير"),
        legacy("chart", "مال", "إحصاء"), legacy("paw", "حيوانات", "حيوان"), legacy("phone", "متفرقات", "موبايل"), legacy("laptop", "متفرقات", "كمبيوتر"),
        legacy("baby", "متفرقات", "أطفال"), legacy("star", "متفرقات", "نجمة"), legacy("flag", "متفرقات", "هدف"), legacy("other", "متفرقات", "أخرى"),
    )

    /** Parses the lines of icons.tsv: key, group, Arabic name and the SVG path, tab separated. Bad lines are skipped. */
    fun parse(text: String): List<Def> = text.lineSequence().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size >= 4 && p[0].isNotBlank() && p[3].isNotBlank()) Def(p[0], p[1], p[2], p[3]) else null
    }.toList()

    private fun loadVectors(): List<Def> = try {
        IconLib::class.java.classLoader?.getResourceAsStream("icons.tsv")?.bufferedReader(Charsets.UTF_8)?.use { parse(it.readText()) } ?: emptyList()
    } catch (e: Exception) { emptyList() }

    val all: List<Def> by lazy { drawn + loadVectors().filter { v -> drawn.none { it.key == v.key } } }
    private val byKey: Map<String, Def> by lazy { all.associateBy { it.key } }
    private val paths = HashMap<String, Path?>()

    fun groupColor(key: String): Color? = byKey[key]?.group?.let { groupColors[it] }

    /** The vector icon as a path in a 24 by 24 box, or null for a drawn one or an unknown key. */
    fun path(key: String): Path? {
        val d = byKey[key]?.d ?: return null
        return synchronized(paths) { paths.getOrPut(key) { try { PathParser().parsePathString(d).toPath() } catch (e: Exception) { null } } }
    }

    fun search(query: String, group: String): List<Def> {
        val q = query.trim().lowercase()
        return all.filter { (group.isEmpty() || it.group == group) && (q.isEmpty() || it.label.contains(q) || it.key.contains(q)) }
    }
}

// ---------- the categories manager ----------

@Composable
private fun NatTag(nat: String) {
    val t = when (nat) { "n" -> "ضروري"; "w" -> "اختياري"; "l" -> "ترف"; else -> return }
    Box(Modifier.hard(D.Container, shadow = 0.dp, radius = 8.dp, thick = 1.dp).padding(horizontal = 6.dp, vertical = 1.dp)) { Label(t, D.OnVariant, 11.sp, FontWeight.Bold) }
}

/** Main categories with their sub-categories (1.17.0): tap one to open it, the pencil edits it. */
@Composable
internal fun CategoriesScreen(
    data: LedgerData, startIncome: Boolean = false, startOpen: String = "",
    onBack: () -> Unit, onEdit: (String) -> Unit, onAdd: (parent: String, income: Boolean) -> Unit,
) {
    var income by remember { mutableStateOf(startIncome) }
    var open by remember { mutableStateOf(if (startOpen.isEmpty()) emptySet() else setOf(startOpen)) }
    val tree = Cats.tree(if (income) TxKind.INCOME else TxKind.EXPENSE, data.cats)
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("الفئات", onBack) { IconBox({ onAdd("", income) }, tag = "cat-add") { PlusGlyph(D.OnSurface, 24.dp) } }
        Segment(listOf("مصروف", "دخل"), if (income) 1 else 0, { income = it == 1 }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 19.dp, top = 12.dp, bottom = 4.dp).testTag("cat-tabs"))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(tree, key = { it.top.id }) { t ->
                val isOpen = t.top.id in open
                Column(Modifier.fillMaxWidth().testTag("cat-" + t.top.id).hard(D.Low)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { open = if (isOpen) open - t.top.id else open + t.top.id }.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RoundIcon(t.top.icon, 44.dp, catTint(t.top.id, data.cats))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Label(t.top.name, if (t.top.hide) D.OnVariant else D.OnSurface, 18.sp, FontWeight.ExtraBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Label(if (t.subs.isEmpty()) "بدون فرعية" else t.subs.size.toString() + " فرعية", D.OnVariant, 13.sp)
                                NatTag(t.top.nat)
                                if (t.top.hide) Label("مخفية", D.Red, 12.sp, FontWeight.Bold)
                            }
                        }
                        IconBox({ onEdit(t.top.id) }, tag = "cat-edit-" + t.top.id) { PencilIcon() }
                        ChevronIcon(down = isOpen)
                        Spacer(Modifier.size(4.dp))
                    }
                    if (isOpen) {
                        Rule()
                        Column(Modifier.fillMaxWidth().background(D.Container).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            t.subs.forEach { s ->
                                Row(
                                    Modifier.fillMaxWidth().testTag("sub-" + s.id).hard(D.Low, shadow = 0.dp, radius = 10.dp, thick = 1.5.dp).clickable { onEdit(s.id) }.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RoundIcon(s.icon, 32.dp, catTint(s.id, data.cats))
                                    Label(s.name, if (s.hide) D.OnVariant else D.OnSurface, 16.sp, FontWeight.SemiBold, Modifier.weight(1f))
                                    NatTag(s.nat)
                                    if (s.hide) Label("مخفية", D.Red, 12.sp, FontWeight.Bold)
                                    PencilIcon()
                                }
                            }
                            Box(
                                Modifier.testTag("sub-add-" + t.top.id).fillMaxWidth().height(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable { onAdd(t.top.id, income) },
                                contentAlignment = Alignment.Center,
                            ) { Label("+ إضافة فئة فرعية", D.OnSurface, 15.sp, FontWeight.Bold) }
                        }
                    }
                }
            }
            item { DashedAdd("+ فئة رئيسية جديدة", "cat-add-main") { onAdd("", income) } }
        }
    }
}

// ---------- edit one category ----------

private fun natName(n: String) = when (n) { "n" -> "ضروري"; "w" -> "اختياري"; "l" -> "ترف"; else -> "" }

/** Add or change one category: icon, name, which main category it sits in, its nature, colour and whether it shows. */
@Composable
internal fun CategoryEditScreen(
    data: LedgerData, id: String?, income: Boolean, parent0: String, newId: () -> String, showPicker0: Boolean = false,
    onBack: () -> Unit, onSave: (LedgerData) -> Unit,
) {
    val info = id?.let { Cats.info(it, data.cats) }
    val builtin = info?.builtin == true
    val isIncome = info?.income ?: income
    var name by remember { mutableStateOf(info?.name ?: "") }
    var icon by remember { mutableStateOf(info?.icon ?: "") }
    var iconChanged by remember { mutableStateOf(false) }
    var col by remember { mutableStateOf(info?.col ?: -1) }
    var nat by remember { mutableStateOf(info?.nat ?: "") }
    var hide by remember { mutableStateOf(info?.hide ?: false) }
    var parent by remember { mutableStateOf(info?.parent ?: parent0) }
    var pickIcon by remember { mutableStateOf(showPicker0) }
    var pickParent by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val kind = if (isIncome) TxKind.INCOME else TxKind.EXPENSE
    val tree = Cats.tree(kind, data.cats)
    val hasChildren = info != null && tree.any { it.top.id == info.id && it.subs.isNotEmpty() }
    val parentInfo = if (parent.isEmpty()) null else Cats.info(parent, data.cats)
    val shownIcon = icon.ifEmpty { parentInfo?.icon ?: "other" }
    val tint = catTintOf(col) ?: if (parentInfo != null && (builtin || !iconChanged && icon.isEmpty() || info == null && icon.isEmpty())) (catTintOf(parentInfo.col) ?: catColor(parentInfo.icon)) else catColor(shownIcon)

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = "اكتب اسم الفئة."; return }
        val siblings = if (parent.isEmpty()) tree.map { it.top } else tree.firstOrNull { it.top.id == parent }?.subs.orEmpty()
        if (siblings.any { it.id != info?.id && it.name.trim().equals(n, ignoreCase = true) }) { error = "توجد فئة بالاسم نفسه."; return }
        val cid = id ?: Cats.freshId(data, newId)
        val raw = data.cats.firstOrNull { it.id == cid }
        val ic = if (iconChanged) icon else raw?.ic ?: ""
        onSave(Cats.put(data, Category(cid, n.take(40), if (builtin) "" else parent, isIncome, ic.take(32), col, nat, hide)))
    }

    if (pickIcon) {
        IconPickerScreen(
            selected = shownIcon, tint = tint,
            onBack = { pickIcon = false },
            onPick = { icon = it; iconChanged = true; pickIcon = false },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader(if (info != null) "تعديل الفئة" else if (parent.isEmpty()) "فئة رئيسية جديدة" else "فئة فرعية جديدة", onBack) {
            IconBox({ save() }, tag = "cat-save") { CheckIcon() }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 19.dp, top = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.testTag("cat-icon").clickable { pickIcon = true }) {
                    RoundIcon(shownIcon, 88.dp, tint)
                    Box(Modifier.align(Alignment.BottomStart).size(30.dp).hard(D.Low, shadow = 0.dp, radius = 15.dp, thick = 2.dp), contentAlignment = Alignment.Center) { PencilIcon(D.OnSurface, 16) }
                }
            }
            Label("اضغط الأيقونة لتغييرها (" + IconLib.all.size + " أيقونة)", D.OnVariant, 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("الاسم", D.OnVariant, 14.sp, FontWeight.Bold)
                Box(Modifier.fillMaxWidth().height(52.dp).hard(Theme.Raised, shadow = 2.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    TextBox(name, { name = it.take(40); error = "" }, "اسم الفئة", Modifier.fillMaxWidth().testTag("cat-name"))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("الفئة الرئيسية", D.OnVariant, 14.sp, FontWeight.Bold)
                val locked = builtin || hasChildren
                Row(
                    Modifier.fillMaxWidth().height(52.dp).testTag("cat-parent").hard(if (locked) D.Container else Theme.Raised, shadow = 2.dp).then(if (locked) Modifier else Modifier.clickable { pickParent = true }).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(parentInfo?.name ?: "فئة رئيسية (بدون أب)", if (locked) D.OnVariant else D.OnSurface, 16.sp, FontWeight.SemiBold, Modifier.weight(1f))
                    if (!locked) ChevronIcon(down = true)
                }
                if (locked) Label(if (builtin) "الفئات الجاهزة تبقى في مكانها." else "لديها فئات فرعية، لذا لا يمكن نقلها تحت فئة أخرى.", D.OnVariant, 12.sp)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("نوع الفئة", D.OnVariant, 14.sp, FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("n", "w", "l").forEach { k ->
                        val on = nat == k
                        Box(Modifier.weight(1f).height(46.dp).testTag("nat-" + k).hard(if (on) D.GreenFill else Theme.Raised, shadow = 2.dp).clickable { nat = if (on) "" else k }, contentAlignment = Alignment.Center) {
                            Label(natName(k), if (on) Color.White else D.OnSurface, 15.sp, FontWeight.ExtraBold)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("لون الفئة", D.OnVariant, 14.sp, FontWeight.Bold)
                Column(Modifier.fillMaxWidth().hard(Theme.Raised, shadow = 2.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(Modifier.fillMaxWidth().testTag("cat-colors"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CatColors.forEachIndexed { i, c ->
                            val on = col == i
                            Box(Modifier.testTag("cat-color-" + i).size(40.dp).clip(CircleShape).background(c).border(if (on) 4.dp else 2.dp, D.Edge, CircleShape).clickable { col = i }, contentAlignment = Alignment.Center) {
                                if (on) CheckIconWhite()
                            }
                        }
                    }
                    SmallChip("تلقائي", col < 0) { col = -1 }
                }
            }

            Paper { ToggleRow("إظهار الفئة", if (hide) "مخفية من القوائم، وتبقى الحركات القديمة" else "ظاهرة عند اختيار الفئة", !hide) { hide = !it } }

            if (error.isNotEmpty()) Label(error, D.Red, 15.sp, FontWeight.Bold)
            InkButton("حفظ", { save() }, Modifier.fillMaxWidth().testTag("cat-save-button"))
            if (info != null && !builtin) {
                Label("حذف الفئة", D.Red, 16.sp, FontWeight.ExtraBold, Modifier.align(Alignment.CenterHorizontally).testTag("cat-delete").clickable { confirmDelete = true }.padding(12.dp))
            } else if (builtin) {
                Label("لا يمكن حذف الفئات الجاهزة، إنما إخفاؤها فقط.", D.OnVariant, 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }

    if (pickParent) {
        AlertDialog(
            onDismissRequest = { pickParent = false },
            title = { Text("الفئة الرئيسية") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (listOf("" to "فئة رئيسية (بدون أب)") + tree.filter { it.top.id != info?.id }.map { it.top.id to it.top.name }).forEach { (pid, pname) ->
                        Text(pname, color = Palette.Ink, fontSize = 17.sp, fontWeight = if (pid == parent) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.fillMaxWidth().clickable { parent = pid; pickParent = false }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickParent = false }) { Text("إلغاء") } },
        )
    }
    if (confirmDelete && info != null) {
        val used = data.txs.count { it.cat == info.id }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف " + info.name + "؟") },
            text = { Text(if (used == 0) "لا توجد حركات عليها." else UiText.count(used, "حركة وحدة", "حركات") + " ستنتقل إلى " + (if (parentInfo != null) parentInfo.name else "«بدون فئة»") + ". الفئات الفرعية (إن وجدت) ستصبح فئات رئيسية.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onSave(Cats.delete(data, info.id)) }) { Text("حذف", color = Palette.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun CheckIconWhite() = Glyph(22.dp, Color.White) { u, c, w -> line(c, w * 1.6f, u, 5f, 12.5f, 10f, 17.5f); line(c, w * 1.6f, u, 10f, 17.5f, 19f, 7f) }

// ---------- the icon picker ----------

/** All the icons, with a search box and group chips. A tap marks one; "اختيار" confirms it. */
@Composable
internal fun IconPickerScreen(selected: String, tint: Color, onBack: () -> Unit, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf(selected) }
    val list = IconLib.search(q, group)
    Column(Modifier.fillMaxSize().background(D.Surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader("اختيار الأيقونة", onBack)
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 19.dp, top = 12.dp).height(52.dp).hard(Theme.Raised, shadow = 2.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SearchIcon()
            TextBox(q, { q = it.take(30) }, "ابحث عن أيقونة", Modifier.weight(1f).testTag("icon-search"))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallChip("الكل", group.isEmpty()) { group = "" }
            IconLib.groups.forEach { g -> SmallChip(g, group == g) { group = g } }
        }
        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Label("لا توجد أيقونة بهذا الاسم.", D.OnVariant, 15.sp) }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(5), Modifier.weight(1f).fillMaxWidth().testTag("icon-grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list, key = { it.key }) { d ->
                    val on = d.key == sel
                    Box(
                        Modifier.testTag("pick-icon-" + d.key).height(56.dp).hard(if (on) tint else Theme.Raised, shadow = 0.dp, radius = 12.dp, thick = if (on) 3.dp else 1.5.dp).clickable { sel = d.key },
                        contentAlignment = Alignment.Center,
                    ) { CatIcon(d.key, if (on) Color.White else D.OnSurface, 28.dp) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(D.Edge))
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIcon(sel, 48.dp, tint)
            InkButton("اختيار", { onPick(sel) }, Modifier.weight(1f).testTag("icon-confirm"))
        }
    }
}

/** The inline grid the older pickers (accounts, goals) open under their 24 icons: the whole library with a search box. */
@Composable
internal fun MoreIcons(selected: String, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    val list = IconLib.search(q, group)
    Column(Modifier.fillMaxWidth().testTag("more-icons"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp).hard(Theme.Raised, shadow = 0.dp, thick = 1.5.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchIcon()
            TextBox(q, { q = it.take(30) }, "ابحث عن أيقونة", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallChip("الكل", group.isEmpty()) { group = "" }
            IconLib.groups.forEach { g -> SmallChip(g, group == g) { group = g } }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEach { d ->
                val on = d.key == selected
                Box(Modifier.testTag("icon-" + d.key).size(48.dp).clip(CircleShape).background(catColor(d.key)).border(if (on) 4.dp else 2.dp, D.Edge, CircleShape).clickable { onPick(d.key) }, contentAlignment = Alignment.Center) { CatIcon(d.key, Color.White, 24.dp) }
            }
        }
    }
}
