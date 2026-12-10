package com.kiralcodes.daftar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 1.25.0: the receipt photos on disk. They live in the app's own folder, never in the phone's gallery, and they leave
 * the phone only inside the backup the user makes (Drive or a file). See [ReceiptLogic] for the names and the counts.
 */
object Receipts {
    private const val MAX_SIDE = 1600
    private const val QUALITY = 85
    /** A backup zip may hold this much: a hundred receipts, plus the ledger. */
    private const val MAX_ZIP = 120 * 1024 * 1024

    fun dir(ctx: Context): File = File(ctx.filesDir, "receipts").apply { mkdirs() }

    fun file(ctx: Context, name: String): File = File(dir(ctx), name)

    fun names(ctx: Context): List<String> = dir(ctx).listFiles()?.map { it.name } ?: emptyList()

    fun totalBytes(ctx: Context): Long = dir(ctx).listFiles()?.sumOf { it.length() } ?: 0L

    /** Copies a picked or shot picture into the app's folder, shrunk so a receipt stays small. Empty when it cannot be read. */
    fun import(ctx: Context, uri: Uri, seed: Long, salt: Int): String {
        val bitmap = try {
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        } ?: return ""
        val shrunk = shrink(bitmap)
        val name = ReceiptLogic.newName(seed, salt)
        return try {
            file(ctx, name).outputStream().use { out -> shrunk.compress(Bitmap.CompressFormat.JPEG, QUALITY, out) }
            name
        } catch (e: Exception) {
            ""
        }
    }

    /** The photo ready to show: never bigger than [maxPx] on its long side, so a grid of them stays light. */
    fun load(ctx: Context, name: String, maxPx: Int): Bitmap? {
        val f = file(ctx, name)
        if (!f.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Exception) {
            null
        }
    }

    fun delete(ctx: Context, name: String) {
        try { file(ctx, name).delete() } catch (e: Exception) { }
    }

    /** Removes the photos no movement points at any more. A file is left alone for a day, so an undo can still bring its movement back. */
    fun sweep(ctx: Context, data: LedgerData, nowMs: Long = System.currentTimeMillis()): Int {
        val keep = ReceiptLogic.referenced(data)
        var gone = 0
        dir(ctx).listFiles()?.forEach { f ->
            if (f.name !in keep && nowMs - f.lastModified() > 24L * 60 * 60 * 1000) {
                if (f.delete()) gone++
            }
        }
        return gone
    }

    private fun shrink(src: Bitmap): Bitmap {
        val long = maxOf(src.width, src.height)
        if (long <= MAX_SIDE) return src
        val scale = MAX_SIDE.toFloat() / long
        return Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true)
    }

    /** The Drive copy: the ledger text and every photo it still points at, in one zip. */
    fun zip(ctx: Context, data: LedgerData, json: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("daftar.json"))
            z.write(json.toByteArray(Charsets.UTF_8))
            z.closeEntry()
            ReceiptLogic.referenced(data).sorted().forEach { name ->
                val f = file(ctx, name)
                if (f.exists()) {
                    z.putNextEntry(ZipEntry("receipts/" + name))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
        }
        return out.toByteArray()
    }

    /** Null when the bytes are not one of our zips. */
    fun unzip(bytes: ByteArray): Pair<String, Map<String, ByteArray>>? {
        var json: String? = null
        val photos = HashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(bytes.inputStream()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val body = z.readBytes()
                    total += body.size
                    if (total > MAX_ZIP) return null
                    when {
                        e.name == "daftar.json" -> json = String(body, Charsets.UTF_8)
                        e.name.startsWith("receipts/") -> {
                            val n = e.name.removePrefix("receipts/")
                            if (ReceiptLogic.validName(n)) photos[n] = body
                        }
                    }
                }
            }
        } catch (e: Exception) {
            return null
        }
        return json?.let { it to photos }
    }

    /** Puts the photos of a restored copy back, and returns how many were written. */
    fun writePhotos(ctx: Context, photos: Map<String, ByteArray>): Int {
        var n = 0
        photos.forEach { (name, body) ->
            if (ReceiptLogic.validName(name)) {
                try {
                    file(ctx, name).outputStream().use { it.write(body) }
                    n++
                } catch (e: Exception) { }
            }
        }
        return n
    }
}

// ---------- the photo itself ----------

/** A photo as a paper print: the image inside a cream margin, an ink border and a hard shadow. [empty] draws the dashed gap instead. */
@Composable
internal fun ReceiptPrint(
    name: String?, modifier: Modifier = Modifier, empty: Boolean = false,
    radius: Dp = 8.dp, contentScale: ContentScale = ContentScale.Crop, maxPx: Int = 600,
) {
    val ctx = LocalContext.current
    val bitmap = remember(name) { if (name == null) null else Receipts.load(ctx, name, maxPx)?.asImageBitmap() }
    if (empty || bitmap == null) {
        Box(
            modifier.clip(RoundedCornerShape(radius)).background(D.Surface)
                .drawDashed(D.Edge, radius),
            contentAlignment = Alignment.Center,
        ) {
            if (name != null && !empty) Label("؟", D.OnVariant, 14.sp, FontWeight.Bold)
        }
        return
    }
    Box(modifier.clip(RoundedCornerShape(radius)).background(Color(0xFFFDFAF4)).border(1.5.dp, D.Edge, RoundedCornerShape(radius))) {
        Image(bitmap, contentDescription = "إيصال", modifier = Modifier.fillMaxSize().padding(2.dp).clip(RoundedCornerShape(radius - 1.dp)), contentScale = contentScale)
    }
}

/** The dashed outline the design uses for a movement that has no receipt yet. */
internal fun Modifier.drawDashed(color: Color, radius: Dp = 8.dp): Modifier = this.drawBehind {
    drawRoundRect(
        color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        ),
    )
}

/** A camera mark, drawn like the app's other glyphs. */
@Composable
internal fun CameraGlyph(color: Color = D.OnSurface, size: Dp = 22.dp) = Glyph(size, color) { u, c, w ->
    drawRoundRect(c, androidx.compose.ui.geometry.Offset(3f * u, 7f * u), androidx.compose.ui.geometry.Size(18f * u, 12f * u), androidx.compose.ui.geometry.CornerRadius(2f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w))
    drawCircle(c, 4f * u, androidx.compose.ui.geometry.Offset(12f * u, 13f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w))
    line(c, w, u, 7f, 7f, 8f, 4.5f); line(c, w, u, 8f, 4.5f, 15f, 4.5f); line(c, w, u, 15f, 4.5f, 16f, 7f)
}

// ---------- the receipts screen ----------

/** Which receipts the shelf shows. */
enum class ReceiptFilter(val label: String) { ALL("الكل"), MONTH("هذا الشهر"), MISSING("بلا إيصال") }

/**
 * «الإيصالات»: the shelf of photo prints, one card per movement that carries one, the movements still missing one at
 * the bottom, and a tap on any of them to open it full screen.
 */
@Composable
internal fun ReceiptsScreen(
    data: LedgerData, today: () -> LocalDate, onBack: () -> Unit,
    onOpen: (String) -> Unit, onOpenMovement: (String) -> Unit, onAdd: () -> Unit,
) {
    val day = today()
    val monthKey = day.toString().substring(0, 7)
    var filter by remember { mutableStateOf(ReceiptFilter.ALL) }
    val all = ReceiptLogic.receipts(data)
    val shown = when (filter) {
        ReceiptFilter.ALL -> all
        ReceiptFilter.MONTH -> ReceiptLogic.receiptsIn(data, monthKey)
        ReceiptFilter.MISSING -> emptyList()
    }
    val missing = ReceiptLogic.withoutPhoto(data)

    Box(Modifier.fillMaxSize().background(D.Surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("الإيصالات", onBack) { IconBox(onAdd, tag = "receipt-add") { PlusGlyph(D.OnSurface, 24.dp) } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptFilter.entries.forEach { f ->
                    Chip(if (f == ReceiptFilter.MISSING) f.label + " · " + missing.size else f.label, filter == f) { filter = f }
                }
            }
            if (filter == ReceiptFilter.MISSING) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 19.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (missing.isEmpty()) {
                        item { Label("كل الحركات عندها إيصال.", D.OnVariant, 13.sp, modifier = Modifier.padding(top = 12.dp)) }
                    }
                    items(missing) { t ->
                        Row(
                            Modifier.fillMaxWidth().hard(D.Low).clickable { onOpenMovement(t.id) }.testTag("receipt-missing-" + t.id).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ReceiptPrint(null, Modifier.size(44.dp), empty = true, radius = 6.dp)
                            Column(Modifier.weight(1f)) {
                                Label(Finance.titleOf(t, data), D.OnSurface, 15.sp, FontWeight.Bold)
                                Text(ReceiptLogic.card(data, t, day), color = D.OnVariant, fontFamily = Display, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                return@Column
            }
            if (shown.isEmpty()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height(16.dp))
                    ReceiptPrint(null, Modifier.size(110.dp), empty = true, radius = 10.dp)
                    Label("لا توجد إيصالات بعد", D.OnSurface, 18.sp, FontWeight.ExtraBold)
                    Text("افتح أي حركة، واضغط «+ إيصال»، وصوّر الفاتورة أو اختر صورة من المعرض.", color = D.OnVariant, fontFamily = Display, fontSize = 13.sp, textAlign = TextAlign.Center)
                    InkButton("أضف إيصالاً", onAdd, Modifier.fillMaxWidth().testTag("receipt-empty-add"))
                }
                return@Column
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 19.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(shown, key = { it.id }) { t ->
                    Column(Modifier.clickable { onOpen(t.id) }.testTag("receipt-card-" + t.id), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReceiptPrint(t.pics.firstOrNull(), Modifier.fillMaxWidth().aspectRatio(0.75f).hard(Color(0xFFFDFAF4), shadow = 3.dp, radius = 8.dp), maxPx = 500)
                        Label(Finance.titleOf(t, data), D.OnSurface, 14.sp, FontWeight.Bold, Modifier.fillMaxWidth())
                        Text(ReceiptLogic.card(data, t, day), color = D.OnVariant, fontFamily = Display, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(8.dp)).drawDashed(D.Edge)
                            .clickable { filter = ReceiptFilter.MISSING }.testTag("receipt-gap-card"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(if (missing.isEmpty()) "لا حركة بلا إيصال" else UiText.count(missing.size, "حركة بلا إيصال", "حركات بلا إيصال"), D.OnSurface, 13.sp, FontWeight.Bold)
                            Label("أضف إيصالاً", D.OnVariant, 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// ---------- one receipt, full screen ----------

/** Opening a receipt later: the photo big, the movement it belongs to, and share / replace / delete. */
@Composable
internal fun ReceiptViewerScreen(
    data: LedgerData, txId: String, today: () -> LocalDate, onBack: () -> Unit,
    onOpenMovement: () -> Unit, onShare: (String) -> Unit, onReplace: () -> Unit, onDelete: (String) -> Unit,
) {
    val tx = data.txs.firstOrNull { it.id == txId }
    var index by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(D.Surface)) {
        if (tx == null || tx.pics.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Label("لا يوجد إيصال على هذه الحركة.", D.OnVariant, 14.sp)
                Spacer(Modifier.height(12.dp))
                InkButton("رجوع", onBack, Modifier.fillMaxWidth())
            }
            return@Box
        }
        val name = tx.pics.getOrNull(index) ?: tx.pics.first()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("إيصال · " + Finance.titleOf(tx, data), onBack) { }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReceiptPrint(name, Modifier.fillMaxWidth().aspectRatio(0.72f).hard(Color(0xFFFDFAF4), shadow = 4.dp, radius = 10.dp), contentScale = ContentScale.Fit, maxPx = 1600)
                if (tx.pics.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tx.pics.forEachIndexed { i, n ->
                            ReceiptPrint(
                                n, Modifier.size(56.dp).then(if (i == index) Modifier.border(2.dp, D.Edge, RoundedCornerShape(6.dp)) else Modifier).clickable { index = i },
                                radius = 6.dp, maxPx = 200,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().hard(D.Low).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("الحركة: " + Finance.titleOf(tx, data), D.OnSurface, 14.sp, FontWeight.Bold)
                        Text(ReceiptLogic.card(data, tx, today()), color = D.OnVariant, fontFamily = Display, fontSize = 12.sp)
                    }
                    Box(Modifier.height(40.dp).hard(D.Ink).clickable(onClick = onOpenMovement).testTag("receipt-open-movement").padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Label("افتح الحركة", Theme.OnAccent, 12.sp, FontWeight.Bold)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InkButton("مشاركة", { onShare(name) }, Modifier.weight(1f).testTag("receipt-share"), filled = false)
                    InkButton("حذف", { confirm = name }, Modifier.weight(1f).testTag("receipt-delete"), filled = false)
                }
                InkButton("استبدال", onReplace, Modifier.fillMaxWidth(), filled = false)
                Text(ReceiptLogic.WHERE_SHORT, color = D.OnVariant, fontFamily = Display, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
        val c = confirm
        if (c != null) {
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text("حذف الإيصال؟") },
                text = { Text("تُحذف الصورة من هذه الحركة. الحركة نفسها تبقى كما هي.") },
                confirmButton = { TextButton(onClick = { onDelete(c); confirm = null; index = 0 }) { Text("حذف") } },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text("إلغاء") } },
            )
        }
    }
}

// ---------- the receipt card inside the movement form ----------

/**
 * The «الإيصال» block of the movement form: the photo prints of this movement, a dashed tile to add another, and the
 * one line that says where they live. [onPick] opens the three-way sheet.
 */
@Composable
internal fun ReceiptField(
    pics: List<String>, onPick: () -> Unit, onRemove: (String) -> Unit, onOpen: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag("receipt-field"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("الإيصال", D.OnVariant, 12.sp, FontWeight.Bold)
            Box(Modifier.weight(1f))
            if (pics.isNotEmpty()) Label(UiText.count(pics.size, "صورة واحدة", "صور"), D.OnVariant, 11.sp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pics.forEach { n ->
                Box {
                    ReceiptPrint(n, Modifier.size(64.dp).hard(Color(0xFFFDFAF4), shadow = 2.dp, radius = 6.dp).clickable { onOpen(n) }, radius = 6.dp, maxPx = 300)
                    Box(
                        Modifier.align(Alignment.TopEnd).size(20.dp).clip(RoundedCornerShape(10.dp)).background(D.Ink).clickable { onRemove(n) }.testTag("receipt-remove"),
                        contentAlignment = Alignment.Center,
                    ) { Text("×", color = Theme.OnAccent, fontFamily = Display, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (pics.size < ReceiptLogic.MAX_PICS) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).drawDashed(D.Edge).clickable(onClick = onPick).testTag("receipt-add-tile"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CameraGlyph(D.OnVariant, 18.dp)
                        Label("+ صورة", D.OnVariant, 9.sp, FontWeight.Bold)
                    }
                }
            }
        }
        Text(ReceiptLogic.WHERE, color = D.OnVariant, fontFamily = Display, fontSize = 11.sp)
    }
}

/** The three ways to put a photo on a movement. */
@Composable
internal fun ReceiptSheet(
    libraryCount: Int, onCamera: () -> Unit, onGallery: () -> Unit, onLibrary: () -> Unit, onDismiss: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(onClick = onDismiss)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().hard(D.Surface, shadow = 0.dp, radius = 12.dp)
                .navigationBarsPadding().padding(vertical = 12.dp).testTag("receipt-sheet"),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(44.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(D.Outline))
            Text("أضف إيصالاً", color = D.OnSurface, fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
            SheetRow("التقاط صورة", "الكاميرا", "camera", onCamera)
            Hairline()
            SheetRow("من المعرض", "", "image", onGallery)
            Hairline()
            SheetRow("اختيار من الإيصالات", if (libraryCount == 0) "لا إيصالات محفوظة" else UiText.count(libraryCount, "إيصال واحد محفوظ", "إيصالات محفوظة"), "bills", onLibrary)
        }
    }
}

/** One row of a bottom sheet: the label, a muted sub line and a drawn mark. */
@Composable
private fun SheetRow(title: String, sub: String, glyph: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Label(title, D.OnSurface, 15.sp, FontWeight.Bold)
            if (sub.isNotEmpty()) Label(sub, D.OnVariant, 11.sp)
        }
        when (glyph) {
            "camera" -> CameraGlyph(D.OnSurface, 20.dp)
            "image" -> ImageGlyph(D.OnSurface, 20.dp)
            else -> ReceiptGlyph(D.OnSurface, 20.dp)
        }
    }
}

/** A framed picture mark. */
@Composable
internal fun ImageGlyph(color: Color = D.OnSurface, size: Dp = 22.dp) = Glyph(size, color) { u, c, w ->
    drawRoundRect(c, androidx.compose.ui.geometry.Offset(3f * u, 4f * u), androidx.compose.ui.geometry.Size(18f * u, 16f * u), androidx.compose.ui.geometry.CornerRadius(2f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w))
    line(c, w, u, 5f, 16f, 10f, 11f); line(c, w, u, 10f, 11f, 14f, 15f); line(c, w, u, 14f, 15f, 19f, 9f)
}

/** A receipt with its torn bottom edge: the drawer's mark for the receipts screen. */
@Composable
internal fun ReceiptGlyph(color: Color = D.OnSurface, size: Dp = 22.dp) = Glyph(size, color) { u, c, w ->
    line(c, w, u, 5f, 4f, 19f, 4f); line(c, w, u, 5f, 4f, 5f, 19f); line(c, w, u, 19f, 4f, 19f, 19f)
    line(c, w, u, 8f, 9f, 16f, 9f); line(c, w, u, 8f, 13f, 14f, 13f)
    line(c, w * 0.8f, u, 5f, 19f, 7f, 17.5f); line(c, w * 0.8f, u, 7f, 17.5f, 9f, 19f)
    line(c, w * 0.8f, u, 9f, 19f, 11f, 17.5f); line(c, w * 0.8f, u, 11f, 17.5f, 13f, 19f)
    line(c, w * 0.8f, u, 13f, 19f, 15f, 17.5f); line(c, w * 0.8f, u, 15f, 17.5f, 17f, 19f); line(c, w * 0.8f, u, 17f, 19f, 19f, 17.5f)
}

/** The small receipt mark on a movement row, in place of the photo print when there is no room for the picture. */
@Composable
internal fun ReceiptMark(has: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(24.dp), contentAlignment = Alignment.Center) {
        if (has) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFDFAF4)).border(1.5.dp, D.Edge, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                ReceiptGlyph(D.OnSurface, 14.dp)
            }
        } else {
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)).drawDashed(D.Outline, 4.dp))
        }
    }
}

/** The sheet that picks one of the receipts already on file, to put the same photo on another movement. */
@Composable
internal fun ReceiptLibraryDialog(data: LedgerData, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val all = ReceiptLogic.receipts(data)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر إيصالاً") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (all.isEmpty()) {
                    Text("لا إيصالات محفوظة بعد.")
                } else {
                    all.take(20).forEach { t ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(t.pics.first()) }.testTag("library-" + t.id).padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ReceiptPrint(t.pics.first(), Modifier.size(44.dp), radius = 5.dp, maxPx = 200)
                            Column(Modifier.weight(1f)) {
                                Label(Finance.titleOf(t, data), D.OnSurface, 14.sp, FontWeight.Bold)
                                Label(t.d, D.OnVariant, 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Where a new photo comes from: the camera, or the phone's own picker. */
enum class PhotoSource { CAMERA, GALLERY }

/** A quick look at one photo from inside the form, without leaving it. */
@Composable
internal fun ReceiptPreview(name: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptPrint(name, Modifier.fillMaxWidth().aspectRatio(0.72f), contentScale = ContentScale.Fit, maxPx = 1200)
                Text(ReceiptLogic.WHERE, color = D.OnVariant, fontFamily = Display, fontSize = 11.sp)
            }
        },
    )
}

/** What goes to Drive: the ledger alone as JSON, or a zip holding the ledger and every receipt photo a movement still points at. */
fun packForDrive(ctx: Context, data: LedgerData): Pair<ByteArray, Boolean> {
    val json = Ledger.encode(data)
    return if (ReceiptLogic.referenced(data).isEmpty()) json.toByteArray(Charsets.UTF_8) to false
    else Receipts.zip(ctx, data, json) to true
}

/** The ledger text of a copy, with its photos when the copy is a zip. Null when the bytes are neither. */
fun unpackFromDrive(bytes: ByteArray): Pair<String, Map<String, ByteArray>>? {
    if (bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) return Receipts.unzip(bytes)
    val text = String(bytes, Charsets.UTF_8)
    return if (text.trimStart().startsWith("{")) text to emptyMap() else null
}
