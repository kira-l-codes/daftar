@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kiralcodes.daftar

import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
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
/** Cairo (SIL Open Font License, see docs/FONT-Cairo-OFL.txt): one variable font, five weights. */
val Display: FontFamily = FontFamily(
    listOf(400 to FontWeight.Normal, 500 to FontWeight.Medium, 600 to FontWeight.SemiBold, 700 to FontWeight.Bold, 800 to FontWeight.ExtraBold).map { (w, fw) ->
        Font(R.font.cairo, fw, variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

/** Dark mode is a global switch the root composables set; every colour below reads it, so a change repaints everything. */
object Theme {
    var dark by mutableStateOf(false)
    /** White-on-ink in light. In dark, ink is cream, so the text and icons on an ink fill turn dark. */
    val OnAccent: Color get() = if (dark) Color(0xFF161310) else Color.White
    val OnAccentSoft: Color get() = if (dark) Color(0xFF5A5046) else Color(0xFFD2C5B3)
    /** The "white" paper of inputs, tabs and tiles. */
    val Raised: Color get() = if (dark) Color(0xFF2A251F) else Color.White
    /** Outlines and hard shadows: ink in light, a softer warm line in dark. */
    val Edge: Color get() = if (dark) Color(0xFF6B6154) else Color(0xFF1A1713)
    val Highlight: Color get() = if (dark) Color(0xFF5A4A1A) else Color(0xFFF5DF9B)
    val LbpBlue: Color get() = if (dark) Color(0xFF7DA3D1) else Color(0xFF264B73)
    val AmberText: Color get() = if (dark) Color(0xFFE5B85C) else Color(0xFF7A5200)
    val Hint: Color get() = if (dark) Color(0xFF8B8274) else Color(0xFFB0A89C)
}

object Palette {
    val Bg: Color get() = if (Theme.dark) Color(0xFF161310) else Color(0xFFFCF7F1)
    val Card: Color get() = if (Theme.dark) Color(0xFF1F1B17) else Color(0xFFFAF3EC)
    val Ink: Color get() = if (Theme.dark) Color(0xFFF1E9DC) else Color(0xFF1A1713)
    val Muted: Color get() = if (Theme.dark) Color(0xFFA89E8F) else Color(0xFF6F665A)
    val Line: Color get() = if (Theme.dark) Color(0xFF3A332B) else Color(0xFFD9CCBA)
    val Chip: Color get() = if (Theme.dark) Color(0xFF2B2620) else Color(0xFFEFE5D7)
    val Green: Color get() = if (Theme.dark) Color(0xFF9CBF86) else Color(0xFF4D6540)
    val GreenSoft: Color get() = if (Theme.dark) Color(0xFF263122) else Color(0xFFE4EBDC)
    val Red: Color get() = if (Theme.dark) Color(0xFFE58A76) else Color(0xFFA23C2B)
    val RedSoft: Color get() = if (Theme.dark) Color(0xFF3B2420) else Color(0xFFF3DFD8)
}

/** What a screen draws when nobody passes a mode. Always light on a phone; the screen-capture tests can ask for dark with a Gradle property. */
internal object DefaultTheme { val mode: ThemeMode = if (System.getProperty("daftar.theme") == "dark") ThemeMode.DARK else ThemeMode.LIGHT }

/** Which look the user picked in settings. */
enum class ThemeMode(val id: String, val label: String) {
    AUTO("auto", "تلقائي"), LIGHT("light", "فاتح"), DARK("dark", "داكن");
    companion object { fun of(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: AUTO }
}

@Composable
internal fun resolveDark(mode: ThemeMode): Boolean = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.AUTO -> androidx.compose.foundation.isSystemInDarkTheme() }

/** The Material scheme dialogs and pickers read. Light is exactly what the app always used. */
@Composable
internal fun daftarColorScheme(dark: Boolean, lockStyle: Boolean = false) =
    if (dark) androidx.compose.material3.darkColorScheme(
        primary = Palette.Ink, onPrimary = Theme.OnAccent, surface = Palette.Bg, surfaceContainerHigh = Palette.Card, surfaceContainerHighest = Palette.Chip, surfaceContainer = Palette.Card,
        onSurface = Palette.Ink, onSurfaceVariant = Palette.Muted, background = Palette.Bg, onBackground = Palette.Ink, outline = Palette.Line, outlineVariant = Palette.Line,
        secondaryContainer = Palette.Chip, onSecondaryContainer = Palette.Ink, surfaceVariant = Palette.Chip,
    )
    else lightColorScheme(primary = Palette.Ink, onPrimary = Color.White, surface = if (lockStyle) Color.White else Palette.Bg, surfaceContainerHigh = if (lockStyle) Color.White else Palette.Bg)

sealed interface Route {
    /** The new home: accounts, month summary, last movements, debts card. */
    data object Home : Route
    /** The debts dashboard (the home screen before 1.4). */
    data object Debts : Route
    data class TxEdit(val txId: String?, val kind: TxKind, val categories: Boolean = false, val acc: String = "") : Route
    /** 1.22.0: the quick entry for a new income or expense: amount, keypad, save. */
    data class QuickAdd(val kind: TxKind, val acc: String = "") : Route
    data class AccountView(val id: String) : Route
    data object Rate : Route
    data class AccountEdit(val id: String?) : Route
    data object TxList : Route
    data class PersonPage(val id: String) : Route
    data class Editor(val personId: String?, val entryId: String?, val dir: Int = 0, val settle: Boolean = false, val kind: String = "") : Route
    data object Menu : Route
    data object Reports : Route
    data object FinReports : Route
    data object Stats : Route
    data object Budgets : Route
    data object Goals : Route
    data object Recurring : Route
    data object Trail : Route
    data class TrailDetail(val id: String) : Route
    data class GoalEdit(val id: String?) : Route
    data class GoalView(val id: String) : Route
    data object Updates : Route
    data object Notifications : Route
    data object Crash : Route
    data class Categories(val income: Boolean = false, val open: String = "") : Route
    /** 1.24.0: the labels (وسوم) screen. */
    data object Labels : Route
    /** 1.25.0: the receipts (إيصالات) shelf. */
    data object Receipts : Route
    /** 1.25.0: one receipt, full screen. */
    data class ReceiptView(val txId: String) : Route
    data class CategoryEdit(val id: String?, val income: Boolean, val parent: String = "") : Route
}

/** The menu row under "الإشعارات": how many kinds are on, or that Android blocks them. */
internal fun notifySummary(s: NotifySettings, allowed: Boolean): String =
    if (!allowed) "مقفلة من أندرويد" else NType.values().count { s.enabled(it) }.let { n -> if (n == 0) "كلها مطفأة" else "$n من ${NType.values().size} مفعّلة" }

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
    initialSheet: Boolean = false,
    initialDrawer: Boolean = false,
    initialCur: Cur? = null,
    initialFilter: TxFilter = TxFilter(),
    initialFilterSheet: Boolean = false,
    lastBackupMs: Long = 0L,
    backupRemind: Boolean = true,
    onBackupRemind: (Boolean) -> Unit = {},
    notifySettings: NotifySettings = NotifySettings(),
    notifyAllowed: Boolean = true,
    onNotifySettings: (NotifySettings) -> Unit = {},
    onNotifyAllow: () -> Unit = {},
    onNotifyTest: () -> Unit = {},
    onNotifyTestAlarm: () -> Unit = {},
    notifyUnrestricted: Boolean = true,
    onNotifyBattery: () -> Unit = {},
    notifyLastRunMs: Long = 0L,
    notifyVendorHint: String? = null,
    onNotifyAutostart: () -> Unit = {},
    notifyExactOk: Boolean = true,
    onNotifyExact: () -> Unit = {},
    soundsOn: Boolean = true,
    onSoundsOn: (Boolean) -> Unit = {},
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
    /** 1.25.0: asks for a photo from the camera or the gallery and hands back the name of the file it saved. */
    onPhoto: (PhotoSource, (String) -> Unit) -> Unit = { _, _ -> },
    onSharePhoto: (String) -> Unit = {},
    driveConnected: Boolean = false,
    driveEmail: String = "",
    driveLastMs: Long = 0L,
    driveBusy: Boolean = false,
    driveReconnect: Boolean = false,
    onDriveConnect: () -> Unit = {},
    onDriveDisconnect: () -> Unit = {},
    onDriveBackup: () -> Unit = {},
    onDriveRestore: () -> Unit = {},
    driveCopies: List<DriveCopy>? = null,
    onDriveCopyPick: (DriveCopy) -> Unit = {},
    onDriveCopiesDismiss: () -> Unit = {},
    restoreSafety: Boolean = false,
    themeMode: ThemeMode = DefaultTheme.mode,
    onThemeMode: (ThemeMode) -> Unit = {},
    crashReport: String? = null,
    onCrashShare: () -> Unit = {},
    onCrashDelete: () -> Unit = {},
) {
    val dark = resolveDark(themeMode)
    Theme.dark = dark
    var route by remember { mutableStateOf(initialRoute) }
    var cur by remember { mutableStateOf(initialCur) }
    var dismissedOpen by remember { mutableStateOf(-1) }
    var reportsBack by remember { mutableStateOf<Route>(Route.Menu) }
    var menuBack by remember { mutableStateOf<Route>(Route.Home) }
    var txBack by remember { mutableStateOf<Route>(Route.Home) }
    var txListBack by remember { mutableStateOf<Route>(Route.Home) }
    // 1.24.0: the all-movements screen can open already filtered by a tag; that filter lives here, not in the argument.
    var txListFilter by remember { mutableStateOf(initialFilter) }
    /** A goal movement opens its goal; any other movement opens the editor. */
    fun openTx(id: String): Route {
        if (id.startsWith(Finance.DEBT_PREFIX)) {
            val e = data.entries.firstOrNull { it.id == id.removePrefix(Finance.DEBT_PREFIX) }
            if (e != null) return Route.PersonPage(e.p)
        }
        val t = data.txs.firstOrNull { it.id == id }
        return if (t != null && t.kind == TxKind.GOAL && data.goals.any { it.id == t.to }) Route.GoalView(t.to) else Route.TxEdit(id, TxKind.EXPENSE)
    }
    var rateBack by remember { mutableStateOf<Route>(Route.Home) }
    var accBack by remember { mutableStateOf<Route>(Route.Home) }

    fun back2(r: Route.CategoryEdit): Route {
        val k = r.id ?: r.parent
        return Route.Categories(r.income, if (k.isEmpty()) "" else Cats.top(k, data.cats))
    }

    fun back() {
        route = when (val r = route) {
            is Route.Editor -> if (r.personId != null) Route.PersonPage(r.personId) else Route.Debts
            is Route.PersonPage -> Route.Debts
            Route.Reports -> reportsBack
            is Route.GoalEdit, is Route.GoalView -> Route.Goals
            is Route.TrailDetail -> Route.Trail
            Route.Updates, Route.Notifications, Route.Crash -> Route.Menu
            is Route.Categories -> Route.Menu
            is Route.Labels -> Route.Menu
            is Route.Receipts -> Route.Menu
            is Route.ReceiptView -> Route.Receipts
            is Route.CategoryEdit -> back2(r)
            Route.Menu -> menuBack
            is Route.TxEdit, is Route.QuickAdd -> txBack
            Route.Rate -> rateBack
            else -> Route.Home
        }
    }
    BackHandler(enabled = route != Route.Home) { back() }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, androidx.compose.material3.LocalContentColor provides (if (dark) Palette.Ink else androidx.compose.material3.LocalContentColor.current)) {
        MaterialTheme(colorScheme = daftarColorScheme(dark)) {
          androidx.compose.material3.ProvideTextStyle(TextStyle(fontFamily = Display)) {
            Box(Modifier.fillMaxSize().background(Palette.Bg)) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "route",
                ) { r ->
                    when (r) {
                        Route.Home -> FinanceHome(
                            data = data, today = today,
                            onAccount = { id -> if (id == null) { accBack = Route.Home; route = Route.AccountEdit(null) } else route = Route.AccountView(id) },
                            onTx = { txBack = Route.Home; route = openTx(it) },
                            onAllTx = { txListBack = Route.Home; txListFilter = initialFilter; route = Route.TxList },
                            onDebts = { route = Route.Debts },
                            // 1.22.0: income and expense open the quick entry; a transfer still needs the full form.
                            onAdd = { k -> txBack = Route.Home; route = if (k == TxKind.TRANSFER) Route.TxEdit(null, k) else Route.QuickAdd(k) },
                            onMenu = { menuBack = Route.Home; route = Route.Menu },
                            onReports = { route = Route.FinReports },
                            onStats = { route = Route.Stats },
                            onRate = { rateBack = Route.Home; route = Route.Rate },
                            onBudgets = { route = Route.Budgets }, onGoals = { route = Route.Goals }, onRecurring = { route = Route.Recurring }, onTrail = { route = Route.Trail },
                            onCategories = { route = Route.Categories() },
                            onLabels = { route = Route.Labels },
                            onReceipts = { route = Route.Receipts },
                            banner = if (updates.phase == UpdatePhase.AVAILABLE && updates.info != null && dismissedOpen != opens) updates.info else null,
                            onUpdate = { route = Route.Updates },
                            onLater = { dismissedOpen = opens },
                            lastBackupMs = lastBackupMs, backupRemind = backupRemind, initialSheet = initialSheet, initialDrawer = initialDrawer,
                        )
                        Route.Debts -> HomeScreen(
                            data = data, cur = cur, onCur = { cur = it },
                            onOpen = { route = Route.PersonPage(it) },
                            onAdd = { route = Route.Editor(null, null, 1) },
                            onMenu = { menuBack = Route.Debts; route = Route.Menu },
                            onReports = { reportsBack = Route.Debts; route = Route.Reports },
                            onBack = { route = Route.Home },
                            banner = if (updates.phase == UpdatePhase.AVAILABLE && updates.info != null && dismissedOpen != opens) updates.info else null,
                            onUpdate = { route = Route.Updates },
                            onLater = { dismissedOpen = opens },
                            lastBackupMs = lastBackupMs, backupRemind = backupRemind, today = today,
                        )
                        is Route.TxEdit -> TxEditor(
                            data = data, txId = r.txId, kind0 = r.kind, lastCur = lastCur, onLastCur = onLastCur, startInCategories = r.categories, accPreset = r.acc,
                            today = today, newId = newId,
                            onClose = { route = txBack },
                            onSave = { next -> onChange(next); route = txBack },
                            onChangeData = onChange,
                            onNewAccount = { accBack = Route.Home; route = Route.AccountEdit(null) },
                            onManageCats = { inc -> route = Route.Categories(inc) },
                            onTrail = { route = Route.TrailDetail(it) },
                            onPhoto = onPhoto,
                        )
                        is Route.QuickAdd -> QuickAddScreen(
                            data = data, kind0 = r.kind, accPreset = r.acc, lastCur = lastCur, onLastCur = onLastCur,
                            today = today, newId = newId,
                            onClose = { route = txBack },
                            onSave = { next -> onChange(next); route = txBack },
                            onChangeData = onChange,
                            onNewAccount = { accBack = Route.Home; route = Route.AccountEdit(null) },
                            onDetails = { route = Route.TxEdit(null, r.kind, acc = r.acc) },
                        )
                        is Route.AccountEdit -> AccountForm(
                            data = data, accId = r.id, newId = newId,
                            onBack = { route = accBack },
                            onSave = { next ->
                                onChange(next)
                                val b = accBack
                                route = if (b is Route.AccountView && next.accounts.any { it.id == b.id }) b else Route.Home
                            },
                        )
                        is Route.AccountView -> AccountView(
                            data = data, accId = r.id, today = today,
                            onBack = { route = Route.Home },
                            onEdit = { accBack = Route.AccountView(r.id); route = Route.AccountEdit(r.id) },
                            onTx = { txBack = Route.AccountView(r.id); route = openTx(it) },
                            onAdd = { txBack = Route.AccountView(r.id); route = Route.QuickAdd(TxKind.EXPENSE, acc = r.id) },
                        )
                        Route.Rate -> RateScreen(data = data, onBack = { route = rateBack }, onSave = { next -> onChange(next); route = rateBack })
                        Route.TxList -> TxListScreen(
                            data = data, today = today, onBack = { route = txListBack },
                            onTx = { txBack = Route.TxList; route = openTx(it) },
                            initialFilter = txListFilter, initialSheet = initialFilterSheet,
                            onChange = onChange, newId = newId,
                            onLabels = { route = Route.Labels },
                        )
                        Route.Labels -> LabelsScreen(
                            data = data, today = today, newId = newId,
                            onBack = { route = Route.Menu },
                            onChange = onChange,
                            onOpen = { id ->
                                txListBack = Route.Menu
                                txListFilter = TxFilter(label = id)
                                route = Route.TxList
                            },
                        )
                        // 1.25.0: the receipts shelf, and one receipt full screen.
                        Route.Receipts -> ReceiptsScreen(
                            data = data, today = today,
                            onBack = { route = Route.Menu },
                            onOpen = { id -> route = Route.ReceiptView(id) },
                            onOpenMovement = { id -> txBack = Route.Receipts; route = openTx(id) },
                            onAdd = {
                                txListBack = Route.Receipts
                                route = Route.TxList
                            },
                        )
                        is Route.ReceiptView -> ReceiptViewerScreen(
                            data = data, txId = r.txId, today = today,
                            onBack = { route = Route.Receipts },
                            onOpenMovement = { txBack = Route.ReceiptView(r.txId); route = openTx(r.txId) },
                            onShare = onSharePhoto,
                            onReplace = {
                                onPhoto(PhotoSource.CAMERA) { name ->
                                    if (name.isNotEmpty()) onChange(data.copy(txs = data.txs.map { t -> if (t.id == r.txId) t.copy(pics = listOf(name)) else t }))
                                }
                            },
                            onDelete = { name ->
                                onChange(data.copy(txs = data.txs.map { t -> if (t.id == r.txId) t.copy(pics = t.pics - name) else t }))
                            },
                        )
                        is Route.PersonPage -> PersonScreen(
                            data = data, personId = r.id,
                            onBack = { route = Route.Debts },
                            onAdd = { kind -> route = Route.Editor(r.id, null, 0, kind = kind) },
                            onSettle = { route = Route.Editor(r.id, null, 0, settle = true) },
                            onEdit = { id -> route = Route.Editor(r.id, id, 0) },
                            onChange = onChange, newId = newId, today = today, onShare = onShare,
                            onWhatsApp = { onWhatsApp(r.id) }, onStatementPdf = { onStatementPdf(r.id) },
                        )
                        is Route.Editor -> EditorScreen(
                            data = data, personId = r.personId, entryId = r.entryId, presetDir = r.dir, presetKind = r.kind, presetCur = cur,
                            settle = r.settle, lastCur = lastCur, onLastCur = onLastCur,
                            today = today, newId = newId, onBack = { back() },
                            onSave = { next, pid ->
                                onChange(next)
                                route = Route.PersonPage(pid)
                            },
                        )
                        Route.Menu -> MenuScreen(
                            data = data, version = currentVersion, hasUpdate = updates.phase == UpdatePhase.AVAILABLE,
                            onBack = { route = menuBack },
                            onReports = { reportsBack = Route.Menu; route = Route.Reports }, onBackup = onBackup, onRestore = onRestore, onExport = onExport,
                            onUpdates = { route = Route.Updates }, onNotifications = { route = Route.Notifications },
                            onCategories = { route = Route.Categories() },
                            notifySummary = notifySummary(notifySettings, notifyAllowed),
                            lastBackupMs = lastBackupMs, backupRemind = backupRemind, onBackupRemind = onBackupRemind,
                            soundsOn = soundsOn, onSoundsOn = onSoundsOn, themeMode = themeMode, onThemeMode = onThemeMode,
                            lockOn = lockOn, bioOn = bioOn, bioAvailable = bioAvailable,
                            onSetLock = onSetLock, onClearLock = onClearLock, onBioOn = onBioOn,
                            onStatementPdf = onStatementPdf, today = today,
                            onRate = { rateBack = Route.Menu; route = Route.Rate },
                            driveConnected = driveConnected, driveEmail = driveEmail, driveLastMs = driveLastMs, driveBusy = driveBusy, driveReconnect = driveReconnect,
                            onDriveConnect = onDriveConnect, onDriveDisconnect = onDriveDisconnect, onDriveBackup = onDriveBackup, onDriveRestore = onDriveRestore,
                            crashSummary = if (crashReport != null) "يوجد تقرير محفوظ" else "لا يوجد تقرير", onCrash = { route = Route.Crash },
                        )
                        Route.FinReports -> FinanceReportsScreen(data = data, today = today, onBack = { route = Route.Home })
                        Route.Stats -> StatsScreen(data = data, today = today, onBack = { route = Route.Home })
                        Route.Recurring -> RecurringScreen(data = data, today = today, newId = newId, onBack = { route = Route.Home }, onSave = onChange)
                        Route.Budgets -> BudgetsScreen(data = data, today = today, newId = newId, onBack = { route = Route.Home }, onSave = onChange)
                        Route.Trail -> TrailScreen(data = data, onBack = { route = Route.Home }, onOpen = { route = Route.TrailDetail(it) })
                        is Route.TrailDetail -> TrailDetail(data = data, incomeId = r.id, onBack = { route = Route.Trail }, onOpenTx = { txBack = r; route = openTx(it) })
                        Route.Goals -> GoalsScreen(data = data, onBack = { route = Route.Home }, onOpen = { route = Route.GoalView(it) }, onNew = { route = Route.GoalEdit(null) })
                        is Route.GoalEdit -> GoalForm(
                            data = data, goalId = r.id, today = today, newId = newId,
                            onBack = { route = if (r.id != null) Route.GoalView(r.id) else Route.Goals },
                            onSave = { next -> onChange(next); route = if (r.id != null && next.goals.any { it.id == r.id }) Route.GoalView(r.id) else Route.Goals },
                        )
                        is Route.GoalView -> GoalDetail(
                            data = data, goalId = r.id, today = today, newId = newId, onBack = { route = Route.Goals },
                            onEdit = { route = Route.GoalEdit(r.id) }, onSave = { next -> onChange(next); if (next.goals.none { it.id == r.id }) route = Route.Goals },
                        )
                        Route.Reports -> ReportsScreen(data = data, onBack = { route = reportsBack }, onOpen = { route = Route.PersonPage(it) })
                        Route.Notifications -> NotificationsScreen(
                            settings = notifySettings, systemAllowed = notifyAllowed, onChange = onNotifySettings,
                            onAllow = onNotifyAllow, onTest = onNotifyTest, onBack = { route = Route.Menu },
                            unrestricted = notifyUnrestricted, onBattery = onNotifyBattery, lastRunMs = notifyLastRunMs, vendorHint = notifyVendorHint, onAutostart = onNotifyAutostart, exactOk = notifyExactOk, onExact = onNotifyExact, onTestAlarm = onNotifyTestAlarm,
                        )
                        is Route.Categories -> CategoriesScreen(
                            data = data, startIncome = r.income, startOpen = r.open, onBack = { route = Route.Menu },
                            onEdit = { id -> route = Route.CategoryEdit(id, Cats.info(id, data.cats)?.income ?: r.income) },
                            onAdd = { parent, inc -> route = Route.CategoryEdit(null, inc, parent) },
                        )
                        is Route.CategoryEdit -> CategoryEditScreen(
                            data = data, id = r.id, income = r.income, parent0 = r.parent, newId = newId,
                            onBack = { route = back2(r) },
                            onSave = { next -> onChange(next); route = back2(r) },
                        )
                        Route.Crash -> CrashReportScreen(
                            report = crashReport, onShare = onCrashShare, onDelete = onCrashDelete, onBack = { route = Route.Menu },
                        )
                        Route.Updates -> UpdatesScreen(
                            state = updates, auto = updateAuto, currentVersion = currentVersion, onAuto = onUpdateAuto,
                            onCheck = onCheckUpdate, onInstall = onInstallUpdate, onCancel = onCancelUpdate, onBack = { route = Route.Menu },
                        )
                    }
                }
                // 1.28.0: the assistant follows the user on the main screens and replaces the voice pill. It stays off the
                // full-screen forms, where its pill would sit on the save button.
                if (assistantHere(route)) {
                    AssistantHost(
                        data = data, onChange = onChange, newId = newId,
                        onSettings = { route = Route.Menu },
                        onOpenTx = { id -> txBack = route; route = openTx(id) },
                    )
                }
                if (driveCopies != null) {
                    var pick by remember(driveCopies) { mutableStateOf(driveCopies.firstOrNull()?.id ?: "") }
                    AlertDialog(
                        onDismissRequest = onDriveCopiesDismiss,
                        title = { Text("استرجاع من Google Drive") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text("اختر النسخة التي تريد الاسترجاع منها.", color = Palette.Muted, fontSize = 14.sp)
                                driveCopies.forEach { c ->
                                    Row(Modifier.fillMaxWidth().clickable { pick = c.id }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, D.Edge, CircleShape).background(if (pick == c.id) D.Green else Color.Transparent))
                                        Spacer(Modifier.width(12.dp))
                                        Text(DriveLogic.copyTitle(c), color = Palette.Ink, fontSize = 16.sp)
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { driveCopies.firstOrNull { it.id == pick }?.let(onDriveCopyPick) }) { Text("استرجاع") } },
                        dismissButton = { TextButton(onClick = onDriveCopiesDismiss) { Text("إلغاء") } },
                    )
                }
                if (restorePreview != null) {
                    AlertDialog(
                        onDismissRequest = onRestoreCancel,
                        title = { Text("استرجاع نسخة احتياطية؟") },
                        text = {
                            Text(
                                "تحتوي النسخة على " + UiText.count(restorePreview.people.size, "شخص واحد", "أشخاص") + " و" + UiText.count(restorePreview.entries.size, "قيد واحد", "قيود") +
                                    (if (restorePreview.accounts.isNotEmpty()) "، " + UiText.count(restorePreview.accounts.size, "حساب واحد", "حسابات") + " و" + UiText.count(restorePreview.txs.size, "حركة وحدة", "حركات") else "") +
                                    ". وستستبدل بياناتك الحالية بها. " +
                                    (if (restoreSafety) "قبل الاسترجاع، سنحفظ نسخة أمان من بياناتك الحالية على Google Drive." else "إذا أردت الاحتفاظ بالحالية، احفظ نسخة احتياطية أولاً."),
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
}

// ---------- shared pieces ----------

/** 1.28.0: the screens the assistant pill belongs on. Forms and full-screen editors are not among them. */
internal fun assistantHere(route: Route): Boolean = when (route) {
    Route.Home, Route.Debts, Route.TxList, Route.Budgets, Route.Goals, Route.FinReports, Route.Stats,
    Route.Menu, Route.Reports, Route.Recurring, Route.Trail, Route.Receipts, Route.Labels, Route.Rate,
    Route.Notifications,
    -> true
    is Route.AccountView, is Route.Categories -> true
    else -> false
}

@Composable
internal fun Hairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
}

@Composable
internal fun Paper(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().hard(Palette.Card)) { content() }
}

@Composable
internal fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val shape = RoundedCornerShape(12.dp)
    val base = modifier.height(48.dp).clip(shape)
    val styled = if (filled) base.background(Palette.Ink) else base.background(Palette.Chip)
    Box(styled.clickable(onClick = onClick).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (filled) Theme.OnAccent else Palette.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Segment(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(Palette.Chip).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(8.dp)).background(if (on) Palette.Ink else Color.Transparent).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) Theme.OnAccent else Palette.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
internal fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) Palette.Ink else Palette.Chip).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Theme.OnAccent else Palette.Ink, fontSize = 14.sp) }
}

@Composable
internal fun TopBar(title: String, onBack: () -> Unit) {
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
internal fun TextBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, size: Int = 17, transform: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = singleLine, visualTransformation = transform,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        textStyle = TextStyle(color = Palette.Ink, fontFamily = Display, fontSize = size.sp, textAlign = TextAlign.Start),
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
internal fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(label, color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp, start = 2.dp))
        content()
    }
}

@Composable
internal fun Boxed(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Card).border(1.dp, Palette.Line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) { content() }
}

// ---------- home: see Home.kt ----------

@Composable
private fun TotalCell(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Palette.Muted, fontSize = 12.sp)
        Text(value, color = color, fontFamily = Display, fontSize = if (value.length <= 9) 19.sp else if (value.length <= 11) 15.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- person ----------

@Composable
private fun PersonScreen(
    data: LedgerData, personId: String, onBack: () -> Unit, onAdd: (String) -> Unit, onSettle: () -> Unit, onEdit: (String) -> Unit,
    onChange: (LedgerData) -> Unit, newId: () -> String, today: () -> LocalDate, onShare: (String) -> Unit,
    onWhatsApp: () -> Unit, onStatementPdf: () -> Unit,
) {
    val person = data.people.firstOrNull { it.id == personId }
    if (person == null) { onBack(); return }
    var personMenu by remember { mutableStateOf(false) }
    var deletePerson by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf<Cur?>(null) }
    var choosingClose by remember { mutableStateOf(false) }
    var choosingStatement by remember { mutableStateOf(false) }
    val mine = data.entries.filter { it.p == personId }
    val has = Cur.entries.filter { c -> mine.any { it.c == c } }

    PersonView(
        data = data, person = person,
        onBack = onBack, onMenu = { personMenu = true }, onAdd = onAdd, onSettle = onSettle, onEdit = onEdit,
        onChange = onChange, today = today, onWhatsApp = onWhatsApp, onStatement = { choosingStatement = true },
    )
    if (personMenu) {
        AlertDialog(
            onDismissRequest = { personMenu = false },
            title = { Text(person.name) },
            text = {
                Column {
                    TextButton(onClick = { personMenu = false; renaming = true }) { Text("تعديل الاسم") }
                    TextButton(onClick = { personMenu = false; if (has.size > 1) choosingClose = true else if (has.size == 1) closing = has[0] }) { Text("إغلاق الحساب") }
                    TextButton(onClick = { personMenu = false; deletePerson = true }) { Text("حذف الشخص", color = Palette.Red) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { personMenu = false }) { Text("إلغاء") } },
        )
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
            text = { Text("ستُحذف كل قيوده (" + UiText.count(mine.size, "قيد واحد", "قيود") + "). لا يمكنك استرجاعها إلا من نسخة احتياطية.") },
            confirmButton = {
                TextButton(onClick = {
                    onChange(data.copy(people = data.people.filterNot { it.id == personId }, entries = data.entries.filterNot { it.p == personId }))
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
            text = { Text("يتم الإغلاق لكل عملة على حدة.") },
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
                    if (b == 0L) "الرصيد صفر. ستُحذف كل قيود " + c.label + " لهذا الشخص."
                    else "كل قيود " + c.label + " ستُجمع في قيد واحد برصيد " + UiText.amount(Math.abs(b), c) + " (" + UiText.sideLong(b) + ").",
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
    data: LedgerData, personId: String?, entryId: String?, presetDir: Int, presetKind: String, presetCur: Cur?,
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
    var dir by remember { mutableStateOf(existing?.s ?: settleInit?.let { if (it.second > 0) -1 else 1 } ?: if (DebtKind.valid(presetKind)) DebtKind.dir(presetKind) else if (presetDir != 0) presetDir else 1) }
    // What was pressed: the account always moves by -s*a, so the kind only names the action. Entries from before 1.7 have none.
    var kind by remember {
        mutableStateOf(
            if (existing != null) existing.k
            else settleInit?.let { if (it.second > 0) DebtKind.GOT else DebtKind.PAID }
                ?: if (DebtKind.valid(presetKind)) presetKind else if (presetDir == -1) DebtKind.BORROW else DebtKind.LEND,
        )
    }
    var acc by remember {
        mutableStateOf(
            if (existing != null) existing.acc
            else data.entries.lastOrNull { e -> e.acc.isNotEmpty() && data.accounts.any { it.id == e.acc } }?.acc ?: data.accounts.firstOrNull()?.id ?: "",
        )
    }
    var date by remember { mutableStateOf(existing?.let { LocalDate.parse(it.d) } ?: today()) }
    var due by remember { mutableStateOf<LocalDate?>(existing?.takeIf { it.due.isNotEmpty() }?.let { LocalDate.parse(it.due) }) }
    // 1.20: the due time as typed digits ("1830"), empty when the debt is due on the day only.
    var dueTime by remember { mutableStateOf(existing?.dueTm?.replace(":", "") ?: "") }
    var note by remember { mutableStateOf(existing?.n ?: "") }
    var error by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var pickingDue by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(settle && existing == null) }
    // The quick settle looked dead: with no person picked (or no open balance) it had nothing to prefill and said so nowhere.
    var settleMsg by remember {
        mutableStateOf(if (settle && existing == null && fixedPerson != null && settleInit == null) "لا يوجد رصيد مفتوح باسم ${fixedPerson.name}" else "")
    }
    val amountFocus = remember { androidx.compose.ui.focus.FocusRequester() }

    fun settlePerson(): Person? = fixedPerson ?: data.people.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }

    // Returns false when the person has no open balance, so the caller can say it instead of staying silent.
    fun applySettle(pid: String): Boolean {
        val best = Cur.entries.map { it to Ledger.balance(data.entries, pid, it) }.filter { it.second != 0L }.maxByOrNull { Math.abs(it.second) } ?: return false
        cur = best.first
        dir = if (best.second > 0) -1 else 1
        kind = if (best.second > 0) DebtKind.GOT else DebtKind.PAID
        amount = Ledger.formatAmount(Math.abs(best.second), best.first).replace(",", "")
        return true
    }

    fun settleOn(p: Person) {
        settleMsg = if (applySettle(p.id)) "" else "لا يوجد رصيد مفتوح باسم ${p.name}"
    }

    fun save() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) { error = "اكتب اسم الشخص"; return }
        val minor = Ledger.parseAmount(amount, cur)
        if (minor == null) { error = if (cur == Cur.LBP) "اكتب مبلغ صحيح بالليرة (أرقام بدون فواصل عشرية)" else "اكتب مبلغ صحيح (حتى خانتين بعد الفاصلة)"; return }
        if (dir == 0) { error = "اختر: لي عنده أو له عندي"; return }
        val iso = date.toString()
        if (!Ledger.validDate(iso)) { error = "التاريخ غير صحيح"; return }
        if (dueTime.isNotEmpty()) {
            if (due == null) { error = "اختر تاريخ الاستحقاق أولاً"; return }
            if (Finance.timeFromDigits(dueTime) == null) { error = "اكتب الوقت صح، مثلاً 18:30"; return }
        }
        var people = data.people
        val pid: String
        if (fixedPerson != null) {
            pid = fixedPerson.id
        } else {
            val found = people.firstOrNull { it.name.trim().equals(trimmed, ignoreCase = true) }
            if (found != null) pid = found.id else { pid = newId(); people = people + Person(pid, trimmed.take(60)) }
        }
        val tm = existing?.tm ?: java.time.LocalTime.now().let { "%02d:%02d".format(it.hour, it.minute) }
        val accOk = acc.takeIf { a -> data.accounts.any { it.id == a } } ?: ""
        val entry = Entry(
            existing?.id ?: newId(), pid, cur, minor, dir, iso, note.trim().take(200), due?.toString() ?: "", accOk, tm, kind,
            if (due != null) Finance.timeFromDigits(dueTime) ?: "" else "",
        )
        val entries = if (existing != null) data.entries.map { if (it.id == existing.id) entry else it } else data.entries + entry
        if (existing == null) onLastCur(cur)
        onSave(data.copy(people = people, entries = entries), pid)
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
                    modifier = Modifier.clickable {
                        settling = !settling
                        if (settling) {
                            val p = settlePerson()
                            settleMsg = when {
                                p == null -> "اختر الشخص من القائمة أو اكتب اسمه"
                                else -> if (applySettle(p.id)) "" else "لا يوجد رصيد مفتوح باسم ${p.name}"
                            }
                        } else settleMsg = ""
                    }.padding(8.dp),
                )
            }
        }
        if (settling) {
            Text("يملأ التسديد الاتجاه والمبلغ من رصيد الشخص، ويمكنك تعديلهما.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
            if (settleMsg.isNotEmpty()) Text(settleMsg, color = Palette.Red, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
            if (settlePerson() == null) {
                val open = data.people.filter { p -> Cur.entries.any { Ledger.balance(data.entries, p.id, it) != 0L } }
                if (open.isNotEmpty()) {
                    FlowRow(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        open.take(8).forEach { p -> Chip(p.name, false) { name = p.name; settleOn(p) } }
                    }
                }
            }
        }
        Labeled("نوع الحركة") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DirOption("سلّفت", "أعطيته مبلغ", kind == DebtKind.LEND, Palette.Green, Palette.GreenSoft, Modifier.weight(1f)) { kind = DebtKind.LEND; dir = 1 }
                    DirOption("استلفت", "أخذت منه مبلغ", kind == DebtKind.BORROW, Palette.Red, Palette.RedSoft, Modifier.weight(1f)) { kind = DebtKind.BORROW; dir = -1 }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DirOption("سدّد لي", "ردّ لي مبلغ", kind == DebtKind.GOT, Palette.Red, Palette.RedSoft, Modifier.weight(1f)) { kind = DebtKind.GOT; dir = -1 }
                    DirOption("سدّدت", "رددت له مبلغ", kind == DebtKind.PAID, Palette.Green, Palette.GreenSoft, Modifier.weight(1f)) { kind = DebtKind.PAID; dir = 1 }
                }
            }
        }
        if (data.accounts.isNotEmpty()) {
            Labeled(if (dir < 0) "إلى حساب (يدخل عليه المبلغ)" else "من حساب (يخرج منه المبلغ)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.accounts.forEach { a -> Chip(a.name, acc == a.id) { acc = a.id } }
                    Chip("نقداً بدون حساب", acc.isEmpty()) { acc = "" }
                }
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
                                if (settling) settleOn(p)
                            }
                        }
                    }
                }
                val q = name.trim().lowercase()
                val sugg = if (q.isEmpty()) emptyList() else data.people.filter { it.name.lowercase().contains(q) && !it.name.trim().equals(name.trim(), ignoreCase = true) && it.id !in recent }.take(3)
                if (sugg.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sugg.forEach { s -> Chip(s.name, false) { name = s.name; if (settling) settleOn(s) } }
                    }
                }
            }
        }
        Labeled("التاريخ") {
            Boxed { Text(Plans.dmy(date.toString()), color = Palette.Ink, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clickable { picking = true }.padding(vertical = 14.dp)) }
        }
        Labeled("تاريخ الاستحقاق (اختياري)") {
            Boxed {
                // 1.20: the date on the right, the time on its left, and one "مسح" that clears both.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable { pickingDue = true }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(due?.let { Plans.dmy(it.toString()) } ?: "اختر تاريخ الاستحقاق...", color = if (due != null) Palette.Ink else Palette.Muted, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        CalendarIcon(Palette.Muted)
                    }
                    val timeCtx = androidx.compose.ui.platform.LocalContext.current
                    if (TimeFmt.h12) {
                        // 12-hour setting: the clock chip shows 6:30 م and opens the clock to change it.
                        val shown = Finance.timeFromDigits(dueTime)
                        Row(
                            Modifier.testTag("due-time").clip(RoundedCornerShape(8.dp)).clickable {
                                if (due == null) due = today()
                                val h = shown?.substring(0, 2)?.toInt() ?: 12
                                val m = shown?.substring(3)?.toInt() ?: 0
                                android.app.TimePickerDialog(timeCtx, if (Theme.dark) android.R.style.Theme_Material_Dialog_Alert else 0, { _, hh, mm -> dueTime = "%02d%02d".format(hh, mm); error = "" }, h, m, false).show()
                            }.padding(start = 6.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ClockIcon(Palette.Muted)
                            Text(if (shown != null) TimeFmt.show(shown) else "الوقت", color = if (shown != null) Palette.Ink else Palette.Muted, fontSize = 16.sp)
                        }
                    } else {
                        // 24-hour setting: four digits, the same way the movement form asks for a time.
                        Row(
                            Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ClockIcon(Palette.Muted)
                            Box(Modifier.width(58.dp)) {
                                TextBox(dueTime, { dueTime = it.filter { ch -> ch in '0'..'9' }.take(4); error = "" }, "HH:mm", Modifier.fillMaxWidth().testTag("due-time"), keyboard = KeyboardType.Number, size = 16, transform = TimeTransform)
                            }
                        }
                    }
                    if (due != null || dueTime.isNotEmpty()) {
                        Text(
                            "مسح", color = Palette.Red, fontSize = 14.sp,
                            modifier = Modifier.testTag("due-clear").clickable { due = null; dueTime = "" }.padding(start = 8.dp, top = 14.dp, bottom = 14.dp, end = 2.dp),
                        )
                    }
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
internal fun MenuRow(title: String, sub: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Ink, fontSize = 17.sp)
            if (sub != null) Text(sub, color = Palette.Muted, fontSize = 13.sp)
        }
        Text("\u2190", color = Palette.Muted, fontSize = 18.sp)
    }
}

@Composable
internal fun SectionHeader(title: String) {
    Text(title, color = Palette.Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
internal fun ToggleRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Ink, fontSize = 17.sp)
            if (sub != null) Text(sub, color = Palette.Muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Green, checkedThumbColor = Theme.OnAccent))
    }
}

@Composable
private fun MenuScreen(
    data: LedgerData, version: String, hasUpdate: Boolean, onBack: () -> Unit,
    onReports: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit, onExport: () -> Unit, onUpdates: () -> Unit,
    onNotifications: () -> Unit = {}, onCategories: () -> Unit = {}, notifySummary: String = "",
    lastBackupMs: Long, backupRemind: Boolean, onBackupRemind: (Boolean) -> Unit,
    soundsOn: Boolean = true, onSoundsOn: (Boolean) -> Unit = {},
    themeMode: ThemeMode = DefaultTheme.mode, onThemeMode: (ThemeMode) -> Unit = {},
    lockOn: Boolean, bioOn: Boolean, bioAvailable: Boolean,
    onSetLock: (String) -> Unit, onClearLock: (String) -> Boolean, onBioOn: (Boolean) -> Unit,
    onStatementPdf: (String) -> Unit, today: () -> LocalDate, onRate: () -> Unit = {},
    driveConnected: Boolean = false, driveEmail: String = "", driveLastMs: Long = 0L, driveBusy: Boolean = false, driveReconnect: Boolean = false,
    onDriveConnect: () -> Unit = {}, onDriveDisconnect: () -> Unit = {}, onDriveBackup: () -> Unit = {}, onDriveRestore: () -> Unit = {},
    crashSummary: String = "", onCrash: () -> Unit = {},
) {
    var disconnecting by remember { mutableStateOf(false) }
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
        SectionHeader("المظهر")
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp).testTag("theme-setting")) {
                Segment(ThemeMode.entries.map { it.label }, themeMode.ordinal, { onThemeMode(ThemeMode.entries[it]) }, Modifier.fillMaxWidth())
                Text("تلقائي يتبع إعداد الهاتف.", color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        SectionHeader("المال")
        Paper {
            Column {
                MenuRow("الفئات", "فئات رئيسية وفرعية وأيقونات", onCategories); Hairline()
                MenuRow("سعر الصرف", if (data.rate > 0L) Ledger.group(data.rate) + " ل.ل للدولار" else "غير محدد", onRate)
            }
        }
        SectionHeader("النسخ الاحتياطي")
        Paper {
            Column {
                MenuRow("حفظ نسخة احتياطية", if (backupDays < 0) "لا توجد نسخة بعد" else "آخر نسخة: " + Ledger.backupAgeText(backupDays), onBackup); Hairline()
                ToggleRow("تذكير بالنسخ", "سطر في الصفحة الرئيسية إذا طالت المدة", backupRemind, onBackupRemind); Hairline()
                MenuRow("استرجاع نسخة", "استرجاع البيانات من ملف سابق", onRestore)
            }
        }
        SectionHeader("النسخ الاحتياطي على Google Drive")
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                if (!driveConnected) {
                    Text("انسخ دفترك على Google Drive الخاص بك، واسترجعه على أي هاتف بتسجيل الدخول. تُحفظ النسخة في مجلد خاص بالتطبيق، ولا يصل إليها أحد غيرك.", color = Palette.Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).hard(fill = D.GreenFill, shadow = 3.dp).clickable(enabled = !driveBusy, onClick = onDriveConnect),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (driveBusy) "جارٍ…" else "ربط Google Drive", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                } else {
                    Text("متصل" + (if (driveEmail.isNotEmpty()) ": " + driveEmail else ""), color = Palette.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    val driveDays = if (driveLastMs <= 0L) -1 else ((today().toEpochDay() - Instant.ofEpochMilli(driveLastMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()).toInt()).coerceAtLeast(0)
                    Text(if (driveDays < 0) "لا توجد نسخة بعد" else "آخر نسخة: " + Ledger.backupAgeText(driveDays), color = Palette.Muted, fontSize = 14.sp)
                    Text("نسخ تلقائي كل يوم", color = Palette.Muted, fontSize = 14.sp)
                    if (driveReconnect) Text("يجب إعادة ربط Google Drive: افصل الربط ثم أعد ربطه.", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(12.dp))
                    InkButton(if (driveBusy) "جارٍ…" else "انسخ الآن", { if (!driveBusy) onDriveBackup() }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    InkButton("استرجاع من Drive", { if (!driveBusy) onDriveRestore() }, Modifier.fillMaxWidth(), filled = false)
                    Text("فصل الربط", color = Palette.Red, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { disconnecting = true }.padding(top = 14.dp, bottom = 4.dp))
                }
            }
        }
        // 1.27.0: the optional cloud reading of a sentence the local parser cannot read. Off until a key is here.
        SectionHeader("الفهم بالذكاء الاصطناعي")
        Paper {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                val aiContext = androidx.compose.ui.platform.LocalContext.current
                var aiKey by remember { mutableStateOf(Store.aiKey(aiContext)) }
                Text(
                    "اختياري. إذا حطيت مفتاح Google AI Studio (Gemini)، الجمل الصوتية التي لا يفهمها المحلل داخل التطبيق تُرسل إلى خدمة Google مع أسماء فئاتك فقط — بلا أرصدة ولا حركات ولا أي بيانات ثانية. المفتاح يبقى على هذا الهاتف ولا يدخل في النسخة الاحتياطية.",
                    color = Palette.Muted, fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(52.dp).hard(Theme.Raised, shadow = 0.dp, radius = 10.dp).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    TextBox(aiKey, { aiKey = it.trim(); Store.setAiKey(aiContext, it.trim()) }, "مفتاح Gemini (فارغ = مقفول)", Modifier.fillMaxWidth().testTag("ai-key"), size = 15)
                }
                Text(
                    if (aiKey.isBlank()) "الفهم بالذكاء الاصطناعي مقفول." else "الفهم بالذكاء الاصطناعي مفعّل.",
                    color = if (aiKey.isBlank()) Palette.Muted else Palette.Green, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
                )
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
                MenuRow("الإشعارات", notifySummary, onNotifications); Hairline()
                val timeCtx = androidx.compose.ui.platform.LocalContext.current
                ToggleRow("الوقت بنظام 12 ساعة (ص/م)", if (TimeFmt.h12) "مثلاً 6:42 م" else "مطفأ: الوقت بنظام 24 ساعة، مثلاً 18:42", TimeFmt.h12) { on -> TimeFmt.save(timeCtx, on) }; Hairline()
                ToggleRow("الأصوات", "نقرة خفيفة وصوت للحفظ والحذف، يصمت مع الوضع الصامت", soundsOn, onSoundsOn); Hairline()
                MenuRow("تحديث التطبيق", if (hasUpdate) "في نسخة جديدة" else "الإصدار $version", onUpdates); Hairline()
                MenuRow("تقرير الأعطال", crashSummary, onCrash)
            }
        }
        Text(
            "بياناتك محفوظة على هاتفك فقط. " + UiText.count(data.people.size, "شخص واحد", "أشخاص") + " و" + UiText.count(data.entries.size, "قيد واحد", "قيود") + ".",
            color = Palette.Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp),
        )
    }

    if (disconnecting) {
        AlertDialog(
            onDismissRequest = { disconnecting = false },
            title = { Text("فصل Google Drive؟") },
            text = { Text("سيوقف النسخ التلقائي. النسخ التي حُفظت سابقاً تبقى على Drive الخاص بك.") },
            confirmButton = { TextButton(onClick = { disconnecting = false; onDriveDisconnect() }) { Text("فصل") } },
            dismissButton = { TextButton(onClick = { disconnecting = false }) { Text("إلغاء") } },
        )
    }
    if (settingUp) {
        AlertDialog(
            onDismissRequest = { settingUp = false },
            title = { Text("قفل التطبيق") },
            text = {
                Column {
                    Text("اختر رمز PIN من 4 إلى 8 أرقام. إذا نسيته، لا توجد طريقة لاسترجاع البيانات إلا بمسح التطبيق.", color = Palette.Muted, fontSize = 14.sp)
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
                        !LockLogic.validPin(pin1) -> pinError = "يجب أن يكون الرمز من 4 إلى 8 أرقام"
                        pin1 != pin2 -> pinError = "الرمزان غير متطابقين"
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
                    if (onClearLock(pin1)) disabling = false else pinError = "الرمز غير صحيح"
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
                    if (withEntries.isEmpty()) Text("لا يوجد أشخاص لديهم قيود بعد.", color = Palette.Muted, fontSize = 15.sp)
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
                    if (owedList.isEmpty() && oweList.isEmpty()) { Spacer(Modifier.height(10.dp)); Text("لا توجد أرصدة مفتوحة.", color = Palette.Muted, fontSize = 14.sp) }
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
internal fun UpdateBanner(info: ReleaseInfo, onUpdate: () -> Unit, onLater: () -> Unit) {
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
                        colors = SwitchDefaults.colors(checkedTrackColor = Palette.Green, checkedThumbColor = Theme.OnAccent),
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
fun LockScreen(onUnlock: (String) -> Boolean, onFingerprint: (() -> Unit)?, remainingMs: () -> Long = { 0L }, themeMode: ThemeMode = DefaultTheme.mode) {
    val dark = resolveDark(themeMode)
    Theme.dark = dark
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(remainingMs()) }
    val waiting = left > 0
    // After too many wrong PINs the screen counts down and takes no PIN until it reaches zero.
    androidx.compose.runtime.LaunchedEffect(waiting) {
        while (left > 0) {
            kotlinx.coroutines.delay(500)
            left = remainingMs()
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, androidx.compose.material3.LocalContentColor provides (if (dark) Palette.Ink else androidx.compose.material3.LocalContentColor.current)) {
        MaterialTheme(colorScheme = daftarColorScheme(dark, lockStyle = true)) {
            Box(Modifier.fillMaxSize().background(Palette.Bg).statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.padding(36.dp).verticalScroll(rememberScrollState()).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("دفتر", color = Palette.Ink, fontFamily = Display, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                    Text("التطبيق مقفول", color = Palette.Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 26.dp))
                    if (waiting) {
                        Boxed {
                            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("محاولات خاطئة كثيرة", color = Palette.Red, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("جرّب مرة أخرى بعد", color = Palette.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                                Text(
                                    LockLogic.clock(left), color = Palette.Ink, fontFamily = Display, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp).testTag("lock-countdown"),
                                )
                            }
                        }
                    } else {
                        Boxed { TextBox(pin, { pin = it.filter { ch -> ch in '0'..'9' }.take(8); wrong = false }, "رمز PIN", Modifier.fillMaxWidth(), keyboard = KeyboardType.NumberPassword, size = 20, transform = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                        if (wrong) Text("الرمز غير صحيح", color = Palette.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                        Spacer(Modifier.height(16.dp))
                        InkButton("فتح", {
                            val ok = onUnlock(pin)
                            if (!ok) { wrong = true; pin = ""; left = remainingMs() }
                        }, Modifier.fillMaxWidth())
                    }
                    if (onFingerprint != null) {
                        Text("فتح بالبصمة", color = Palette.Ink, fontSize = 15.sp, modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onFingerprint).padding(top = 12.dp, bottom = 6.dp, start = 16.dp, end = 16.dp))
                    }
                }
            }
        }
    }
}
